#!/usr/bin/env python3
"""Build the offline meal library (app/src/main/assets/meals.json.gz).

Inputs:
  mealdb_all.json  - every TheMealDB recipe (search.php?f=a..z)
  sr_legacy.json   - USDA FoodData Central "SR Legacy" foods (JSON download)

For every recipe each ingredient line ("2 tbsp", "olive oil") is turned into
grams and matched to a USDA food, so the whole recipe gets an estimated
calorie / protein / carb / fat total. Nothing here is a per-recipe fix: the
same rules run on every line.

A recipe is only kept when the ingredients we could NOT weigh are minor
(seasonings, water, garnish). Each kept recipe records which lines were
guessed so the app can say where the numbers came from.

Usage: build_meals.py mealdb_all.json sr_legacy.json out_dir [--report]
"""
import gzip, json, re, sys
from collections import defaultdict

# ---------------------------------------------------------------- words

# British / international kitchen words -> the word USDA uses. This is a
# vocabulary translation (like a dictionary), not a list of product fixes.
SYNONYMS = {
    "aubergine": "eggplant", "aubergines": "eggplant", "courgette": "zucchini",
    "courgettes": "zucchini", "coriander leaves": "coriander leaves",
    "spring onion": "spring onions", "scallion": "spring onions", "scallions": "spring onions",
    "green onions": "spring onions", "petit pois": "green peas", "petits pois": "green peas",
    "rocket": "arugula", "swede": "rutabaga", "prawn": "shrimp",
    "prawns": "shrimp", "king prawns": "shrimp", "tiger prawns": "shrimp",
    "mince": "ground", "minced": "ground", "double cream": "heavy cream",
    "single cream": "light cream", "whipping cream": "heavy cream",
    "caster sugar": "granulated sugar", "icing sugar": "powdered sugar",
    "plain flour": "all-purpose flour", "self-raising flour": "self-rising flour",
    "strong white bread flour": "bread flour", "corn flour": "cornstarch",
    "cornflour": "cornstarch", "bicarbonate of soda": "baking soda",
    "chilli": "chili", "chillies": "chili", "chilies": "chili",
    "tinned": "canned", "tomatos": "tomatoes", "tomato puree": "tomato paste",
    "passata": "tomato puree", "sweetcorn": "corn", "beetroot": "beets",
    "yoghurt": "yogurt", "natural yogurt": "plain yogurt",
    "rapeseed oil": "canola oil", "ground nut oil": "peanut oil",
    "groundnut oil": "peanut oil", "sunflower oil": "sunflower oil",
    "digestive biscuits": "graham crackers", "biscuits": "cookies",
    "golden syrup": "cane syrup", "black treacle": "molasses",
    "treacle": "molasses", "muscovado sugar": "brown sugar",
    "demerara sugar": "brown sugar", "dark brown soft sugar": "brown sugar",
    "light brown soft sugar": "brown sugar", "golden caster sugar": "granulated sugar",
    "rice noodles": "rice noodles",
    "pak choi": "bok choy", "mangetout": "snow peas", "broad beans": "fava beans",
    "butter beans": "lima beans", "haricot beans": "navy beans",
    "gammon": "ham", "streaky bacon": "bacon", "back bacon": "canadian bacon",
    "challots": "shallots", "shallot": "shallots",
    "stock cube": "broth cubes", "stock cubes": "broth cubes",
    "unsalted": "without salt", "breadcrumbs": "bread crumbs", "panko": "bread crumbs",
    "ketchup": "catsup", "tomato ketchup": "catsup", "dry sherry": "dessert wine dry",
    "sherry": "dessert wine", "brandy": "distilled", "rum": "distilled rum", "vodka": "distilled",
    "whisky": "distilled", "whiskey": "distilled", "baguette": "french bread",
    "scotch bonnet": "hot chili pepper", "zest": "peel", "seed oil": "oil",
    "bell pepper": "sweet pepper", "red pepper": "sweet red pepper",
    "green pepper": "sweet green pepper", "yellow pepper": "sweet yellow pepper",
    "red chili": "hot chili red", "green chili": "hot chili green",
    "cannellini": "white", "lemongrass": "lemon grass", "natural yoghurt": "plain yogurt",
    "chili flakes": "red cayenne pepper", "chilli flakes": "red cayenne pepper",
    "red pepper flakes": "red cayenne pepper", "crushed red pepper": "red cayenne pepper",
    "coconut flakes": "dried coconut meat", "desiccated coconut": "dried coconut meat",
    "vegetable stock": "vegetable broth", "beef broth": "beef stock", "chicken broth": "chicken stock",
    "soya bean": "soybeans", "soy bean": "soybeans", "five spice": "five spice",
    "fast action yeast": "active dry yeast", "instant yeast": "active dry yeast",
    "dried yeast": "active dry yeast",
    "creme fraiche": "sour cream", "crème fraîche": "sour cream",
    "gruyère": "gruyere", "goats cheese": "goat cheese",
    "egg plants": "eggplant", "eggplants": "eggplant", "hotsauce": "hot sauce",
    "chickpeas": "chickpeas", "garbanzo": "chickpeas", "porridge oats": "oats",
    "rolled oats": "oats", "sultanas": "raisins", "beef mince": "ground beef",
    "lamb mince": "ground lamb", "pork mince": "ground pork",
    "minced beef": "ground beef", "minced pork": "ground pork",
    "minced lamb": "ground lamb", "lardons": "bacon", "pancetta": "bacon",
    "chorizo": "chorizo", "jam": "jams and preserves", "custard": "pudding vanilla",
    "cornichons": "pickles", "gherkins": "pickles", "dill pickles": "pickles dill",
    # Every dry pasta shape has the same nutrition in USDA ("Pasta, dry").
    "spaghetti": "pasta", "linguine": "pasta", "penne": "pasta", "fusilli": "pasta",
    "tagliatelle": "pasta", "fettuccine": "pasta", "fettucine": "pasta", "rigatoni": "pasta",
    "farfalle": "pasta", "bowtie": "pasta", "orzo": "pasta", "paccheri": "pasta",
    "lasagne sheets": "pasta", "lasagna sheets": "pasta", "lasagne": "pasta", "lasagna": "pasta",
    "conchiglie": "pasta", "orecchiette": "pasta", "pappardelle": "pasta", "ziti": "pasta",
    "vermicelli pasta": "pasta", "pasta pasta": "pasta",
    "glace cherries": "maraschino cherries", "glace cherry": "maraschino cherries",
    "black eyed peas": "cowpeas", "ice cubes": "water", "ice cream": "ice cream", "ice": "water", "black eyed beans": "cowpeas", "borlotti": "cranberry",
    "chocolate chips": "semisweet chocolate", "fries": "french fried potatoes",
    "french fries": "french fried potatoes", "chocolate chip": "semisweet chocolate", "polenta": "cornmeal",
    "maize": "corn", "plain yogurt": "plain yogurt", "soya": "soy",
    "pinto": "pinto", "rice wine": "rice wine", "mirin": "rice wine",
    "shaoxing": "rice wine", "vermicelli": "rice noodles",
    "filo": "phyllo", "fillo": "phyllo", "ladyfingers": "ladyfingers",
    "savoiardi": "ladyfingers", "mascarpone": "mascarpone",
}

