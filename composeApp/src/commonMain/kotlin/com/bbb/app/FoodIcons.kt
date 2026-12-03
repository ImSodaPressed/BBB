package com.bbb.app

/**
 * Picks the pixel icon for a food when it has no photo.
 *
 * 1. Two-word names ("ice cream", "hot dog", "peanut butter").
 * 2. The word that says what the food is: the last word of the main phrase ("Chocolate Chip
 *    Cookies" → cookie), or the first part of a USDA name ("Cookies, chocolate chip").
 * 3. Any other word in the name, then broader kinds from the Open Food Facts taxonomy
 *    ("cheddar" → cheese, "rotini" → pasta).
 * 4. With no telling word (brand names like "Oreo"), the nutrition: sweet and fatty → cookie,
 *    high protein and lean → meat, very light → drink, very fatty → nuts, starchy → cereal.
 */
object FoodIcons {
    /** Set once the dictionary is loaded, for the taxonomy kinds. */
    @kotlin.concurrent.Volatile var spell: SpellFix? = null

    private val S = Sprites

    private val PHRASES: Map<String, PixelSprite> = mapOf(
        "ice cream" to S.ICE_CREAM, "frozen yogurt" to S.ICE_CREAM, "hot dog" to S.HOTDOG, "corn dog" to S.HOTDOG,
        "peanut butter" to S.PEANUT_BUTTER, "almond butter" to S.PEANUT_BUTTER, "nut butter" to S.PEANUT_BUTTER,
        "french fries" to S.FRIES, "hash browns" to S.POTATO, "sweet potato" to S.POTATO, "green beans" to S.PEAS,
        "string beans" to S.PEAS, "cream cheese" to S.CHEESE, "cottage cheese" to S.YOGURT, "sour cream" to S.YOGURT,
        "protein bar" to S.PROTEIN_BAR, "granola bar" to S.PROTEIN_BAR, "granola bars" to S.PROTEIN_BAR, "energy bar" to S.PROTEIN_BAR,
        "protein powder" to S.PROTEIN_POWDER, "whey protein" to S.PROTEIN_POWDER, "protein shake" to S.SMOOTHIE,
        "olive oil" to S.OIL, "maple syrup" to S.HONEY, "hot sauce" to S.SAUCE, "bell pepper" to S.PEPPER,
        "orange juice" to S.JUICE, "apple juice" to S.JUICE, "chicken breast" to S.DRUMSTICK, "deli meat" to S.HOTDOG,
        "kettle corn" to S.POPCORN, "english muffin" to S.BREAD, "pop tart" to S.TOAST, "rice cake" to S.CRACKERS, "mac cheese" to S.NOODLES, "cup noodles" to S.NOODLES,
    )

