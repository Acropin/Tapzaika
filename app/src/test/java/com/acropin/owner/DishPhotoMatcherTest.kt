package com.acropin.owner

import com.acropin.owner.data.model.*
import com.acropin.owner.data.remote.*
import org.junit.Assert.*
import org.junit.Test

class DishPhotoMatcherTest {
    @Test fun variantsAndCachedBatch() {
        val names = listOf("Sandwich (Veg / Chicken)", "*Soup (Veg / Chicken)*", "Chicken Roll",
            "Masala Dosa", "Fried Momos", "Dry Chilli") + List(120) { "Dish $it" }
        val photos = names.map { LibraryPhoto(it, it, setOf(it.lowercase())) }
        fun row(name: String) = ImportedMenuRow(name, "All", name, dietaryType =
            if ("Chicken" in name) MenuDietaryType.NON_VEG else MenuDietaryType.VEG)
        val matcher = DishPhotoMatcher(photos)
        for (dish in listOf("Sandwich","Soup")) for (diet in listOf("Veg","Chicken")) {
            assertTrue(matcher.match(row("$diet $dish Half")).imageUrl.contains(dish))
        }
        for (name in listOf("Veg Roll","Plain Dosa","Steamed Momos","Gravy Chilli")) {
            assertEquals("",matcher.match(row(name)).imageUrl)
        }
        val batch = List(200) { row("Dish $it") }
        val start = System.nanoTime()
        assertEquals(120, batch.map(matcher::match).count { it.imageUrl.isNotBlank() })
        val elapsed = (System.nanoTime() - start) / 1_000_000
        println("200 dishes in $elapsed ms")
        assertTrue(elapsed < 5000)
    }
}
