package com.acropin.owner.data.remote

import com.acropin.owner.data.model.DiningTable
import com.squareup.moshi.JsonClass
import java.io.IOException
import java.net.URI

@JsonClass(generateAdapter = true)
internal data class TableCreation(val number: String, val zone: String, val capacity: Int)

@JsonClass(generateAdapter = true)
internal data class OwnerTables(val businessSlug: String, val tables: List<OwnerTable>)

@JsonClass(generateAdapter = true)
internal data class OwnerTableResponse(val businessSlug: String, val table: OwnerTable)

@JsonClass(generateAdapter = true)
internal data class OwnerTable(
    val id: String, val number: String, val token: String, val qrPath: String,
    val zone: String? = null, val diningType: String = "", val capacity: Int? = null, val active: Boolean = true
) {
    fun toTable(origin: String, slug: String): DiningTable {
        val base = URI(origin)
        if (base.scheme != "https" || base.host == null || base.userInfo != null ||
            !slug.matches(Regex("[a-z0-9_-]+")) || !id.matches(Regex("[A-Za-z0-9_-]+")) ||
            number.isBlank() || !token.matches(Regex("[A-Za-z0-9_.~-]{1,256}")) ||
            qrPath != "/browse/$slug#t=$token"
        ) throw IOException("The server did not confirm this restaurant’s QR link.")
        return DiningTable(number, zone ?: diningType, capacity ?: 0, base.resolve(qrPath).toString(),
            lastScannedAt = null, tableToken = token, serverId = id, active = active)
    }
}