    private val WORDS: Map<String, PixelSprite> = buildMap {
        fun put(sprite: PixelSprite, vararg ws: String) = ws.forEach { put(it, sprite) }
        put(S.APPLE, "apple", "applesauce")
        put(S.BANANA, "banana", "plantain")
        put(S.ORANGE, "orange", "clementine", "mandarin", "tangerine", "citrus", "grapefruit")
        put(S.LEMON, "lemon", "lime")
        put(S.STRAWBERRY, "strawberry", "raspberry")
        put(S.GRAPES, "grape", "raisin", "blueberry", "blackberry", "berry", "acai")
        put(S.CHERRY, "cherry", "cranberry")
        put(S.WATERMELON, "watermelon", "melon", "cantaloupe", "honeydew")
        put(S.PEACH, "peach", "nectarine", "apricot", "plum", "pear", "mango", "papaya", "fig")
        put(S.PINEAPPLE, "pineapple", "coconut", "kiwi")
        put(S.AVOCADO, "avocado", "guacamole")
        put(S.BROCCOLI, "broccoli", "cauliflower", "vegetable", "veggie", "brussels", "asparagus", "kale", "zucchini",
            "cucumber", "celery", "cabbage", "edamame")
        put(S.CARROT, "carrot", "radish", "parsnip")
        put(S.TOMATO, "tomato", "salsa", "marinara")
        put(S.SALAD, "salad", "lettuce", "spinach", "greens", "arugula", "romaine", "coleslaw", "slaw")
        put(S.POTATO, "potato", "tater", "yam")
        put(S.FRIES, "fries", "fry")
        put(S.CORN, "corn", "maize", "cornbread")
        put(S.PEAS, "pea", "peas")
        put(S.BEANS, "bean", "lentil", "chickpea", "hummus", "legume", "pulse")
        put(S.PEPPER, "pepper", "jalapeno", "chili", "chile", "paprika", "capsicum")
        put(S.MUSHROOM, "mushroom", "portobello", "shiitake")
        put(S.BREAD, "bread", "loaf", "baguette", "brioche", "sourdough", "bun", "roll", "biscuit")
        put(S.TOAST, "toast", "toaster")
        put(S.BAGEL, "bagel", "pretzel")
        put(S.CROISSANT, "croissant", "pastry", "danish", "scone")
        put(S.PANCAKES, "pancake", "crepe", "flapjack", "hotcake")
        put(S.WAFFLE, "waffle")
        put(S.CEREAL, "cereal", "flakes", "cheerios", "granola", "muesli", "loops", "puffs", "crunch")
        put(S.RICE, "rice", "risotto", "quinoa", "couscous", "grain", "bulgur")
        put(S.NOODLES, "pasta", "noodle", "spaghetti", "macaroni", "penne", "ramen", "lasagna", "ravioli", "linguine",
            "fettuccine", "rotini", "tortellini", "udon", "lo mein", "alfredo")
        put(S.SOUP, "soup", "stew", "broth", "chowder", "bisque", "chili", "curry", "stock")
        put(S.OATMEAL, "oatmeal", "oat", "oats", "porridge", "grits")
        put(S.EGG, "egg", "omelet", "omelette", "frittata", "quiche")
        put(S.DRUMSTICK, "chicken", "turkey", "drumstick", "wing", "thigh", "poultry", "duck", "nugget", "tender")
        put(S.STEAK, "steak", "beef", "pork", "lamb", "veal", "meat", "brisket", "ribs", "rib", "roast", "chop", "venison", "jerky")
        put(S.BACON, "bacon", "pancetta", "prosciutto")
        put(S.SAUSAGE, "sausage", "chorizo", "bratwurst", "kielbasa", "pepperoni", "salami", "meatball")
        put(S.HOTDOG, "hotdog", "frank", "frankfurter", "wiener", "ham", "bologna", "lunchmeat")
        put(S.FISH, "fish", "tuna", "cod", "tilapia", "trout", "halibut", "sardine", "anchovy", "mackerel", "catfish", "seafood")
        put(S.SALMON, "salmon", "lox")
        put(S.SHRIMP, "shrimp", "prawn", "crab", "lobster", "scallop", "clam", "mussel", "calamari", "squid")
        put(S.CHEESE, "cheese", "cheddar", "mozzarella", "parmesan", "swiss", "provolone", "brie", "feta", "gouda",
            "colby", "jack", "ricotta", "queso")
        put(S.TOFU, "tofu", "tempeh", "seitan", "paneer")
        put(S.NUTS, "nut", "almond", "peanut", "cashew", "walnut", "pecan", "pistachio", "trail", "seed", "seeds")
        put(S.PEANUT_BUTTER, "nutella", "spread")
        put(S.PROTEIN_POWDER, "protein", "whey", "creatine", "supplement", "powder", "collagen")
        put(S.MILK, "milk", "almondmilk", "oatmilk", "soymilk", "creamer", "half", "kefir", "eggnog")
        put(S.YOGURT, "yogurt", "yoghurt", "skyr", "pudding", "custard", "parfait")
        put(S.ICE_CREAM, "gelato", "sorbet", "sherbet", "popsicle", "sundae", "cone")
        put(S.BUTTER, "butter", "margarine", "ghee", "lard")
        put(S.COOKIE, "cookie", "oreo", "biscotti", "shortbread", "macaron", "snickerdoodle", "wafer")
        put(S.CAKE, "cake", "cheesecake", "cupcake", "brownie", "pie", "tart", "dessert", "tiramisu")
        put(S.DONUT, "donut", "doughnut", "churro")
        put(S.MUFFIN, "muffin")
        put(S.CHOCOLATE, "chocolate", "cocoa", "fudge", "truffle", "bar")
        put(S.CANDY, "candy", "gummy", "gummies", "lollipop", "marshmallow", "caramel", "toffee", "licorice", "skittles", "sweets", "mint")
        put(S.CHIPS, "chip", "chips", "crisps", "doritos", "cheetos", "tortilla_chip", "nachos", "puff")
        put(S.CRACKERS, "cracker", "crackers", "cheez", "goldfish", "ritz", "triscuit", "crispbread")
        put(S.POPCORN, "popcorn")
        put(S.PIZZA, "pizza", "calzone", "flatbread")
        put(S.BURGER, "burger", "hamburger", "cheeseburger", "patty", "slider")
        put(S.SANDWICH, "sandwich", "sub", "hoagie", "panini", "blt", "club")
        put(S.TACO, "taco", "tostada", "enchilada", "fajita", "quesadilla")
        put(S.BURRITO, "burrito", "wrap", "tortilla", "gyro", "shawarma", "pita", "falafel")
        put(S.SUSHI, "sushi", "maki", "onigiri", "dumpling", "gyoza", "eggroll")
        put(S.COFFEE, "coffee", "espresso", "latte", "cappuccino", "mocha", "americano", "macchiato", "frappuccino", "cocoa_drink")
        put(S.JUICE, "juice", "lemonade", "nectar", "punch", "cider")
        put(S.SODA, "soda", "cola", "coke", "pepsi", "sprite", "pop", "energy", "redbull", "monster", "seltzer", "drink", "beverage")
        put(S.WATER, "water", "sparkling")
        put(S.SMOOTHIE, "smoothie", "shake", "milkshake", "frappe", "boba", "slushie")
        put(S.TEA, "tea", "matcha", "chai", "kombucha")
        put(S.WINE, "wine", "beer", "ale", "lager", "cocktail", "liquor", "vodka", "whiskey", "rum", "margarita", "champagne")
        put(S.SAUCE, "sauce", "ketchup", "mustard", "mayo", "mayonnaise", "dressing", "ranch", "bbq", "sriracha",
            "gravy", "dip", "pesto", "aioli", "condiment", "vinaigrette")
        put(S.OIL, "oil", "vinegar")
        put(S.JAM, "jam", "jelly", "preserves", "marmalade")
        put(S.HONEY, "honey", "syrup", "agave", "molasses", "sugar")
        put(S.CAN, "canned", "can")
    }

