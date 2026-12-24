package com.acropin.owner

import com.acropin.owner.data.remote.OwnerTable
import com.acropin.owner.data.repository.AcropinRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class LiveTableTest {
    private val origin = "https://tapzaikamenu.acropin.com"
    private val table = OwnerTable("tbl_a", "A", "abc123", "/browse/venue#t=abc123")

    @Test fun tableMustMatchRestaurantAndToken() {
        assertEquals("$origin/browse/venue#t=abc123", table.toTable(origin, "venue").qrPayload)
        listOf("/browse/other#t=abc123", "/browse/venue#t=wrong", "https://elsewhere.test/").forEach { path ->
            assertThrows(IOException::class.java) { table.copy(qrPath = path).toTable(origin, "venue") }
        }
    }

    @Test fun fabricatedLocalLoginCannotCreateAnOwnerAccount() = runTest {
        val repo = AcropinRepository()
        val sampleOrders = repo.orders.value
        val sampleTables = repo.tables.value

        val rejected = repo.authenticateWithGoogle(
            idToken = "a".repeat(64),
            displayName = "Owner",
            photoUrl = ""
        )
        assertTrue("An opaque local token is not a Google ID token", rejected.isFailure)
        assertFalse(repo.session.value.isLoggedIn)
        assertEquals("", repo.session.value.authToken)
        assertEquals(sampleOrders, repo.orders.value)
        assertEquals(sampleTables, repo.tables.value)

        // Explicit logout clears the local preview data without creating or switching tenants.
        repo.logout()
        assertFalse(repo.session.value.isLoggedIn)
        assertTrue(repo.orders.value.isEmpty())
        assertTrue(repo.tables.value.isEmpty())
    }
}
