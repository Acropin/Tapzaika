package com.acropin.owner.data.remote

import com.acropin.owner.data.model.MenuItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodImageLibraryTest {
    @Test
    fun `catalog only exposes approved public reusable CC0 assets`() {
        val json = """
            {
              "assets": [
                {
                  "dishName": "Veg Momos",
                  "universalName": "Momos",
                  "publicUrl": "/api/images/food-assets/veg-momos-123.webp",
                  "approvalStatus": "approved",
                  "visibility": "public",
                  "licenseType": "CC0",
                  "requiredAttribution": null
                },
                {
                  "dishName": "Private Momos",
                  "publicUrl": "/api/images/food-assets/private-momos.webp",
                  "approvalStatus": "approved",
                  "visibility": "private",
                  "licenseType": "CC0"
                },
                {
                  "dishName": "Licensed Momos",
                  "publicUrl": "/api/images/food-assets/licensed-momos.webp",
                  "approvalStatus": "approved",
                  "visibility": "public",
                  "licenseType": "CC-BY",
                  "requiredAttribution": "Chef Studio"
                },
                {
                  "dishName": "Pending Momos",
                  "publicUrl": "/api/images/food-assets/pending-momos.webp",
                  "approvalStatus": "pending",
                  "visibility": "public",
                  "licenseType": "CC0"
                },
                {
                  "dishName": "External URL",
                  "publicUrl": "https://outside.example/photo.webp",
                  "approvalStatus": "approved",
                  "visibility": "public",
                  "licenseType": "CC0"
                }
              ]
            }
        """.trimIndent()

        val photos = FoodImageLibrary.photosFromJson(json)

        assertEquals(1, photos.size)
        assertEquals("Veg Momos", photos.single().name)
        assertTrue(photos.single().url.startsWith("https://food-img.acropin.com/api/images/food-assets/"))
    }

    @Test
    fun `ambiguous dish matches are never auto assigned`() {
        val photos = listOf(
            LibraryPhoto("Veg Momos", "https://food-img.acropin.com/api/images/food-assets/a.webp", setOf("veg momos")),
            LibraryPhoto("Veg Momos", "https://food-img.acropin.com/api/images/food-assets/b.webp", setOf("veg momos"))
        )
        val item = MenuItem(
            id = "dish-1",
            name = "Veg Momos",
            description = "",
            price = 120.0,
            category = "Starters"
        )

        assertTrue(FoodImageLibrary.suggestPhotos(listOf(item), photos).isEmpty())
    }

    @Test
    fun `existing custom image URLs are not overwritten by library suggestions`() {
        val photos = listOf(
            LibraryPhoto("Veg Momos", "https://food-img.acropin.com/api/images/food-assets/a.webp", setOf("veg momos"))
        )
        val item = MenuItem(
            id = "dish-1",
            name = "Veg Momos",
            description = "",
            price = 120.0,
            category = "Starters",
            imageUrl = "https://cdn.restaurant.example/custom-momos.webp"
        )

        assertTrue(FoodImageLibrary.suggestPhotos(listOf(item), photos).isEmpty())
    }
}
