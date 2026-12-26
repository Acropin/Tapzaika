package com.acropin.owner.data.remote

import com.acropin.owner.data.model.*
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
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
    private val origin = "https://food-img.acropin.com/".toHttpUrl()
    private val assetPath = Regex("/api/images/food-assets/[A-Za-z0-9_/-]+\\.(webp|png|jpe?g|avif)")
    private val previewPath = Regex("/api/images/preview/[a-f0-9]{20}/[A-Za-z0-9_-]+[.]webp")
    private val nameSeparator = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val adapter = Moshi.Builder().build().adapter(FoodImageCatalog::class.java)

    // This is a public approved catalogue client. Never attach Restro, owner or subscription credentials.
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(8, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private const val TTL = 6 * 60 * 60 * 1000L
    private val lock = Mutex()
    private var loadedAt = 0L
    private var cached = emptyList<LibraryPhoto>()

    suspend fun findPhotos(dir: File, dishName: String = "", refresh: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            val now = System.currentTimeMillis()
            val file = File(dir, "approved-food-v1.json")
            if (refresh || now - loadedAt !in 0 until TTL) {
                val disk = if (!refresh && now - file.lastModified() in 0 until TTL)
                    runCatching { photosFromJson(file.readText()) }.getOrNull() else null
                if (disk != null) {
                    cached = disk
                    loadedAt = file.lastModified()
                } else {
                    val request = Request.Builder().url(origin.toString() +
                        "api/images/catalog?status=approved&view=menu&limit=10000").build()
                    val json = executeJson(request)
                    cached = photosFromJson(json)
                    loadedAt = now
                    runCatching { file.writeText(json) }
                }
            }
            val key = normalizeName(dishName)
            if (key.isEmpty()) cached else cached.filter { photo -> photo.dishNames.any { key in it } }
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
        if (catalog.nextOffset != null || (catalog.count ?: 0) > catalog.assets.size) {
            throw IOException("The image service returned a partial catalog.")
        }
        return catalog.assets.mapNotNull(::reusablePhoto).distinctBy(LibraryPhoto::url)
    }

    private var indexed: List<LibraryPhoto>? = null
    private var matcher = DishPhotoMatcher(emptyList())

    @Synchronized
    private fun matcherFor(photos: List<LibraryPhoto>): DishPhotoMatcher {
        if (indexed !== photos) {
            indexed = photos
            matcher = DishPhotoMatcher(photos)
        }
        return matcher
    }

    fun matchMenuImportRows(rows: List<ImportedMenuRow>, photos: List<LibraryPhoto>) =
        rows.map(matcherFor(photos)::match)

    fun suggestPhotos(items: List<MenuItem>, photos: List<LibraryPhoto>): Map<Int, LibraryPhoto> {
        val byName = photos.flatMap { p -> p.dishNames.map { it to p } }.groupBy({ it.first }, { it.second })
        val matcher = matcherFor(photos)
        return items.mapIndexedNotNull { index, item ->
            if (item.imageUrl.dishImage().isNotEmpty()) return@mapIndexedNotNull null
            val diet = if (item.isVeg) MenuDietaryType.VEG else MenuDietaryType.NON_VEG
            val row = ImportedMenuRow("", item.category, item.name, "", item.price, diet)
            val photo = byName[normalizeName(item.name)]?.singleOrNull() ?: return@mapIndexedNotNull null
            if (matcher.match(row).imageUrl == photo.url) index to photo else null
        }.toMap()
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
        val dietary = MenuDietaryType.fromRaw(asset.dietaryType)
        return LibraryPhoto(displayName, url.toString(), names, "CC0", universal, dietary)
    }

    private fun normalizeName(value: String): String =
        value.lowercase(Locale.ROOT).replace(nameSeparator, " ").trim()
}