    /** Taxonomy kinds (and other general words) that tell the icon when the name doesn't. */
    private val KINDS: Map<String, PixelSprite> = mapOf(
        "biscuit" to S.COOKIE, "confectionery" to S.CANDY, "snack" to S.CHIPS, "sweet" to S.CANDY,
        "fruit" to S.APPLE, "vegetable" to S.BROCCOLI, "legume" to S.BEANS, "pulse" to S.BEANS, "dairy" to S.MILK,
        "beverage" to S.SODA, "drink" to S.SODA, "meal" to S.PLATE, "seafood" to S.SHRIMP, "poultry" to S.DRUMSTICK,
        "condiment" to S.SAUCE, "spice" to S.PEPPER, "grain" to S.RICE, "cereal" to S.CEREAL, "dessert" to S.CAKE,
    )

    private val PRODUCT_NAMES = setOf("oreo", "doritos", "cheetos", "cheerios", "cheez", "goldfish", "ritz", "triscuit",
        "nutella", "skittles", "redbull", "monster", "pepsi", "coke", "sprite", "popcorn", "pizza", "burger", "sandwich",
        "taco", "burrito", "sushi", "smoothie", "milkshake", "cereal", "soup", "salad")

    private val cacheLock = kotlinx.atomicfu.locks.SynchronizedObject()
    private val cache = LinkedHashMap<String, PixelSprite>()

