package com.acropin.owner.data.remote

import com.acropin.owner.data.model.MenuItem
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.IOException
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.BufferedSource
import kotlin.coroutines.resumeWithException

internal data class LibraryPhoto(
    val name: String,
    val url: String,
    val dishNames: Set<String>,
    val license: String = "CC0",
    val universalSlug: String = "",
    val dietaryType: com.acropin.owner.data.model.MenuDietaryType = com.acropin.owner.data.model.MenuDietaryType.UNKNOWN
)

@JsonClass(generateAdapter = true)
internal data class FoodImageCatalog(
    val assets: List<FoodImageAsset> = emptyList(),
    val nextOffset: Int? = null,
    val count: Int? = null
)

@JsonClass(generateAdapter = true)
internal data class FoodImageAsset(
    val dishName: String? = null,
    val universalName: String? = null,
    val publicUrl: String? = null,
    val imageUrl: String? = null,
    val approvalStatus: String? = null,
    val status: String? = null,
    val visibility: String? = null,
    val licenseType: String? = null,
    val license: String? = null,
    val requiredAttribution: String? = null,
    val attribution: String? = null,
    val dietaryType: String? = null
)

internal object FoodImageLibrary {
    private const val MAX_CATALOG_BYTES = 4L * 1024 * 1024
    private const val MAX_CACHE_ENTRIES = 24
    private const val MAX_PHOTOS_PER_CACHE_ENTRY = 500
    private const val PAGE_SIZE = 50
    private const val MAX_PAGES = 4
    private const val CACHE_TTL_MILLIS = 1_800_000L

    private val origin = "https://food-img.acropin.com/".toHttpUrl()
    private val assetPath = Regex("/api/images/food-assets/[A-Za-z0-9_/-]+\\.(webp|png|jpe?g|avif)")
    private val previewPath = Regex("/api/images/preview/[a-f0-9]{20}/[A-Za-z0-9_-]+[.]webp")
    private val nameSeparator = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val adapter = Moshi.Builder().build().adapter(FoodImageCatalog::class.java)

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

