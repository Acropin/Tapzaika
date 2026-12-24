package com.acropin.owner.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuJsonImporterTest {
    @Test
    fun parsesMenuItemsAndNormalizesRupeePrice() {
        val result = MenuJsonImporter.parse(
            """{"items":[{"name":"Paneer Tikka","description":"Smoky paneer","price":"₹1,240","category":"Starters","isVeg":true,"imageUrl":"https://example.com/dish.jpg","prepTimeMinutes":18}]}"""
        )
        assertEquals(1, result.size)
        assertEquals("Paneer Tikka", result.first().name)
        assertEquals(1240.0, result.first().price, 0.001)
        assertEquals("Starters", result.first().category)
        assertTrue(result.first().isVeg)
        assertEquals("https://example.com/dish.jpg", result.first().imageUrl)
    }

    @Test
    fun importsMarkdownWrappedJsonButDoesNotInventMissingPrice() {
        val result = MenuJsonImporter.parse(
            """```json
{"items":[{"name":"Naan","price":60,"category":"Breads"}]}
```"""
        )
        assertEquals("Naan", result.single().name)
        assertFalse(result.single().imageUrl.isNotBlank())
        try {
            MenuJsonImporter.parse("""{"items":[{"name":"Naan","price":null}]}""")
            throw AssertionError("Missing prices must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("exact price"))
        }
    }

    @Test
    fun rejectsInvalidJsonAndOversizedMenus() {
        try {
            MenuJsonImporter.parse("not json")
            throw AssertionError("Malformed JSON must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("could not be read"))
        }

        val tooMany = (1..101).joinToString(",") { "{\"name\":\"Dish $it\",\"price\":10}" }
        try {
            MenuJsonImporter.parse("{\"items\":[$tooMany]}")
            throw AssertionError("More than 100 dishes must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("up to 100"))
        }
    }
}