# Words that only describe preparation; they never decide which food it is.
PREP = set("""chopped diced sliced minced crushed grated finely roughly thinly
thickly freshly fresh large small medium big little whole halved quartered
peeled deseeded seeded trimmed beaten softened melted room temperature cold
warm hot boiling to taste optional cubed shredded torn picked washed rinsed
drained free-range free range organic seperated separated thin thick
softened mashed steamed boiled cooked uncooked heaped heaping level rounded generous
scant packed loosely good quality handful bunch pinch of
for the and or a an few some extra about approx approximately cut into
pieces chunks strips rings wedges leaves sprigs sprig stalks stalk
""".split())

STAPLES = set("""salt pepper water ice oil sugar""".split())

# Seasonings / garnish: lines we may leave unweighed without hurting the
# estimate much (each is a few calories at the amounts recipes use).
MINOR = re.compile(r"\b(salt|pepper|water|ice|herb|parsley|coriander|cilantro|"
                   r"basil|mint|dill|thyme|rosemary|oregano|sage|bay|chives|"
                   r"tarragon|marjoram|cumin|paprika|cinnamon|nutmeg|clove|"
                   r"cardamom|turmeric|ginger|garlic|chil+i|cayenne|allspice|"
                   r"saffron|vanilla|extract|essence|spice|seasoning|masala|"
                   r"powder|flakes|zest|vinegar|fish sauce|soy sauce|worcestershire|"
                   r"hot sauce|tabasco|mustard|lemon|lime|yeast|baking|bicarbonate|soda|"
                   r"colou?ring|gelatin|leaves|leaf|stick|pod|star anise|"
                   r"lemongrass|galangal|kaffir|stock cube|bouillon|cream of tartar|"
                   r"sprinkles|edible|garnish)\b")

UNICODE_FRAC = {"½": .5, "¼": .25, "¾": .75, "⅓": 1 / 3, "⅔": 2 / 3,
                "⅛": .125, "⅜": .375, "⅝": .625, "⅞": .875}

# ---------------------------------------------------------------- USDA

NUTR = {1008: "kcal", 1003: "p", 1004: "f", 1005: "c", 2047: "kcal_at", 2048: "kcal_sp"}

# USDA food groups whose entries are never a plain recipe ingredient.
BAD_GROUPS = {"Baby Foods", "Fast Foods", "Restaurant Foods", "Meals, Entrees, and Side Dishes",
              "American Indian/Alaska Native Foods"}

# Description words that mark an unusual form of the food. They cost points
# unless the ingredient itself uses the word.
ODD = {"dehydrated": 6, "dried": 1, "frozen": 2, "canned": 2, "babyfood": 20,
       "infant": 20, "imitation": 8, "meatless": 10, "vegetarian": 6, "low": 4,
       "reduced": 4, "less": 4, "lowfat": 4, "nonfat": 4, "free": 5, "light": 3,
       "diet": 6, "sweetened": 2, "unsweetened": 1, "instant": 3, "mix": 5,
       "prepared": 2, "cooked": 3, "boiled": 2, "fried": 4, "roasted": 1,
       "braised": 2, "stewed": 2, "microwaved": 3, "commercial": 1,
       "industrial": 5, "school": 6, "lunch": 4, "enriched": 0, "unenriched": 1,
       "salted": 0, "unsalted": 1, "powder": 3, "concentrate": 4, "juice": 4,
       "dry": 0, "mature": 0, "sprouted": 4, "pickled": 4, "smoked": 2,
       "flavored": 4, "flavor": 4, "fortified": 2, "vitamin": 0, "added": 0, "nfs": 1,
       "toddler": 20, "formula": 20, "cubes": 8, "cubed": 6, "condensed": 6,
       "bouillon": 6, "granules": 6, "solution": 5, "deli": 6, "prepackaged": 4, "rotisserie": 4, "seasoned": 3,
       "roll": 6, "dressing": 6, "root": 0, "ground": 2, "seed": 2, "based": 4, "leaves": 0, "leaf": 0, "peel": 0, "tops": 0, "bulb": 0, "extra": 0, "virgin": 0, "loaf": 6, "luncheon": 6, "average": 0, "year": 0, "round": 0,
       "type": 0, "varieties": 0, "mixed": 0, "species": 0, "generic": 0, "additives": 0, "sodium": 1,
       "spread": 6, "topping": 6, "candies": 8, "candy": 8, "glazed": 5,
       "breaded": 6, "battered": 6, "honey": 3, "sauce": 4, "soup": 6,
       "substitute": 8, "syrup": 4, "oil": 6, "extract": 6, "butter": 6,
       "flour": 6, "milk": 3, "paste": 4, "crackers": 6, "cracker": 6,
       "chips": 6, "bun": 6, "buns": 6, "pie": 6, "cake": 6, "cookies": 6,
       "salad": 0, "cooking": 0, "raw": 0, "fresh": 0, "whole": 0, "all": 0,
       "skin": 1, "separable": 0, "lean": 0, "fat": 0, "only": 0, "meat": 0,
       "select": 1, "choice": 0, "grades": 0, "trimmed": 0, "regular": 0,
       "ready": 0, "serve": 0, "with": 0, "without": 0, "and": 0, "or": 0,
       "of": 0, "includes": 0, "the": 0, "in": 0}

# Raw form is what recipes weigh (meat, veg); for these USDA groups the raw
# entry is preferred.
RAW_GROUPS = {"Vegetables and Vegetable Products", "Fruits and Fruit Juices",
              "Beef Products", "Pork Products", "Lamb, Veal, and Game Products",
              "Poultry Products", "Finfish and Shellfish Products",
              "Legumes and Legume Products", "Nut and Seed Products", "Spices and Herbs",
              "Sausages and Luncheon Meats"}

