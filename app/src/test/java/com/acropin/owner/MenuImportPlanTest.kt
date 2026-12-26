package com.acropin.owner

import com.acropin.owner.data.importer.StructuredMenuImporter
import com.acropin.owner.data.model.*
import com.acropin.owner.data.remote.*
import org.junit.Assert.*
import org.junit.Test

class MenuImportPlanTest {
    @Test fun uploadTwice() {
        val csv = """
            category,item_name,variant,price,dietary_type
            Lunch,Veg Sandwich,Regular,120,veg
            Snacks,Veg   Sandwich,Regular,130,veg
            Snacks,Chicken Sandwich,Regular,150,non-veg
            Drinks,Test Orchard Cooler,Regular,90,veg
        """.trimIndent()
        val old = MenuItem("old","Veg Sandwich","Keep",80.0,"All",isAvailable=false,imageUrl="/pwa-192x192.png")
        val photos = listOf(LibraryPhoto("Sandwich (Veg / Chicken)", "photo", setOf("sandwich")))
        fun upload(current: List<MenuItem>) = planImport(current,
            FoodImageLibrary.matchMenuImportRows(StructuredMenuImporter.parseTextOrJson(csv).activeRows, photos)
                .map { it.toMenuItem() })
        val saved = upload(listOf(old))
        assertEquals(3, saved.size)
        assertEquals(old.copy(imageUrl="photo"), saved.single { it.id == "old" })
        assertEquals(listOf("Test Orchard Cooler"), saved.filter { it.imageUrl.isBlank() }.map { it.name })
        assertTrue(upload(saved).isEmpty())
    }
}
