package com.acropin.owner

import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.remote.FoodImageLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodImageLibraryTest {
    @Test
    fun validatesVersionedPublicPreview() {
        val path = "/api/images/preview/ea60b8d307ccbc12a7ed/f7a69b9de5474613.webp"
        for (url in listOf(path, "https://food-img.acropin.com$path", "$path?key=1", "/../" + path.drop(1), path.replace("ea60", "x"))) {
            val photos = FoodImageLibrary.photosFromJson("""{"assets":[${asset("Chole", "chole", url)}]}""")
            assertEquals(url, url == path || url == "https://food-img.acropin.com$path", photos.isNotEmpty())
        }
    }

    @Test
    fun acceptsOnlyApprovedReusablePublicCatalogImages() {
        val photos = FoodImageLibrary.photosFromJson("""
            {"assets":[
                ${asset("Pizza", "pizza", "/api/images/food-assets/pizza/v1/480.webp")},
                ${asset("Pasta", "pasta", "/api/images/food-assets/pasta/v1/480.webp", status = "pending_review")},
                ${asset("Dosa", "dosa", "/api/images/food-assets/dosa/v1/480.webp", visibility = "private")},
                ${asset("Burger", "burger", "/api/images/food-assets/burger/v1/480.webp", license = "CC-BY-4.0")},
                ${asset("Biryani", "biryani", "https://other.example/api/images/food-assets/test.webp")},
                ${asset("Noodles", "noodles", "/api/images/food-assets/noodles.webp?token=test")}
            ]}
        """.trimIndent())

        assertEquals(1, photos.size)
        assertEquals("https://food-img.acropin.com/api/images/food-assets/pizza/v1/480.webp", photos.single().url)
    }

    @Test
    fun matchesOnlyUnambiguousNamesForDishesWithoutPhotos() {
        val photos = FoodImageLibrary.photosFromJson("""
            {"assets":[
                ${asset("Paneer Tikka", "paneer-tikka", "/api/images/food-assets/paneer.webp")},
                ${asset("Pizza", "pizza", "/api/images/food-assets/pizza-a.webp")},
                ${asset("Pizza", "pizza", "/api/images/food-assets/pizza-b.webp")}
            ]}
        """.trimIndent())
        val dishes = listOf(
            dish("PANEER - TIKKA"),
            dish("Paneer Tikka", "https://restaurant.example/own.webp"),
            dish("Pizza"),
            dish("Chicken Tikka"),
            dish("Paneer Tikka Wrap")
        )

        val suggestions = FoodImageLibrary.suggestPhotos(dishes, photos)
        assertEquals(setOf(0), suggestions.keys)
        assertEquals("Paneer Tikka", suggestions.getValue(0).name)
    }

    @Test
    fun emptyPublicCatalogAllowsImportWithoutSuggestions() {
        val photos = FoodImageLibrary.photosFromJson("""{"assets":[],"count":0}""")
        assertTrue(FoodImageLibrary.suggestPhotos(listOf(dish("Pizza")), photos).isEmpty())
    }

    private fun dish(name: String, image: String = "") =
        MenuItem(id = "", name = name, description = "", price = 100.0, category = "Mains", imageUrl = image)

    private fun asset(
        name: String,
        universalName: String,
        url: String,
        status: String = "approved",
        visibility: String = "public",
        license: String = "CC0-1.0"
    ) = """
        {"dishName":"$name","universalName":"$universalName","publicUrl":"$url",
        "approvalStatus":"$status","visibility":"$visibility","licenseType":"$license"}
    """.trimIndent()
}
