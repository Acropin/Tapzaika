package com.acropin.owner.data.model

private val spaces = Regex("\\s+")
internal fun String.dishKey() = trim().lowercase().replace(spaces, " ")

// Keep variant and dietary words in the identity even when photos are shared.
internal fun planImport(existing: List<MenuItem>, rows: List<MenuItem>): List<MenuItem> {
    val current = existing.associateBy { it.name.dishKey() }
    return rows.groupBy { it.name.dishKey() }.mapNotNull { (key, group) ->
        val old = current[key]
        val photo = group.firstNotNullOfOrNull { it.imageUrl.dishImage().ifEmpty { null } }.orEmpty()
        when {
            old == null -> group.first().copy(id = "", imageUrl = photo)
            old.imageUrl.dishImage().isEmpty() && photo.isNotEmpty() -> old.copy(imageUrl = photo)
            else -> null
        }
    }
}