MEAT_GROUPS = {"Beef Products", "Pork Products", "Lamb, Veal, and Game Products",
               "Poultry Products", "Finfish and Shellfish Products", "Sausages and Luncheon Meats"}

# When a recipe names only the plain staple, kitchens mean the ordinary
# form: "milk" is whole cow's milk, "sugar" is white granulated sugar.
# These are the default meanings of bare words, not product fixes; any
# extra word in the recipe ("brown sugar", "skimmed milk") goes through
# the normal matching instead.
KITCHEN_DEFAULTS = {
    "milk": "Milk, whole, 3.25% milkfat, with added vitamin D",
    "egg": "Egg, whole, raw, fresh",
    "sugar": "Sugars, granulated",
    "flour": "Wheat flour, white, all-purpose, enriched, bleached",
    "tomato": "Tomatoes, red, ripe, raw, year round average",
    "mushroom": "Mushrooms, white, raw",
    "chicken": "Chicken, broilers or fryers, meat only, raw",
    "pork": "Pork, fresh, composite of trimmed retail cuts (leg, loin, shoulder), separable lean only, raw",
    "ground beef": "Beef, ground, 80% lean meat / 20% fat, raw",
    "greek yogurt": "Yogurt, Greek, plain, whole milk",
    "mayonnaise": "Salad dressing, mayonnaise, regular",
    "beef": "Beef, composite of trimmed retail cuts, separable lean and fat, trimmed to 1/8\" fat, all grades, raw",
    "lamb": "Lamb, composite of trimmed retail cuts, separable lean and fat, trimmed to 1/4\" fat, choice, raw",
    "bread": "Bread, white, commercially prepared (includes soft bread crumbs)",
    "pepper": "Spices, pepper, black",
    "butter": "Butter, salted",
    "oil": "Oil, olive, salad or cooking",
    "vegetable oil": "Oil, canola",
    "rice": "Rice, white, long-grain, regular, raw, enriched",
    "cheese": "Cheese, cheddar (Includes foods for USDA's Food Distribution Program)",
    "cream": "Cream, fluid, light (coffee cream or table cream)",
    "yogurt": "Yogurt, plain, whole milk",
    "wine": "Alcoholic beverage, wine, table, all",
    "pasta": "Pasta, dry, enriched",
    "noodle": "Noodles, egg, dry, enriched",
    "bacon": "Pork, cured, bacon, unprepared",
    "shrimp": "Crustaceans, shrimp, raw",
    "mustard": "Mustard, prepared, yellow",
    "yeast": "Leavening agents, yeast, baker's, active dry",
    "vinegar": "Vinegar, distilled",
    "chili": "Peppers, hot chili, red, raw",
    "fish": "Fish, cod, Atlantic, raw",
    "white fish": "Fish, cod, Atlantic, raw",
    "sausage": "Pork sausage, link/patty, unprepared",
    "ham": "Ham, sliced, regular (approximately 11% fat)",
    "stock": "Soup, stock, chicken, home-prepared",
    "broth": "Soup, stock, chicken, home-prepared",
}


# USDA writes many foods as "<category>, <food>": "Spices, cumin",
# "Nuts, almonds", "Oil, olive". For these the second part is the food.
CATEGORY_LABELS = {"cheese", "spices", "spice", "nuts", "seeds", "oil", "sugars", "leavening agents",
                   "alcoholic beverage", "beverages", "soup", "sauce", "crustaceans",
                   "mollusks", "fish", "beans", "peppers", "tomato products", "vinegar",
                   "salad dressing", "seaweed", "game meat"}

# A description part that is only a piece of the food ("Potatoes, raw,
# skin") means USDA measured just that piece.
PART_ONLY = {"separable fat", "leafy tips", "skin", "peel", "tops", "leaves", "seeds", "kernels", "germ", "bran", "hulls",
             "tops only", "skin only", "peel only", "leaves only"}


def words(s):
    return re.findall(r"[a-z0-9]+", s.lower().replace("%", ""))


def stem(w):
    if len(w) > 4 and w.endswith("ies"):
        return w[:-3] + "y"
    if len(w) > 4 and w.endswith("oes"):
        return w[:-2]
    if len(w) > 4 and (w.endswith("ches") or w.endswith("shes") or w.endswith("sses")):
        return w[:-2]
    if len(w) > 3 and w.endswith("s") and not w.endswith("ss") and not w.endswith("us"):
        return w[:-1]
    return w


def head_part(seg):
    """Words of a description segment before 'made from' / 'with' / '('."""
    seg = re.split(r"\(|\bmade\b|\bwith\b|\bwithout\b", seg)[0]
    return [stem(w) for w in words(seg)]


def load_sr(path):
    raw = json.load(open(path))
    foods = raw.get("SRLegacyFoods") or raw
    out = []
    for f in foods:
        group = (f.get("foodCategory") or {}).get("description", "")
        n = {}
        for x in f.get("foodNutrients", []):
            k = NUTR.get(x["nutrient"]["id"])
            if k and x.get("amount") is not None:
                n[k] = x["amount"]
        kcal = n.get("kcal", n.get("kcal_at", n.get("kcal_sp")))
        if kcal is None:
            continue
        portions = []
        for p in f.get("foodPortions", []):
            g = p.get("gramWeight")
            if not g:
                continue
            unit = (p.get("measureUnit") or {}).get("name", "")
            mod = p.get("modifier") or ""
            amt = p.get("amount") or 1
            label = (unit if unit and unit != "undetermined" else "") + " " + mod
            portions.append((label.strip().lower(), amt, g))
        desc = f["description"]
        out.append({
            "desc": desc, "group": group, "fdc": f.get("fdcId"),
            "kcal": kcal, "p": n.get("p", 0), "c": n.get("c", 0), "f": n.get("f", 0),
            "portions": portions,
        })
    return out


