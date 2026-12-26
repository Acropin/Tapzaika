package com.acropin.owner.data.importer
import com.acropin.owner.data.model.dishImage

import com.acropin.owner.data.model.MenuItem
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class MenuJsonPayload(val items: List<MenuJsonDish> = emptyList())

@JsonClass(generateAdapter = true)
data class MenuJsonDish(
    val name: String? = null,
    val description: String? = null,
    val price: Any? = null,
    val category: String? = null,
    val isVeg: Boolean? = null,
    val imageUrl: String? = null,
    val prepTimeMinutes: Int? = null
)

object MenuJsonImporter {
    const val MAX_JSON_CHARS = 1_000_000
    const val MAX_DISHES = 100

    private val adapter = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
        .adapter(MenuJsonPayload::class.java)

    fun parse(source: String): List<MenuItem> {
        require(source.length <= MAX_JSON_CHARS) { "JSON file is too large. Choose a file under 1 MB." }
        val json = stripMarkdownFence(source)
        val payload = try {
            adapter.fromJson(json)
        } catch (error: Exception) {
            throw IllegalArgumentException("This JSON could not be read. Check the items array and try again.", error)
        } ?: throw IllegalArgumentException("The JSON file is empty.")

        require(payload.items.isNotEmpty()) { "No dishes were found. Add dishes inside the items array." }
        require(payload.items.size <= MAX_DISHES) { "Import up to $MAX_DISHES dishes at a time." }

        return payload.items.mapIndexed { index, dish ->
            val displayIndex = index + 1
            val name = dish.name?.trim().orEmpty()
            require(name.isNotEmpty()) { "Dish $displayIndex needs a name." }
            val price = parsePrice(dish.price)
            require(price != null && price.isFinite() && price > 0.0) {
                "Dish $displayIndex needs its exact price. Correct it in the JSON; prices are never guessed."
            }
            val imageUrl = dish.imageUrl.orEmpty().dishImage().takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()

            MenuItem(
                id = "",
                name = name,
                description = dish.description?.trim().orEmpty(),
                price = price,
                category = dish.category?.trim().takeUnless { it.isNullOrEmpty() } ?: "Other",
                isAvailable = true,
                imageUrl = imageUrl,
                isVeg = dish.isVeg ?: true,
                prepTimeMinutes = dish.prepTimeMinutes?.coerceIn(1, 240) ?: 15
            )
        }
    }

    private fun parsePrice(value: Any?): Double? = when (value) {
        is Number -> value.toDouble()
        is String -> value
            .replace(",", "")
            .replace(Regex("[^0-9.]"), "")
            .toDoubleOrNull()
        else -> null
    }

    private fun stripMarkdownFence(source: String): String {
        val trimmed = source.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