    fun spriteFor(name: String, per100: Nutrients? = null): PixelSprite {
        val key = name + "|" + (per100?.let { "${it.kcal.toInt()},${it.protein.toInt()},${it.carbs.toInt()},${it.fat.toInt()}" } ?: "")
        kotlinx.atomicfu.locks.synchronized(cacheLock) { cache[key] }?.let { return it }
        val s = choose(name, per100)
        kotlinx.atomicfu.locks.synchronized(cacheLock) { if (cache.size > 400) cache.remove(cache.keys.first()); cache[key] = s }
        return s
    }

    private fun words(s: String) = s.lowercase().replace("'", "").replace("’", "")
        .split(Regex("[^a-z]+")).filter { it.length > 1 }

    private fun lookup(w: String): PixelSprite? =
        WORDS[w] ?: WORDS[SearchRank.root(w)] ?: WORDS[w.removeSuffix("s")] ?: WORDS[w.removeSuffix("es")]

    private fun choose(name: String, per100: Nutrients?): PixelSprite {
        val all = words(name)
        if (all.isEmpty()) return byNutrition(per100) ?: S.PLATE
        // the phrase that says what it is: USDA "Cookies, chocolate chip" leads with it; others end with it
        val lower = name.lowercase()
        val main = if (lower.contains(',')) words(lower.substringBefore(',')) else
            words(lower.split(Regex("\\b(?:with|and|in|on|&)\\b|[(\\-–/]")).first())
        // positions in the name, the food word first: the main phrase from its end, then the rest
        val mainAt = all.indices.filter { i -> i < main.size && all[i] == main[i] }
        val ordered = mainAt.reversed() + all.indices.filterNot { it in mainAt }.reversed()
        // names that are a product by themselves win over flavour words ("Doritos Nacho Cheese")
        for (w in all) if (w in PRODUCT_NAMES) lookup(w)?.let { return it }
        // each word, as the end of a two-word name first ("peanut butter", "ice cream"), so
        // "Peanut Butter Cookies" is a cookie and "Peanut Butter" a jar
        for (i in ordered) {
            if (i > 0) {
                PHRASES[all[i - 1] + " " + all[i]]?.let { return it }
                PHRASES[all[i - 1] + " " + SearchRank.root(all[i])]?.let { return it }
            }
            lookup(all[i])?.let { return it }
        }
        // broader kinds from the taxonomy: "brie" → cheese, "rotini" → pasta
        val sp = spell
        if (sp != null) for (w in ordered.map { all[it] }.filter { sp.isFood(it) }) {
            for (k in sp.kindsOf(w)) {
                (lookup(k) ?: KINDS[k])?.let { return it }
                for (k2 in sp.kindsOf(k)) (lookup(k2) ?: KINDS[k2])?.let { return it }
            }
        }
        return byNutrition(per100) ?: S.PLATE
    }

    /** No telling word (a brand name): guess the kind of food from its nutrition per 100 g. */
    private fun byNutrition(n: Nutrients?): PixelSprite? {
        if (n == null || n.kcal <= 0) return null
        return when {
            n.fat >= 45 -> S.NUTS
            n.protein >= 15 && n.carbs <= 8 -> S.STEAK
            n.protein >= 20 && n.carbs >= 20 -> S.PROTEIN_BAR
            n.carbs >= 45 && n.fat >= 15 -> S.COOKIE
            n.carbs >= 55 && n.fat < 10 -> S.CEREAL
            n.fat >= 20 && n.protein >= 15 -> S.CHEESE
            else -> null
        }
    }
}