class Matcher:
    def __init__(self, foods):
        self.foods = [f for f in foods if f["group"] not in BAD_GROUPS]
        self.by_desc = {f["desc"]: f for f in foods}
        firsts = defaultdict(int)
        for f in self.foods:
            firsts[f["desc"].split(",")[0].strip().lower()] += 1
        # A first segment shared by many foods is a class ("Spices, cumin",
        # "Oil, olive", "Nuts, almonds"): the next segment names the food.
        self.classes = {k for k, v in firsts.items() if v >= 8 and " " not in k}
        self.food_nouns = set()
        for f in self.foods:
            segs = [s.strip().lower() for s in f["desc"].split(",")]
            f["segs"] = segs
            f["words"] = [stem(w) for w in words(f["desc"])]
            f["wset"] = set(f["words"])
            f["head0"] = set(head_part(segs[0]))
            f["label"] = segs[0] in CATEGORY_LABELS
            f["seg_of"] = {}
            for i, sg in enumerate(segs):
                hp = set(head_part(sg))
                outside = set(stem(w) for w in words(re.sub(r"\(.*?\)|\(.*$", " ", sg)))
                for w in words(sg):
                    # words after "made from" / "with" describe it (8); words in
                    # parentheses are only notes (9)
                    sw = stem(w)
                    f["seg_of"].setdefault(sw, i if sw in hp else (8 if sw in outside else 9))
            f["brand"] = bool(re.search(r"\b[A-Z]{3,}\b", f["desc"].replace("USDA", "")))
            if segs[0] not in CATEGORY_LABELS:
                self.food_nouns |= set(head_part(segs[0]))
        self.food_nouns -= set(ODD) | {"white", "red", "green", "yellow", "black", "sweet", "hot", "wild"}
        self.raw_heads = {f["segs"][0] for f in self.foods if "raw" in f["wset"] or "fresh" in f["wset"]}
        self.by_word = defaultdict(list)
        for i, f in enumerate(self.foods):
            for w in f["wset"]:
                self.by_word[w].append(i)
        self.vocab = set(self.by_word)
        missing = [v for v in KITCHEN_DEFAULTS.values() if v not in self.by_desc]
        if missing:
            raise SystemExit("KITCHEN_DEFAULTS not in USDA data: %s" % missing)
        self.cache = {}

    def fix_word(self, w):
        """A word USDA never uses but one letter away from one it does
        ("cardomom" -> "cardamom")."""
        if w in self.vocab or len(w) < 6:
            return w
        best = None
        for v in sorted(self.vocab):
            if abs(len(v) - len(w)) <= 1 and v[0] == w[0] and edit1(v, w):
                if best is None or len(self.by_word[v]) > len(self.by_word[best]):
                    best = v
        return best or w

    def normal(self, name):
        s = " " + name.lower().strip() + " "
        s = re.sub(r"\(.*?\)", " ", s)
        s = s.replace("-", " ")
        for k in sorted(SYNONYMS, key=len, reverse=True):
            s = re.sub(r"\b" + re.escape(k.replace("-", " ")) + r"\b", SYNONYMS[k], s)
        ws = [w for w in words(s) if w not in PREP]
        return [self.fix_word(stem(w)) for w in ws]

    def match(self, name):
        if name in self.cache:
            return self.cache[name]
        ws = self.normal(name)
        # Words after the food that only name a piece of it ("garlic clove",
        # "cinnamon stick", "basil leaves") are tried both ways.
        tries = [(ws, 0)]
        while len(tries[-1][0]) > 1 and tries[-1][0][-1] in PIECE_WORDS:
            tries.append((tries[-1][0][:-1], 1))
        best = None
        for want, cost in tries:
            key = " ".join(want)
            if key in KITCHEN_DEFAULTS and KITCHEN_DEFAULTS[key] in self.by_desc:
                f = self.by_desc[KITCHEN_DEFAULTS[key]]
                best = (cost, f, key)
                break
            # Also try dropping words from the front ("basmati rice" ->
            # "rice" when USDA has no basmati); every dropped word costs.
            for drop in range(len(want)):
                w2 = want[drop:]
                k2 = " ".join(w2)
                if drop and len(w2) == 1 and w2[0] in GENERIC_HEADS:
                    break   # "doner meat" is not just any "meat"
                if drop and k2 in KITCHEN_DEFAULTS and KITCHEN_DEFAULTS[k2] in self.by_desc:
                    sc = cost * 3 + 14 * drop
                    if best is None or sc < best[0]:
                        best = (sc, self.by_desc[KITCHEN_DEFAULTS[k2]], k2)
                    continue
                cand = set()
                for w in w2:
                    cand |= set(self.by_word.get(w, []))
                    cand |= self.compound(w)
                scored = [(round(self.score(want, w2, self.foods[i]) + cost * 3 + 5 * drop, 3), i) for i in cand]
                scored = [x for x in scored if x[0] < 60]
                if scored:
                    scored.sort()
                    if best is None or scored[0][0] < best[0]:
                        best = (scored[0][0], self.foods[scored[0][1]], k2)
            if best and best[0] < 8:
                break
        out = None
        if best and best[0] > MAX_SCORE:
            best = None
        if best:
            out = dict(best[1], _score=round(best[0], 1), _want=best[2])
            # The recipe asked for a different form (dried, powdered) than the
            # food found: nutrition per gram can be far apart, so it's a guess.
            fw = set(stem(w) for w in words(best[1]["desc"]))
            spice = best[1]["group"] == "Spices and Herbs"
            same = {   # forms USDA writes another way
                "dry": {"dried", "mature", "wine", "mix", "dehydrated"},
                "dried": {"dry", "mature", "dehydrated"},
                "powder": {"ground", "mix", "dry"},
                "powdered": {"ground", "mix", "dry", "powdered"},
                "frozen": {"raw"},   # frozen raw food: same nutrition as fresh
            }
            out["_formmiss"] = any(
                w in FORM_WORDS and w not in fw and w + "d" not in fw
                and not (fw & same.get(w, set()))
                and not (spice and w in ("dried", "dry", "smoked", "powder"))
                for w in ws)
        self.cache[name] = out
        return out

    def compound(self, w):
        """Foods whose word ends with w ("spearmint" for "mint")."""
        if len(w) < 4:
            return set()
        hit = set()
        for v in self.vocab:
            if len(v) > len(w) + 2 and v.endswith(w):
                hit |= set(self.by_word[v])
        return hit

    def has(self, f, w):
        if w in f["wset"]:
            return 0
        if w + "ed" in f["wset"] or w + "d" in f["wset"]:
            return 0.3
        for v in f["wset"]:
            if len(v) > len(w) + 2 and v.endswith(w) and len(w) >= 4:
                return 1
        return None

    def score(self, full, want, f):
        s = 0.0
        miss = 0
        for w in full:
            h = self.has(f, w)
            if h is None:
                miss += 1
                s += 14 if w in want else 4
            else:
                s += 3 * h
        if miss == len(full):
            return 99
        head = want[-1]
        # A named variety we could not find ("tamarind paste") must not be
        # swapped for another variety ("Nuts, almond paste"): extra naming
        # words next to the head then mean a different food.
        qual_missing = [w for w in full[:-1] if self.has(f, w) is None and w not in ODD and w not in COLORS]
        if qual_missing:
            # USDA knows the word, just not for this food: likely another product.
            if any(w in self.vocab for w in qual_missing):
                s += 6
            hs = f["seg_of"].get(head, 0)
            for w in sorted(f["wset"]):
                if w in full or ODD.get(w, 1) == 0 or w in COLORS:
                    continue
                sg = f["seg_of"].get(w, 9)
                if f["label"] and sg == 0:
                    continue
                if sg in (hs, hs + 1) or (w in self.food_nouns and sg < 9):
                    s += 8
                    break
        # Where the food's own name sits in USDA's description: first part
        # ("Onions, raw") is best; right after a category label ("Spices,
        # cumin") is nearly as good; anywhere else means it is a different
        # food that only contains it ("Bagels, egg").
        seg = f["seg_of"].get(head)
        if head in f["head0"]:
            if f["label"]:
                s += 3   # "Sauce, steak" is not what "tomato sauce" names

        elif seg == 1:
            s += 1 if f["label"] else 4
            # "Cookies, sugar" is a cookie, "Yogurt, vanilla" a yogurt.
            if not f["label"] and any(w in self.food_nouns and w not in full for w in f["head0"]):
                s += 8
        elif seg is not None and seg < 9:
            s += 6
        else:
            s += 12
        for w in sorted(set(f["words"])):
            if w in full:
                continue
            seg = f["seg_of"].get(w, 9)
            if seg == 0:
                s += 0.3 if f["label"] else 2.0
            elif seg == 1:
                s += 0.8
            else:
                s += 0.3
            s += ODD.get(w, 0)
            if w in self.food_nouns and w not in ODD and seg <= 8 and not (seg == 0 and f["label"]):
                s += 3
        if f["brand"]:
            s += 6
        if any(sg in PART_ONLY for sg in f["segs"][1:]):
            s += 5
        if (f["group"] in RAW_GROUPS and "raw" not in f["wset"] and "fresh" not in f["wset"]
                and (f["segs"][0] in self.raw_heads or f["group"] in MEAT_GROUPS)):
            if not any(w in full for w in ("cooked", "dried", "canned", "frozen", "roasted", "ground", "powder", "toasted")):
                s += 3
        return s


