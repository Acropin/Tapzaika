package com.acropin.owner.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.http.Body
import retrofit2.http.POST

class OwnerIdentityApiContractTest {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    @Test
    fun `only the identity service exchanges Google tokens and registers restaurants`() {
        val contracts = mapOf(
            "api/owner/session" to OwnerIdentityRequest::class.java,
            "api/owner/register" to OwnerRegistrationRequest::class.java
        )
        val identityMethods = OwnerIdentityApiService::class.java.declaredMethods
        for ((path, requestType) in contracts) {
            val method = identityMethods.single { it.getAnnotation(POST::class.java)?.value == path }
            // Suspend methods also have a continuation parameter.
            val bodyIndex = method.parameterAnnotations.indices.single { index ->
                method.parameterAnnotations[index].any { it is Body }
            }
            assertEquals(requestType, method.parameterTypes[bodyIndex])
            assertNull(AcropinApiService::class.java.declaredMethods.firstOrNull {
                it.getAnnotation(POST::class.java)?.value == path
            })
        }
    }

    @Test
    fun `identity request bodies contain only the fields accepted by the Worker`() {
        val session = moshi.adapter(OwnerIdentityRequest::class.java)
        val registration = moshi.adapter(OwnerRegistrationRequest::class.java)
        assertEquals(mapOf("idToken" to "test-id"), session.toJsonValue(OwnerIdentityRequest("test-id")))
        val request = OwnerRegistrationRequest("test-id", "North Cafe")
        val required = mapOf("idToken" to "test-id", "restaurantName" to "North Cafe")
        assertEquals(required, registration.toJsonValue(request))
        assertEquals(required + ("slug" to "north-cafe"),
            registration.toJsonValue(request.copy(slug = "north-cafe")))
    }

    @Test
    fun `parses restaurant scoped sessions returned by owner sign in`() {
        val json = """
            {
              "token": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
              "expiresAt": 1797600000000,
              "staff": {"id":"google-subject","email":"owner@example.com","name":"Restaurant Owner"},
              "activeRestaurantId": "north-cafe",
              "restaurants": [{
                "id":"north-cafe",
                "slug":"north-cafe",
                "name":"North Cafe",
                "sessionToken":"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                "expiresAt":1797600000000
              }],
              "memberships": [{"restaurant":"north-cafe","role":"owner","active":true}]
            }
        """.trimIndent()

        val response = moshi.adapter(OwnerIdentityResponse::class.java).fromJson(json)

        assertNotNull(response)
        assertEquals("north-cafe", response?.activeRestaurantId)
        assertEquals("owner@example.com", response?.staff?.email)
        assertEquals("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
            response?.restaurants?.single()?.sessionToken)
        assertEquals("owner", response?.memberships?.single()?.role)
        assertEquals(true, response?.memberships?.single()?.active)
    }

    @Test
    fun `accepts an empty membership response without inventing a session`() {
        val response = moshi.adapter(OwnerIdentityResponse::class.java)
            .fromJson("""{"token":null,"expiresAt":null,"restaurants":[],"memberships":[]}""")

        assertNotNull(response)
        assertNull(response?.token)
        assertEquals(emptyList<OwnerIdentityRestaurant>(), response?.restaurants)
        assertEquals(emptyList<OwnerIdentityMembership>(), response?.memberships)
    }
}