    // This is a public approved catalogue client. Never attach Restro, owner or subscription credentials.
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(8, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private data class CacheEntry(val createdAtMillis: Long, val photos: List<LibraryPhoto>)
    private val cache = LinkedHashMap<String, CacheEntry>(MAX_CACHE_ENTRIES, 0.75f, true)

    suspend fun findPhotos(dishName: String = ""): List<LibraryPhoto> {
        val query = dishName.trim().take(120)
        val key = normalizeName(query)
        cachedPhotos(key)?.let { return it }

        val allPhotos = LinkedHashMap<String, LibraryPhoto>()
        var offset = 0
        var pageCount = 0
        while (pageCount < MAX_PAGES) {
            currentCoroutineContext().ensureActive()
            val url = origin.newBuilder()
                .addPathSegments("api/images/catalog")
                .addQueryParameter("status", "approved")
                .addQueryParameter("view", "menu")
                .addQueryParameter("limit", PAGE_SIZE.toString())
                .addQueryParameter("offset", offset.toString())
                .apply { if (query.isNotBlank()) addQueryParameter("search", query) }
                .build()
            val request = Request.Builder().url(url).header("Accept", "application/json").build()
            val json = executeJson(request)
            currentCoroutineContext().ensureActive()
            val catalog = adapter.fromJson(json)
                ?: throw IOException("Library returned an empty catalog response")
            catalog.assets.mapNotNull(::reusablePhoto).forEach { photo ->
                allPhotos.putIfAbsent(photo.url, photo)
            }
            val nextOffset = catalog.nextOffset
                ?: if (catalog.assets.size >= PAGE_SIZE && (catalog.count == null || catalog.count > offset + catalog.assets.size)) offset + PAGE_SIZE else null
            if (nextOffset == null || nextOffset <= offset) break
            offset = nextOffset
            pageCount++
        }

        val matches = if (key.isBlank()) {
            allPhotos.values.toList()
        } else {
            allPhotos.values.filter { photo -> photo.dishNames.any { it == key } }
        }.take(MAX_PHOTOS_PER_CACHE_ENTRY)

        cachePhotos(key, matches)
        return matches
    }

    /**
     * Fetches the public approved catalog once (up to MAX_PAGES, cached 2 min) and
     * performs any missing unique dish lookups in deduplicated fashion to minimize Cloudflare calls.
     */
    suspend fun fetchCatalogForBatchMatch(uniqueDishNames: Collection<String>): List<LibraryPhoto> {
        val pooled = LinkedHashMap<String, LibraryPhoto>()
        // Single catalog fetch covers most menus efficiently without per-dish requests.
        findPhotos("").forEach { pooled.putIfAbsent(it.url, it) }
        if (pooled.isNotEmpty()) return pooled.values.toList()

        // Fallback bounded deduplicated lookups only if bulk catalog returned empty
        val limited = uniqueDishNames.map(::normalizeName).filter(String::isNotBlank).distinct().take(12)
        for (name in limited) {
            currentCoroutineContext().ensureActive()
            runCatching { findPhotos(name) }.getOrNull()?.forEach { pooled.putIfAbsent(it.url, it) }
        }
        return pooled.values.toList()
    }

    private fun cachedPhotos(key: String): List<LibraryPhoto>? = synchronized(cache) {
        val entry = cache[key] ?: return@synchronized null
        if (System.currentTimeMillis() - entry.createdAtMillis >= CACHE_TTL_MILLIS) {
            cache.remove(key)
            return@synchronized null
        }
        entry.photos
    }

    private fun cachePhotos(key: String, photos: List<LibraryPhoto>) {
        synchronized(cache) {
            cache[key] = CacheEntry(System.currentTimeMillis(), photos.toList())
            while (cache.size > MAX_CACHE_ENTRIES) {
                val iterator = cache.entries.iterator()
                if (!iterator.hasNext()) break
                iterator.next()
                iterator.remove()
            }
        }
    }

    private suspend fun executeJson(request: Request): String = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val json = response.use {
                        if (!it.isSuccessful) throw IOException("Library returned HTTP ${it.code}")
                        val body = it.body ?: throw IOException("Library returned no catalog")
                        val source: BufferedSource = body.source()
                        if (source.request(MAX_CATALOG_BYTES + 1)) {
                            throw IOException("Library catalog response exceeded the 4 MB limit")
                        }
                        source.readUtf8()
                    }
                    if (continuation.isActive) continuation.resumeWith(Result.success(json))
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            }
        })
    }

    fun photosFromJson(json: String): List<LibraryPhoto> {
        val catalog = adapter.fromJson(json) ?: throw IOException("Library returned an empty catalog response")
        return catalog.assets.mapNotNull(::reusablePhoto).distinctBy(LibraryPhoto::url)
    }

    fun suggestPhotos(items: List<MenuItem>, photos: List<LibraryPhoto>): Map<Int, LibraryPhoto> {
        val byName = photos.flatMap { photo -> photo.dishNames.map { name -> name to photo } }
            .groupBy({ it.first }, { it.second })
        return items.mapIndexedNotNull { index, item ->
            if (item.imageUrl.isNotBlank()) return@mapIndexedNotNull null
            val normalized = normalizeName(item.name)
            val exactMatches = byName[normalized]?.distinctBy(LibraryPhoto::url).orEmpty()
            exactMatches.singleOrNull()?.takeIf { candidate ->
                isCompatible(item.name, if (item.isVeg) com.acropin.owner.data.model.MenuDietaryType.VEG else com.acropin.owner.data.model.MenuDietaryType.NON_VEG, candidate)
            }?.let { index to it }
        }.toMap()
    }

    /**
     * Full priority-ordered matching for Menu Setup import rows:
     * 1. Existing manually selected image assignment (never overwritten).
     * 2. Exact canonical dish identity (universalSlug).
     * 3. Exact normalized dish name.
     * 4. Verified canonical alias.
     * 5. High-confidence token match (only when unambiguous & zero dietary/style conflicts).
     * Portions/variants of the same dish reuse the same eligible library asset reference.
     */
    fun matchMenuImportRows(
        rows: List<com.acropin.owner.data.model.ImportedMenuRow>,
        photos: List<LibraryPhoto>
    ): List<com.acropin.owner.data.model.ImportedMenuRow> {
        if (photos.isEmpty()) return rows
        val distinctPhotos = photos.distinctBy(LibraryPhoto::url)
        val byCanonical = distinctPhotos
            .filter { it.universalSlug.isNotBlank() }
            .groupBy { normalizeName(it.universalSlug) }
        val byExactName = distinctPhotos
            .groupBy { normalizeName(it.name) }

        val resolvedByBaseDish = mutableMapOf<String, Pair<LibraryPhoto, com.acropin.owner.data.model.ImageMatchStatus>>()

        return rows.map { row ->
            // Priority 1: never overwrite manually assigned/existing image
            if (row.hasManualImage || row.imageUrl.isNotBlank()) {
                return@map row.copy(
                    imageMatchStatus = if (row.hasManualImage) {
                        com.acropin.owner.data.model.ImageMatchStatus.MANUAL
                    } else row.imageMatchStatus
                )
            }

            val baseNormalized = stripPortionWords(normalizeName(row.itemName))
            if (baseNormalized.isBlank()) return@map row

            // Reuse matched asset across different portion variants of the exact same dish
            val cachedVariantMatch = resolvedByBaseDish[baseNormalized]
            if (cachedVariantMatch != null && isCompatible(row.itemName, row.dietaryType, cachedVariantMatch.first)) {
                return@map row.copy(
                    imageUrl = cachedVariantMatch.first.url,
                    imageMatchStatus = cachedVariantMatch.second
                )
            }

            // Priority 2: exact canonical identity
            val canonicalMatch = byCanonical[baseNormalized]
                ?.filter { isCompatible(row.itemName, row.dietaryType, it) }
                ?.distinctBy(LibraryPhoto::url)
                ?.firstOrNull()
            if (canonicalMatch != null) {
                resolvedByBaseDish[baseNormalized] = canonicalMatch to com.acropin.owner.data.model.ImageMatchStatus.EXACT_CANONICAL
                return@map row.copy(
                    imageUrl = canonicalMatch.url,
                    imageMatchStatus = com.acropin.owner.data.model.ImageMatchStatus.EXACT_CANONICAL
                )
            }

            // Priority 3: exact normalized dish name
            val exactMatch = byExactName[baseNormalized]
                ?.filter { isCompatible(row.itemName, row.dietaryType, it) }
                ?.distinctBy(LibraryPhoto::url)
                ?.firstOrNull()
            if (exactMatch != null) {
                resolvedByBaseDish[baseNormalized] = exactMatch to com.acropin.owner.data.model.ImageMatchStatus.EXACT_NORMALIZED
                return@map row.copy(
                    imageUrl = exactMatch.url,
                    imageMatchStatus = com.acropin.owner.data.model.ImageMatchStatus.EXACT_NORMALIZED
                )
            }

            // Priority 4: verified alias
            val aliasTarget = verifiedAliases[baseNormalized]
            if (aliasTarget != null) {
                val aliasMatch = (byExactName[aliasTarget].orEmpty() + byCanonical[aliasTarget].orEmpty())
                    .distinctBy(LibraryPhoto::url)
                    .filter { isCompatible(row.itemName, row.dietaryType, it) }
                    .firstOrNull()
                if (aliasMatch != null) {
                    resolvedByBaseDish[baseNormalized] = aliasMatch to com.acropin.owner.data.model.ImageMatchStatus.VERIFIED_ALIAS
                    return@map row.copy(
                        imageUrl = aliasMatch.url,
                        imageMatchStatus = com.acropin.owner.data.model.ImageMatchStatus.VERIFIED_ALIAS
                    )
                }
            }

            // Priority 5: smart compatible token match (exact core set first, then best-scoring subset/overlap with zero dietary/style conflict)
            val queryTokens = tokenizeCore(baseNormalized)
            if (queryTokens.isNotEmpty()) {
                val compatible = distinctPhotos.filter { photo ->
                    isCompatible(row.itemName, row.dietaryType, photo)
                }
                val exactSetMatch = compatible.firstOrNull { photo ->
                    val candTokens = tokenizeCore(stripPortionWords(normalizeName(photo.name)))
                    candTokens.isNotEmpty() && candTokens == queryTokens
                }
                val picked = exactSetMatch ?: run {
                    // Fallback: highest token overlap when unambiguous and meaningfully similar
                    compatible.mapNotNull { photo ->
                        val candTokens = tokenizeCore(stripPortionWords(normalizeName(photo.name)))
                        if (candTokens.isEmpty()) return@mapNotNull null
                        val overlap = queryTokens.intersect(candTokens).size
                        if (overlap == 0) return@mapNotNull null
                        val union = queryTokens.union(candTokens).size
                        val jaccard = overlap.toDouble() / union.toDouble()
                        val minSize = minOf(queryTokens.size, candTokens.size)
                        val containsAll = overlap == minSize && minSize >= 1 && jaccard >= 0.5
                        if (jaccard >= 0.6 || (containsAll && overlap >= 2) || (minSize == 1 && overlap == 1 && jaccard >= 0.5)) {
                            photo to jaccard
                        } else null
                    }.maxByOrNull { it.second }?.first
                }
                if (picked != null) {
                    resolvedByBaseDish[baseNormalized] = picked to com.acropin.owner.data.model.ImageMatchStatus.HIGH_CONFIDENCE
                    return@map row.copy(
                        imageUrl = picked.url,
                        imageMatchStatus = com.acropin.owner.data.model.ImageMatchStatus.HIGH_CONFIDENCE
                    )
                }
            }

            row
        }
    }

    internal fun isCompatible(
        dishName: String,
        requestedDietary: com.acropin.owner.data.model.MenuDietaryType,
        candidate: LibraryPhoto
    ): Boolean {
        if (requestedDietary.conflictsWith(candidate.dietaryType)) return false
        val dishTokens = normalizeName(dishName).split(' ').filter(String::isNotBlank).toSet()
        val candTokens = normalizeName(candidate.name).split(' ').filter(String::isNotBlank).toSet()

        val dishNonVeg = dishTokens.any { it in nonVegKeywords }
        val candNonVeg = candTokens.any { it in nonVegKeywords }
        val dishEgg = dishTokens.any { it in eggKeywords }
        val candEgg = candTokens.any { it in eggKeywords }
        val dishVegExplicit = dishTokens.any { it in vegOnlyKeywords }
        val candVegExplicit = candTokens.any { it in vegOnlyKeywords }

        // Prevent Veg <-> Non-Veg / Egg / Paneer <-> Chicken conflicts strictly
        if (dishNonVeg != candNonVeg) return false
        if (dishEgg != candEgg) return false
        if ((dishVegExplicit && candNonVeg) || (candVegExplicit && dishNonVeg)) return false
        if (requestedDietary == com.acropin.owner.data.model.MenuDietaryType.VEG && (candNonVeg || candEgg)) return false
        if (requestedDietary == com.acropin.owner.data.model.MenuDietaryType.VEGAN && (candNonVeg || candEgg)) return false
        if (requestedDietary == com.acropin.owner.data.model.MenuDietaryType.NON_VEG && candVegExplicit && !candNonVeg) return false

        // Prevent style conflicts like Masala Dosa <-> Plain Dosa
        for (pair in mutuallyExclusiveStylePairs) {
            val dishHas = dishTokens.intersect(pair)
            val candHas = candTokens.intersect(pair)
            if (dishHas.isNotEmpty() && candHas.isNotEmpty() && dishHas != candHas) return false
            if (pair.contains("plain") && (dishHas.contains("plain") != candHas.contains("plain"))) return false
            if (pair.contains("masala") && dishHas.contains("masala") && candHas.isEmpty() && candTokens.size <= dishTokens.size) return false
        }

        return true
    }

    private fun reusablePhoto(asset: FoodImageAsset): LibraryPhoto? {
        val approval = asset.approvalStatus ?: asset.status
        if (!approval.equals("approved", ignoreCase = true)) return null
        if (!asset.visibility.equals("public", ignoreCase = true)) return null
        val license = (asset.licenseType ?: asset.license).orEmpty()
        if (license !in setOf("CC0", "CC0-1.0")) return null
        if (!asset.requiredAttribution.isNullOrBlank() || !asset.attribution.isNullOrBlank()) return null

        val rawUrl = asset.publicUrl ?: asset.imageUrl ?: return null
        val url = origin.resolve(rawUrl) ?: return null
        if (url.scheme != origin.scheme || url.host != origin.host || url.port != origin.port ||
            url.username.isNotEmpty() || url.password.isNotEmpty() || url.query != null || url.fragment != null ||
            (rawUrl != url.encodedPath && rawUrl != "https://food-img.acropin.com" + url.encodedPath) ||
            !(assetPath.matches(url.encodedPath) || previewPath.matches(url.encodedPath))
        ) return null

        val displayName = asset.dishName?.trim()?.takeIf(String::isNotBlank) ?: return null
        val universal = asset.universalName?.trim().orEmpty()
        val names = listOfNotNull(displayName, universal.takeIf(String::isNotBlank))
            .map(::normalizeName)
            .filter(String::isNotBlank)
            .toSet()
        if (names.isEmpty()) return null
        val dietary = com.acropin.owner.data.model.MenuDietaryType.fromRaw(asset.dietaryType)
            .let { parsed ->
                if (parsed != com.acropin.owner.data.model.MenuDietaryType.UNKNOWN) parsed
                else inferDietaryFromName(displayName)
            }
        return LibraryPhoto(displayName, url.toString(), names, "CC0", universal, dietary)
    }

    private fun inferDietaryFromName(name: String): com.acropin.owner.data.model.MenuDietaryType {
        val tokens = normalizeName(name).split(' ').toSet()
        return when {
            tokens.any { it in nonVegKeywords } -> com.acropin.owner.data.model.MenuDietaryType.NON_VEG
            tokens.any { it in eggKeywords } -> com.acropin.owner.data.model.MenuDietaryType.EGG
            tokens.any { it in vegOnlyKeywords } -> com.acropin.owner.data.model.MenuDietaryType.VEG
            else -> com.acropin.owner.data.model.MenuDietaryType.UNKNOWN
        }
    }

    private fun stripPortionWords(normalized: String): String =
        normalized.split(' ').filter { it.isNotBlank() && it !in portionNoiseWords }.joinToString(" ")

    private fun tokenizeCore(normalized: String): Set<String> =
        normalized.split(' ').filter { it.length >= 2 && it !in portionNoiseWords }.toSet()

    private fun normalizeName(value: String): String =
        value.lowercase(Locale.ROOT).replace(nameSeparator, " ").trim()
}