FORM_WORDS = {"dried", "dry", "dehydrated", "powder", "powdered", "freeze", "smoked", "salted",
              "cured", "candied", "condensed", "evaporated", "concentrate", "frozen", "canned", "cooked"}

COLORS = {"red", "green", "yellow", "white", "black", "brown", "orange", "purple", "golden", "dark", "light"}

# Words too general to name a food on their own once its qualifier is gone.
GENERIC_HEADS = {"meat", "sauce", "paste", "powder", "mix", "seasoning", "spice", "cut",
                 "fruit", "vegetable", "dressing", "filling", "pastry", "dough", "bar",
                 "juice", "nest", "base", "blend", "drink", "cordial", "essence", "water",
                 "jam", "cake", "bun", "roll", "stuffing", "marinade", "glaze", "crumb"}

# Above this the closest USDA food is a different food: leave it unmatched.
MAX_SCORE = 22

PIECE_WORDS = {"powder", "clove", "stick", "leave", "leaf", "sprig", "pod", "fillet", "stalk",
               "head", "bulb", "piece", "slice", "cube", "sheet", "strand", "thread"}


def edit1(a, b):
    if a == b:
        return True
    if len(a) == len(b):
        return sum(x != y for x, y in zip(a, b)) == 1
    if len(a) > len(b):
        a, b = b, a
    for i in range(len(b)):
        if b[:i] + b[i + 1:] == a:
            return True
    return False


# ---------------------------------------------------------------- measures

UNIT_ML = {
    "ml": 1, "millilitre": 1, "milliliter": 1, "millilitres": 1, "milliliters": 1, "mls": 1,
    "l": 1000, "litre": 1000, "liter": 1000, "litres": 1000, "liters": 1000, "ltr": 1000,
    "cl": 10, "dl": 100,
    "cup": 236.6, "cups": 236.6, "c": 236.6,
    "tbsp": 14.8, "tbs": 14.8, "tblsp": 14.8, "tbls": 14.8, "tablespoon": 14.8,
    "tablespoons": 14.8, "tbl": 14.8, "tb": 14.8, "tbsps": 14.8, "tbsps.": 14.8,
    "tsp": 4.93, "teaspoon": 4.93, "teaspoons": 4.93, "tspn": 4.93, "tsps": 4.93,
    "pint": 473, "pints": 473, "quart": 946, "fl": 29.6, "floz": 29.6,
    "dash": 0.6, "dashes": 0.6, "splash": 5, "drizzle": 5, "drop": 0.05, "drops": 0.05,
    "shot": 44, "glass": 150,
}
UNIT_G = {"g": 1, "gr": 1, "gram": 1, "grams": 1, "gms": 1, "kg": 1000, "kilo": 1000,
          "kilogram": 1000, "oz": 28.35, "ounce": 28.35, "ounces": 28.35,
          "lb": 453.6, "lbs": 453.6, "pound": 453.6, "pounds": 453.6,
          "pinch": 0.4, "pinches": 0.4}
# Counted things whose size is set by the measure word, in grams.
COUNT_G = {"can": 400, "cans": 400, "tin": 400, "tins": 400, "jar": 350,
           "packet": 200, "package": 250, "pack": 250, "bag": 200,
           "handful": 30, "handfuls": 30, "knob": 15, "sprig": 1, "sprigs": 1,
           "bunch": 30, "leaves": 0.5, "leaf": 0.5, "clove": 4, "cloves": 4,
           "slice": 30, "slices": 30, "stick": None, "sticks": None,
           "cube": 10, "cubes": 10, "sheet": None, "sheets": None, "rasher": 23,
           "rashers": 23, "sprig": 1, "sprigs": 1, "fillet": None, "fillets": None, "piece": None,
           "pieces": None, "head": None, "heads": None, "stalk": 40,
           "stalks": 40, "small": None, "medium": None, "large": None, "whole": None}

