package com.acropin.owner.data.remote

import com.acropin.owner.data.model.*

internal class DishPhotoMatcher(photos: List<LibraryPhoto>) {
    // Verified canonical aliases only (bidirectional lookup normalized without punctuation).
    private val verifiedAliases: Map<String, String> = mapOf(
        "paneer makhani" to "paneer butter masala",
        "murgh makhani" to "butter chicken",
        "chole" to "chana masala",
        "chholay" to "chana masala",
        "dal tadka" to "dal fry",
        "aloo gobi masala" to "aloo gobi",
        "pav bhajee" to "pav bhaji",
        "chaat papdi" to "papdi chaat",
        "gulab jamoon" to "gulab jamun",
        "chai" to "masala chai",
        "indian masala tea" to "masala chai",
        "dal makhni" to "dal makhani",
        "kadhai paneer" to "kadai paneer",
        "karahi paneer" to "kadai paneer",
        "chhole" to "chole masala",
        "chhole masala" to "chole masala",
        "manchow soup" to "manchow",
        "veg manchow soup" to "manchow",
        "sweet corn soup" to "sweet corn",
        "veg sweet corn soup" to "sweet corn",
        "hot and sour soup" to "sour",
        "hot sour soup" to "sour",
        "lemon coriander soup" to "lemon coriander",
        "hara bhara kebab" to "harabhara kabab",
        "hara bhara kabab" to "harabhara kabab",
        "afghani chicken" to "afgani chicken",
        "afghani tangri" to "afgani tangri",
        "seekh kebab" to "seekh kabab",
        "crispy corn" to "corn"
    )

    private val nonVegKeywords = setOf(
        "chicken", "murgh", "mutton", "lamb", "beef", "pork", "fish", "prawn",
        "prawns", "shrimp", "crab", "seafood", "keema", "meat", "bacon", "ham", "tuna", "salmon"
    )
    private val eggKeywords = setOf("egg", "eggs", "omelette", "omelet", "anda", "bhurji")
    private val vegOnlyKeywords = setOf(
        "veg", "vegetable", "vegetarian", "paneer", "tofu", "soya", "soy",
        "vegan", "dal", "aloo", "gobi", "palak", "chana", "rajma", "mushroom", "bhindi"
    )
    private val mutuallyExclusiveStylePairs = listOf(
        setOf("masala", "plain"),
        setOf("fried", "steamed"),
        setOf("butter", "plain"),
        setOf("cheese", "plain"),
        setOf("tandoori", "steamed"),
        setOf("dry", "gravy"),
        setOf("sweet", "salted"),
        setOf("spicy", "plain"),
        setOf("garlic", "plain")
    )
    private val portionNoiseWords = setOf("half", "full", "regular", "small", "medium", "large", "xl", "plate", "pcs", "piece", "pieces", "bowl", "cup")


    private val separator = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val nonVeg = Regex("\\bnon[ -]?veg(?:etarian)?\\b")
    private val dual = Regex("\\b(?:veg\\s*/\\s*chicken|chicken\\s*/\\s*veg)\\b", RegexOption.IGNORE_CASE)
    private val labels = setOf("veg","vegetarian","nonveg","chicken","egg","eggs")
    private fun words(name: String) = name.lowercase().replace(nonVeg,"nonveg").split(separator)
        .filter { it.isNotEmpty() && it !in portionNoiseWords }.toSet()
    private fun key(name: String) = (words(name) - labels).joinToString(" ")
    private val aliases = verifiedAliases.entries.associate { key(it.key) to key(it.value) }
    private fun alias(name: String) = aliases[name] ?: name
    private val slug = photos.groupBy { key(it.universalSlug) }
    private val names = photos.groupBy { key(it.name) }
    private val byAlias = photos.flatMap { photo -> photo.dishNames.map { alias(key(it)) to photo } }
        .groupBy({ it.first }, { it.second })
    private val descriptions = photos.associateWith { words(it.name) }
    private val tokens = descriptions.mapValues { it.value - labels }
    private val index = photos.flatMap { p -> tokens.getValue(p).map { it to p } }.groupBy({ it.first }, { it.second })
    private val misses = mutableSetOf<Pair<String, MenuDietaryType>>()

    @Synchronized
    fun match(row: ImportedMenuRow): ImportedMenuRow {
        if (row.hasManualImage && row.imageUrl.dishImage().isNotEmpty()) return row.copy(imageMatchStatus = ImageMatchStatus.MANUAL)
        if (row.imageUrl.dishImage().isNotEmpty()) return row
        if (row.imageUrl.isNotEmpty()) return match(row.copy(imageUrl = "", hasManualImage = false))
        val query = words(row.itemName)
        val identity = query.joinToString(" ") to row.dietaryType
        val core = query - labels
        if (core.isEmpty() || identity in misses) return row
        val name = core.joinToString(" ")
        fun allowed(p: LibraryPhoto) = compatible(query, row.dietaryType, p)
        fun use(p: LibraryPhoto, status: ImageMatchStatus) = row.copy(imageUrl=p.url, imageMatchStatus=status)
        slug[name]?.firstOrNull(::allowed)?.let { return use(it, ImageMatchStatus.EXACT_CANONICAL) }
        names[name]?.firstOrNull(::allowed)?.let { return use(it, ImageMatchStatus.EXACT_NORMALIZED) }
        byAlias[alias(name)]?.firstOrNull(::allowed)?.let { return use(it, ImageMatchStatus.VERIFIED_ALIAS) }
        val scores = core.flatMap { index[it].orEmpty() }.distinct().mapNotNull { p ->
            val other = tokens.getValue(p)
            val score = core.intersect(other).size.toDouble() / core.union(other).size
            if (score >= 0.6 && allowed(p)) p to score else null
        }
        val best = scores.maxOfOrNull { it.second }
        scores.singleOrNull { it.second == best }?.let { return use(it.first, ImageMatchStatus.HIGH_CONFIDENCE) }
        misses.add(identity)
        return row
    }

    private fun compatible(q: Set<String>, diet: MenuDietaryType, photo: LibraryPhoto): Boolean {
        val p = descriptions.getValue(photo)
        for (pair in mutuallyExclusiveStylePairs) {
            val a = q.intersect(pair)
            val b = p.intersect(pair)
            if (a.isNotEmpty() && b.isNotEmpty() && a != b) return false
        }
        if (("plain" in q) != ("plain" in p)) return false
        fun meat(w: Set<String>) = w.any { it in nonVegKeywords || it == "nonveg" }
        fun egg(w: Set<String>) = w.any { it in eggKeywords }
        if (dual.containsMatchIn(photo.name)) {
            return !egg(q) && diet != MenuDietaryType.EGG && diet != MenuDietaryType.VEGAN &&
                (!meat(q) || "chicken" in q || "nonveg" in q)
        }
        if (diet.conflictsWith(photo.dietaryType)) return false
        val requestsMeat = meat(q) || diet == MenuDietaryType.NON_VEG
        val requestsEgg = egg(q) || diet == MenuDietaryType.EGG
        if (requestsEgg != (egg(p) || photo.dietaryType == MenuDietaryType.EGG)) return false
        if (!requestsEgg && requestsMeat != (meat(p) || photo.dietaryType == MenuDietaryType.NON_VEG)) return false
        if ("veg" in q && (meat(p) || egg(p))) return false
        if (diet in setOf(MenuDietaryType.VEG, MenuDietaryType.VEGAN) && (meat(p) || egg(p))) return false
        if ((meat(q) || diet == MenuDietaryType.NON_VEG) && p.any { it in vegOnlyKeywords } && !meat(p)) return false
        return true
    }
}
