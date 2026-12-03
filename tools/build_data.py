#!/usr/bin/env python3
"""
Builds MacroTrack's offline search data from the Open Food Facts export (TSV on stdin):

  vocab.tsv.gz    words + brands for spelling correction (see SpellFix.kt)
  products.db.gz  SQLite database of the most-scanned US products with nutrition,
                  serving size and photo, plus an FTS4 full-text index for instant
                  as-you-type search (see ProductIndex.kt)

Usage: gunzip -c en.openfoodfacts.org.products.csv.gz | build_data.py categories.json OUTDIR [MAX_PRODUCTS]
"""
import collections, gzip, json, os, re, shutil, sqlite3, sys

categories_json, outdir = sys.argv[1], sys.argv[2]
MAX_PRODUCTS = int(sys.argv[3]) if len(sys.argv) > 3 else 150_000
os.makedirs(outdir, exist_ok=True)

MICRO_KEYS = ["saturated-fat", "trans-fat", "cholesterol", "sodium", "fiber", "sugars", "added-sugars",
              "vitamin-d", "calcium", "iron", "potassium", "vitamin-a", "vitamin-c", "magnesium", "zinc", "vitamin-b12"]
WORD = re.compile(r"[a-z0-9]+")

def clean(s):
    return s.lower().replace("'", "").replace("’", "")

def norm(s):
    return " ".join(WORD.findall(clean(s)))

def root(w):
    """Singular base form, same rules as SearchRank.root in the app ("peas" → "pea", "cookies" → "cooky")."""
    w = w.replace("'", "")
    if len(w) > 4 and w.endswith("ies"): return w[:-3] + "y"
    if len(w) > 4 and re.search("(shes|ches|xes|sses|oes)$", w): return w[:-2]
    if len(w) > 3 and w.endswith("s") and not w.endswith("ss") and not w.endswith("us"): return w[:-1]
    return w

def num(s):
    try:
        v = float(s)
        return v if v == v and v >= 0 else None
    except ValueError:
        return None

header = sys.stdin.readline().rstrip("\n").split("\t")
col = {name: i for i, name in enumerate(header)}
need = ["code", "product_name", "brands", "countries_en", "serving_size", "serving_quantity", "image_small_url",
        "energy-kcal_100g", "energy-kj_100g", "proteins_100g", "carbohydrates_100g", "fat_100g", "completeness"]
missing = [n for n in need if n not in col]
if missing:
    sys.exit(f"missing columns: {missing}")
scans_col = col.get("unique_scans_n")
micro_cols = [(k, col[k + "_100g"]) for k in MICRO_KEYS if k + "_100g" in col]
print("micro columns:", [k for k, _ in micro_cols])

words = collections.Counter()
# how often a word ends a product name (or a phrase of it) vs appears at all: food nouns end names
# ("Sweet Peas", "Elbow Macaroni"), describing words don't ("sweet", "elbow", "organic")
head_last = collections.Counter()
head_any = collections.Counter()
PHRASE_SPLIT = re.compile(r"[,(\-–/:;]| with | in | and | & ")
brands = collections.Counter()
brand_case = collections.defaultdict(collections.Counter)
products = []
rows = us = 0

for line in sys.stdin:
    rows += 1
    p = line.rstrip("\n").split("\t")
    if len(p) < len(header) - 5:
        continue
    get = lambda n: p[col[n]] if col[n] < len(p) else ""
    if "United States" not in get("countries_en"):
        continue
    us += 1
    name = " ".join(get("product_name").split())
    brand_field = get("brands")
    for w in WORD.findall(clean(name)):
        if 3 <= len(w) <= 20 and not w.isdigit():
            words[w] += 1
    for seg in PHRASE_SPLIT.split(" " + clean(name) + " "):
        ws = [root(w) for w in re.findall(r"[a-z]+", seg) if len(w) > 1]
        if ws:
            head_last[ws[-1]] += 1
            for w in set(ws):
                head_any[w] += 1
    first_brand = ""
    for b in brand_field.split(","):
        b = " ".join(b.strip().split())
        if not b or len(b) > 40:
            continue
        first_brand = first_brand or b
        key = clean(b)
        brands[key] += 1
        brand_case[key][b] += 1
        for w in WORD.findall(key):
            if 3 <= len(w) <= 20 and not w.isdigit():
                words[w] += 1

    # product rows for the offline index
    code = get("code").strip()
    if not name or not code.isdigit():
        continue
    kcal = num(get("energy-kcal_100g"))
    if kcal is None:
        kj = num(get("energy-kj_100g"))
        kcal = kj / 4.184 if kj is not None else None
    if kcal is None or kcal > 950:
        continue
    pr, cb, ft = (num(get(k)) or 0.0 for k in ("proteins_100g", "carbohydrates_100g", "fat_100g"))
    if pr + cb + ft > 101:
        continue
    scans = 0
    if scans_col is not None and scans_col < len(p):
        try: scans = int(float(p[scans_col] or 0))
        except ValueError: scans = 0
    completeness = num(get("completeness")) or 0.0
    img = get("image_small_url")
    m = re.search(r"/([^/]+)\.(?:100|200|400)\.jpg$", img)
    img_key = m.group(1) if m else ""
    extra = ";".join(f"{k}={v:g}" for k, i in micro_cols if i < len(p) and (v := num(p[i])) is not None)
    sq = num(get("serving_quantity"))
    products.append((scans, completeness, code, name, first_brand, round(kcal, 1), round(pr, 2), round(cb, 2), round(ft, 2),
                     sq if sq and 0 < sq < 5000 else None, get("serving_size")[:40], img_key, extra))

print(f"rows {rows}, US {us}, US products with nutrition {len(products)}")