ZERO = re.compile(r"^(to taste|to serve|to garnish|garnish|for garnish|as required|"
                  r"as needed|optional|for frying|for brushing|for greasing|for dusting|"
                  r"dusting|to glaze|for the tin|top|topping|sprinkling|sprinkle|"
                  r"for deep frying|for deep-frying|for shallow frying|drizzle|"
                  r"to fry|garnishing|for coating)$")


def small_amount(meas):
    """True when a line we could not match is a seasoning-sized amount
    (a pinch, a teaspoon, a few grams), so leaving it out barely moves
    the total."""
    m = meas.lower().strip()
    if not m or ZERO.match(m) or re.search(r"to taste|garnish|to serve|pinch|dash|sprig|leaves|handful", m):
        return True
    count, rest = parse_measure(m)
    unit = rest[0] if rest else ""
    count = 1 if count is None else count
    if unit in UNIT_G:
        return count * UNIT_G[unit] <= 20
    u = unit.rstrip(".")
    if u in UNIT_ML:
        return count * UNIT_ML[u] <= 30
    if not rest or all(w in PREP for w in rest) or unit in ("clove", "cloves", "stalk", "stalks", "stick", "sticks", "pod", "pods"):
        return count <= 4
    return False


def num(tok):
    tok = tok.strip()
    for k, v in UNICODE_FRAC.items():
        if tok.endswith(k):
            head = tok[:-1]
            return (float(head) if head else 0) + v
    m = re.fullmatch(r"(\d+)/(\d+)", tok)
    if m:
        return int(m.group(1)) / int(m.group(2))
    m = re.fullmatch(r"\d+(?:\.\d+)?", tok)
    if m:
        return float(tok)
    return None


NUM_WORDS = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7,
             "eight": 8, "nine": 9, "ten": 10, "twelve": 12, "half": 0.5, "a": 1, "an": 1,
             "dozen": 12, "quarter": 0.25}

# Size words change how big one item is; they are never preparation.
SIZES = {"small", "medium", "large", "big", "whole", "extra"}

# Weight of one item when USDA lists none for that food (typical raw
# weights). Counted whole spices weigh well under a gram each.
ITEM_G = {"shallot": 30, "prawn": 15, "shrimp": 15, "scallop": 20, "floret": 11,
          "bulb": 45, "head": 45, "walnut": 4, "almond": 1.2, "date": 8, "prune": 9,
          "apricot": 8, "lemongrass": 20, "lemon grass": 20, "celeriac": 600,
          "squid": 120, "sprig": 1, "leaf": 0.4, "pod": 0.3, "cardamom": 0.3,
          "clove": 0.1, "bay": 0.2, "peppercorn": 0.05, "star anise": 0.5,
          "cinnamon": 2.6, "vanilla": 3, "chili": 15, "chilli": 15, "chile": 15}

# Item counts that come from a guess rather than USDA or the recipe's own
# weight. Recipes where such guesses carry much of the calories are left out.
GUESS_HOWS = {"oil for cooking (1 tbsp estimate)", "jar", "packet", "package", "pack", "bag",
              "handful", "handfuls", "bunch", "knob", "slice", "slices", "cube", "cubes",
              "item (typical weight)", "small (from medium)", "large (from medium)", "cm piece"}


def parse_measure(meas):
    """-> (count or None, remaining words)."""
    s = meas.lower().strip()
    s = s.replace("–", "-").replace(",", " ").replace(" ", " ")
    # "75g/3oz", "Juice/zest of one": the first way of saying it is enough.
    s = re.sub(r"^([^/]*?[a-z½¼¾⅓⅔⅛]+)\s*/\s*\S+", r"\1", s)
    # "2 x 400g tins" -> count of 2 x weight
    m = re.match(r"^(\d+)\s*x\s*(\d+(?:\.\d+)?)\s*(g|ml|kg|oz)\b(.*)", s)
    if m:
        return float(m.group(1)) * float(m.group(2)), [m.group(3)] + m.group(4).split()
    s = re.sub(r"(\d)-([½¼¾⅓⅔⅛])", r"\1\2", s)          # 1-⅓
    s = re.sub(r"(\d)-(\d+/\d+)", r"\1 \2", s)            # 1-1/2 (mixed number)
    for k in UNICODE_FRAC:
        s = s.replace(k, " " + k + " ")
    s = re.sub(r"(\d)\s+([½¼¾⅓⅔⅛])", r"\1\2", s)
    s = re.sub(r"(\d)([a-z])", r"\1 \2", s)             # 100g -> 100 g
    toks = s.split()
    total, i = None, 0
    while i < len(toks):
        t = toks[i]
        v = num(t)
        if v is None:
            m = re.fullmatch(r"(\d+(?:\.\d+)?|\d+/\d+)-(\d+(?:\.\d+)?|\d+/\d+)", t)
            if m:
                v = (num(m.group(1)) + num(m.group(2))) / 2      # "2-3": middle
        if v is None and t in NUM_WORDS and (total is None):
            v = NUM_WORDS[t]
        if v is None:
            if total is not None and t in ("to", "-", "or") and i + 1 < len(toks) and num(toks[i + 1]) is not None:
                total = (total + num(toks[i + 1])) / 2
                i += 2
                continue
            break
        total = (total or 0) + v
        i += 1
    rest = [w for w in toks[i:] if w not in ("of", "the", "x", "approx", "about", "around")]
    # "juice of 1", "zest of one lemon": the number comes after the word
    if total is None and rest and rest[0] in ("juice", "zest", "grated", "pod", "pods"):
        for j, w in enumerate(rest[1:], 1):
            v = num(w) if num(w) is not None else NUM_WORDS.get(w)
            if v is not None:
                total = v
                rest = rest[:j] + rest[j + 1:]
                break
    return total, rest


ODD_PORTION = {"whipped", "crumbs", "crumbled", "pieces", "unpacked", "sifted", "brownulated",
               "unsifted", "ground", "slices", "sliced", "chopped", "diced", "cubes", "cubed",
               "shredded", "grated", "mashed", "pureed", "halves", "whole", "strips", "rings",
               "florets", "pared", "flaked", "spooned", "stirred", "dry", "cooked"}


