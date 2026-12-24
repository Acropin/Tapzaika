package com.acropin.owner.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PATCH
import retrofit2.http.Path

interface StaffInviteApi {
    @GET("api/businesses/{slug}/staff/memberships")
    suspend fun list(@Header("Authorization") auth: String, @Path("slug") slug: String): StaffRoster

    @POST("api/businesses/{slug}/staff/invites")
    suspend fun invite(
        @Header("Authorization") auth: String,
        @Path("slug") slug: String,
        @Body body: StaffInviteRequest
    ): StaffInviteLink

    @PATCH("api/businesses/{slug}/staff/memberships/{id}")
    suspend fun updatePermissions(
        @Header("Authorization") auth: String,
        @Path("slug") slug: String,
        @Path("id") id: String,
        @Body body: StaffPermissionUpdateRequest
    ): StaffPermissionUpdateResult

    @DELETE("api/businesses/{slug}/staff/{kind}/{id}")
    suspend fun revoke(
        @Header("Authorization") auth: String, @Path("slug") slug: String,
        @Path("kind") kind: String, @Path("id") id: String
    ): StaffRevocation
}

@JsonClass(generateAdapter = true)
data class StaffRoster(val entries: List<StaffRosterEntry>)

@JsonClass(generateAdapter = true)
data class StaffRosterEntry(
    val id: String,
    @param:Json(name = "display_name") val name: String,
    val role: String,
    val status: String,
    val canManageStock: Boolean = false,
    val canCancelCooked: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StaffInviteRequest(
    val name: String,
    val email: String,
    val role: String,
    val canManageStock: Boolean = false,
    val canCancelCooked: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StaffPermissionUpdateRequest(
    val canManageStock: Boolean,
    val canCancelCooked: Boolean
)

@JsonClass(generateAdapter = true)
data class StaffPermissionUpdateResult(
    val updated: Boolean,
    val canManageStock: Boolean,
    val canCancelCooked: Boolean
)

@JsonClass(generateAdapter = true)
data class StaffInviteLink(val url: String)

@JsonClass(generateAdapter = true)
data class StaffRevocation(val revoked: Boolean)