# ---------- vocabulary
cats = json.load(open(categories_json, encoding="utf-8"))
for node in cats.values():
    nm = (node.get("name") or {}).get("en")
    if nm:
        for w in WORD.findall(clean(nm)):
            if 3 <= len(w) <= 20 and not w.isdigit():
                words[w] += 3
with gzip.open(os.path.join(outdir, "vocab.tsv.gz"), "wt", encoding="utf-8") as out:
    out.write("#words\n")
    for w, c in words.most_common():
        if c < 3: break
        out.write(f"{w}\t{c}\n")
    out.write("#brands\n")
    for key, c in brands.most_common():
        if c < 2: break
        out.write(f"{brand_case[key].most_common(1)[0][0]}\t{c}\n")

    # ---------- food nouns and "kind of" links, from the Open Food Facts category taxonomy
    # A category's last word is the kind of food it is ("Durum wheat macaroni" → macaroni) and its
    # parent's last word is the broader kind ("Durum wheat pasta" → pasta): macaroni is a pasta.
    def cat_head(nm):
        main = re.split(r"\b(?:with|in|from|for|of)\b", nm.lower())[0]
        ws = [w for w in re.findall(r"[a-z]+", main) if len(w) > 1]
        return root(ws[-1]) if ws else None
    # measures and generic words are never a food by themselves
    NOT_FOOD = {"slice", "piece", "cup", "can", "bottle", "jar", "pack", "package", "box", "bag", "serving", "portion",
                "stick", "strip", "cube", "chunk", "wedge", "ring", "drop", "shot", "spiral", "round", "ball", "cluster",
                "kit", "assortment", "blend", "alternative", "product", "food", "item", "variety", "style", "plant",
                "ready", "rich", "made", "os", "leave", "heart", "base", "filling", "sprinkle", "concentrate", "mix",
                "powder", "paste", "extract"}
    cat_heads = collections.Counter()
    kinds = collections.defaultdict(collections.Counter)
    for key, node in cats.items():
        nm = (node.get("name") or {}).get("en")
        if not nm or not key.startswith("en:"):
            continue
        h = cat_head(nm)
        if not h:
            continue
        cat_heads[h] += 1
        for parent in node.get("parents") or []:
            pn = ((cats.get(parent) or {}).get("name") or {}).get("en")
            ph = cat_head(pn) if pn else None
            if ph and ph != h and ph not in NOT_FOOD:
                kinds[h][ph] += 1
    foods = sorted(w for w, c in cat_heads.items()
                   if c >= 3 and head_last[w] >= 20 and head_last[w] / max(head_any[w], 1) >= 0.2
                   and w not in NOT_FOOD and not w.endswith("ed"))
    out.write("#foods\n")
    for w in foods:
        out.write(f"{w}\t{head_last[w]}\n")
    out.write("#kinds\n")
    for child, parents in sorted(kinds.items()):
        for parent, c in parents.most_common(4):
            out.write(f"{child} {parent}\t{c}\n")
    print(f"food nouns: {len(foods)}, kind links: {sum(min(4, len(p)) for p in kinds.values())}")
    print("  sample foods:", " ".join(foods[:60]))
    print("  macaroni is a:", dict(kinds.get("macaroni", {})), " pea is a:", dict(kinds.get("pea", {})))

# ---------- product index: most scanned first, then most complete
products.sort(key=lambda r: (-r[0], -r[1]))
seen = set()
top = []
for r in products:
    if r[2] in seen: continue
    seen.add(r[2]); top.append(r)
    if len(top) >= MAX_PRODUCTS: break

db_path = os.path.join(outdir, "products.db")
if os.path.exists(db_path): os.remove(db_path)
db = sqlite3.connect(db_path)
db.executescript("""
PRAGMA page_size = 4096;
CREATE TABLE products(id INTEGER PRIMARY KEY, code TEXT, name TEXT, brand TEXT, scans INTEGER,
  kcal REAL, protein REAL, carbs REAL, fat REAL, serving_qty REAL, serving_size TEXT, img TEXT, extra TEXT);
CREATE VIRTUAL TABLE fts USING fts4(content="", name, brand, keys, tokenize=simple);
CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT);
""")
for i, r in enumerate(top, start=1):
    scans, _, code, name, brand, kcal, pr, cb, ft, sq, ss, img, extra = r
    db.execute("INSERT INTO products VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", (i, code, name, brand, scans, kcal, pr, cb, ft, sq, ss, img, extra))
    keys = "".join(WORD.findall(clean(brand)))   # "mrsts", "greatvalue": brand typed without spaces
    db.execute("INSERT INTO fts(docid, name, brand, keys) VALUES(?,?,?,?)", (i, norm(name), norm(brand), keys))
db.execute("INSERT INTO fts(fts) VALUES('optimize')")
db.execute("INSERT INTO meta VALUES('count', ?)", (str(len(top)),))
db.commit()
db.execute("VACUUM")
db.close()
with open(db_path, "rb") as f_in, gzip.open(db_path + ".gz", "wb", compresslevel=9) as f_out:
    shutil.copyfileobj(f_in, f_out)
print(f"index: {len(top)} products, db {os.path.getsize(db_path)/1e6:.1f} MB, gz {os.path.getsize(db_path + '.gz')/1e6:.1f} MB")
print("with scans>0:", sum(1 for r in top if r[0] > 0))

# quick self-test
db = sqlite3.connect(db_path)
for q in ["mrs* ts* pierog*", "mrsts*", "bush* baked* bean*", "great* value* bread*", "chob* greek*"]:
    rows = db.execute("SELECT p.name, p.brand, p.scans FROM fts JOIN products p ON p.id = fts.docid WHERE fts MATCH ? ORDER BY p.scans DESC LIMIT 3", (q,)).fetchall()
    print(f"  {q!r}: {rows}")