def portion_grams(food, *keys, hint=()):
    """Grams of one 'key' portion from USDA ('cup', 'tbsp', 'medium'...).
    Size words must lead the label: "slice, medium" is a slice, not a
    medium onion. Among several cups, the plain one wins unless the recipe
    line says how it is cut ("1 cup chopped")."""
    for key in keys:
        best = None
        for label, amt, g in food["portions"]:
            lw = words(label.split("(")[0])
            if key in SIZES:
                if lw and lw[0] == key:
                    return g / amt
                continue
            if not (key in lw or (key == "tbsp" and "tablespoon" in lw) or (key == "tsp" and "teaspoon" in lw)):
                continue
            cost = sum(1 for w in lw if w in ODD_PORTION and w not in hint) * 2
            if ("melted" in lw or "whipped" in lw) and not ({"melted", "whipped"} & hint):
                cost += 3
            cost -= sum(1 for w in lw if w in hint)
            cost += 0.1 * len(lw)
            if best is None or cost < best[0]:
                best = (cost, g / amt)
        if best:
            return best[1]
    return None


NOT_WHOLE = {"cup", "cups", "tbsp", "tablespoon", "tsp", "teaspoon", "oz", "lb", "pat", "serving",
             "nlea", "package", "container", "slice", "strip", "ring", "rings", "wedge", "piece",
             "pieces", "stalk", "stick", "sprig", "leaf", "leaves", "floret", "spear", "clove",
             "cloves", "fl", "can", "jar", "bottle", "packet", "portion", "g", "grams", "bar"}


def each_grams(food, name=""):
    """Weight of one whole item from USDA (medium first), else a typical weight."""
    g = portion_grams(food, "medium")
    if g:
        return g, "each (USDA)"
    for label, amt, gw in food["portions"]:
        lw = words(label)
        if lw and lw[0] not in NOT_WHOLE:
            return gw / amt, "each (USDA)"
    # Foods counted by their natural piece: garlic in cloves, bacon and
    # bread in slices, chicken in breasts/thighs, chops, fillets, links.
    for key in ("clove", "stalk", "slice", "breast", "thigh", "leg", "drumstick", "wing", "chop",
                "fillet", "steak", "link", "patty", "piece"):
        for label, amt, gw in food["portions"]:
            lw = words(label)
            if lw and lw[0] in (key, key + "s"):
                return gw / amt, key + " (USDA)"
    n = " " + name.lower() + " "
    for k in sorted(ITEM_G, key=len, reverse=True):
        if re.search(r"\b" + k, n):
            return ITEM_G[k], "item (typical weight)"
    if food["group"] == "Spices and Herbs":
        return 0.5, "item (typical weight)"
    return None, "no item weight"


def to_grams(meas, food, ing_name):
    """-> (grams, how) or (None, reason). how explains where grams came from."""
    raw = meas.lower().strip()
    if food["group"] == "Fats and Oils" and re.search(r"\bfry|frying|greasing|brushing|drizzle|splash|dash\b", raw) \
            and not re.search(r"\d", raw):
        # Oil to fry or grease with: count one tablespoon taken up.
        return 13.6, "oil for cooking (1 tbsp estimate)"
    if not raw or ZERO.match(raw) or re.search(r"\bto taste\b|\bgarnish|\bto serve\b|\bfor frying\b|\bdusting\b|\bgreasing\b|\bto season\b", raw):
        return 0.0, "seasoning"
    # "2 (460g)": the recipe gave the weight itself.
    m = re.search(r"\((\d+(?:\.\d+)?)\s*(g|kg|oz|lb)\)", raw)
    if m:
        return float(m.group(1)) * UNIT_G[m.group(2)], m.group(2) + " (given)"
    count, rest = parse_measure(meas)
    if count is not None and not [w for w in rest if w not in PREP or w in SIZES]:
        nm = ing_name.lower()
        if "zest" in nm:
            return count * 2.0, "zest"
        if "juice" in nm and food["desc"].lower().find("juice") >= 0:
            fruit_g = {"lemon": 58, "lime": 67, "orange": 131}
            k = next((k for k in fruit_g if k in nm), None)
            if k:
                return count * fruit_g[k] * 0.45, "juice of fruit (USDA fruit weight)"
    keep = SIZES | set(COUNT_G) | {"pinch", "handful", "bunch", "leaves", "pieces", "few", "dash"}
    rest = [w for w in rest if w not in PREP or w in keep]
    if count is None:
        if not rest:
            return None, "no amount"
        if rest[0] in ("pinch", "dash", "sprinkle", "sprinkling", "splash", "drizzle", "handful",
                       "handfull", "bunch", "knob", "sprig", "few"):
            count = 1
        else:
            return None, "no amount ('" + meas + "')"
    unit = rest[0].rstrip(".") if rest else ""
    unit = {"handfull": "handful", "tblspn": "tbsp", "tbsps": "tbsp", "tsps": "tsp"}.get(unit, unit)
    if unit in ("fl", "fluid") and len(rest) > 1:
        unit = "fl"
    if unit in UNIT_G:
        return count * UNIT_G[unit], unit
    if unit in UNIT_ML:
        ml = count * UNIT_ML[unit]
        # Density from USDA's own cup/tbsp/tsp weights for this food.
        hint = set(words(meas))
        for key, vol in (("cup", 236.6), ("tbsp", 14.8), ("tsp", 4.93), ("fl", 29.6)):
            g = portion_grams(food, key, hint=hint)
            if g:
                return ml * g / vol, unit + " (USDA density)"
        return ml, unit + " (water density)"
    if unit in ("cm", "inch", "inches", "in"):
        return count * (5 if unit == "cm" else 12), "cm piece"
    if unit == "juice":
        # "Juice of 1" lemon/lime/orange: about 45% of the fruit's weight.
        e, _ = each_grams(food, ing_name)
        return count * (e or 60) * 0.45, "juice of fruit"
    if unit == "zest":
        return count * 2.0, "zest"
    if unit in COUNT_G and COUNT_G[unit] is not None:
        g, how = COUNT_G[unit], unit
        key = unit.rstrip("s") if unit not in ("leaves",) else "leaf"
        if key in ("slice", "clove", "stalk", "leaf", "sprig"):
            pg = portion_grams(food, key, key + "s", "leaves" if key == "leaf" else key)
            if pg:
                g, how = pg, unit + " (USDA)"
            elif key in ("clove", "leaf", "sprig") and food["group"] == "Spices and Herbs":
                g, how = 0.3, unit + " (whole spice)"
        return count * g, how
    if unit in ("stick", "sticks"):
        g = portion_grams(food, "stick")
        if g:
            return count * g, "stick (USDA)"
        if "butter" in food["desc"].lower():
            return count * 113, "stick of butter"
        if "celery" in food["desc"].lower():
            return count * 40, "stick (USDA stalk)"
        e, how = each_grams(food, ing_name)
        return (count * e, how) if e else (None, "unknown stick")
    if unit in ("small", "large", "big", "extra"):
        sz = "large" if unit in ("big", "extra") else unit
        g = portion_grams(food, sz)
        if g:
            return count * g, sz + " (USDA)"
        e, how = each_grams(food, ing_name)
        if e:
            return count * e * (0.7 if sz == "small" else 1.3), sz + " (from medium)"
        return None, "no item weight"
    if unit in ("pod", "pods", "floret", "florets", "bulb", "bulbs", "head", "heads") or unit == "" or unit in (
            "medium", "whole", "fillet", "fillets", "piece", "pieces", "sheet", "sheets",
            "ball", "balls", "breast", "breasts", "thigh", "thighs", "leg", "legs", "chop", "chops",
            "egg", "eggs") or all(w in SIZES for w in rest):
        e, how = each_grams(food, unit + " " + ing_name)
        if e:
            return count * e, how
        return None, how
    return None, "unknown unit '" + unit + "'"


# ---------------------------------------------------------------- build

def build(meals, foods, report=False):
    m = Matcher(foods)
    out, dropped, unmatched = [], defaultdict(int), defaultdict(int)
    lines = []
    for meal in meals:
        tot = {"kcal": 0.0, "p": 0.0, "c": 0.0, "f": 0.0}
        approx_kcal = 0.0
        items, problems = [], []
        for i in range(1, 21):
            name = (meal.get(f"strIngredient{i}") or "").strip()
            meas = (meal.get(f"strMeasure{i}") or "").strip()
            if not name:
                continue
            look = name
            if re.match(r"(?i)(the )?juice of", meas) and "juice" not in name.lower():
                look = name + " juice"
            food = m.match(look)
            minor = bool(MINOR.search(name.lower())) and small_amount(meas)
            if not food:
                unmatched[name.lower()] += 1
                if not minor:
                    problems.append(f"{name}: no USDA match")
                items.append({"n": name, "m": meas})
                continue
            # Beans named without "dried" come from a can in home recipes;
            # a can/tin measure always means the canned food.
            canned_hint = re.search(r"\b(can|cans|tin|tins|tinned|canned)\b", (meas + " " + name).lower())
            dry_hint = re.search(r"\b(dried|dry|soaked)\b", (meas + " " + name).lower())
            if not dry_hint and (canned_hint or (food["group"] == "Legumes and Legume Products"
                                                 and "mature seeds" in food["desc"] and "raw" in food["desc"])):
                alt = m.match("canned " + look)
                if alt and "canned" in alt["desc"].lower():
                    food = alt
            g, how = to_grams(meas, food, name)
            if g is None:
                if not minor:
                    problems.append(f"{name} '{meas}': {how}")
                items.append({"n": name, "m": meas, "u": food["desc"]})
                continue
            if g > 3000:
                problems.append(f"{name} '{meas}': {g:.0f} g looks wrong")
                continue
            if food["group"] == "Fats and Oils" and g > 250:
                # A litre of oil is for deep frying; how much is soaked
                # up is unknown, so the recipe cannot be estimated.
                problems.append(f"{name} '{meas}': frying oil")
                continue
            if food["group"] == "Spices and Herbs" and food["kcal"] > 150 and g > 40:
                # 40 g+ of a dried spice: the line names something else
                # ("roasted pepper" is a vegetable, not black pepper).
                problems.append(f"{name} '{meas}': {g:.0f} g of a dried spice")
                continue
            kcal = food["kcal"] * g / 100
            for k in tot:
                tot[k] += food[k] * g / 100
            guess = food["_score"] >= 16 or food.get("_formmiss") or how in GUESS_HOWS or (
                "USDA" not in how and how.split(" (")[0] in GUESS_HOWS)
            if guess:
                approx_kcal += kcal
            it = {"n": name, "m": meas, "g": round(g, 1), "u": food["desc"], "k": round(kcal),
                  "h": how, "fdc": food.get("fdc"),
                  "per": [round(food[k], 1) for k in ("kcal", "p", "c", "f")]}
            if guess:
                it["a"] = 1
            items.append(it)
            if report:
                lines.append(f"{meal['strMeal'][:28]:28} | {name[:22]:22} | {meas[:16]:16} | {g:7.0f} g | {kcal:5.0f} kcal | {how[:24]:24} | {food['_score']:4} | {food['desc'][:60]}")
        if problems:
            for p in problems:
                dropped[p.split(":")[0].split("'")[0].strip().lower()] += 1
            continue
        if tot["kcal"] < 150:
            dropped["(under 150 kcal)"] += 1
            continue
        if approx_kcal > 0.4 * tot["kcal"]:
            dropped["(mostly guessed amounts)"] += 1
            continue
        tags = [t.strip() for t in (meal.get("strTags") or "").split(",") if t.strip()]
        out.append({
            "id": meal["idMeal"], "name": meal["strMeal"].strip(),
            "cat": meal.get("strCategory") or "", "area": meal.get("strArea") or meal.get("strCountry") or "",
            "img": meal.get("strMealThumb") or "", "tags": tags,
            "kcal": round(tot["kcal"]), "p": round(tot["p"], 1), "c": round(tot["c"], 1), "f": round(tot["f"], 1),
            "approx": round(approx_kcal / tot["kcal"], 2),
            "ing": items,
        })
    return out, dropped, unmatched, lines


def main():
    meals = json.load(open(sys.argv[1]))
    foods = load_sr(sys.argv[2])
    outdir = sys.argv[3]
    report = "--report" in sys.argv
    out, dropped, unmatched, lines = build(meals, foods, report)
    print(f"{len(out)} of {len(meals)} recipes kept")
    print("top reasons dropped:", sorted(dropped.items(), key=lambda x: -x[1])[:40])
    print("unmatched:", sorted(unmatched.items(), key=lambda x: -x[1])[:40])
    import os
    os.makedirs(outdir, exist_ok=True)
    # mtime=0: the same recipes give the same file, so monthly runs only commit real changes
    with open(os.path.join(outdir, "meals.json.gz"), "wb") as raw, \
            gzip.GzipFile(fileobj=raw, mode="wb", mtime=0, filename="") as gz:
        gz.write(json.dumps(out, ensure_ascii=False, separators=(",", ":")).encode("utf-8"))
    if report:
        open(os.path.join(outdir, "report.txt"), "w").write("\n".join(lines))


if __name__ == "__main__":
    main()
