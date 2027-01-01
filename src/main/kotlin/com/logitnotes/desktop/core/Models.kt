package com.logitnotes.desktop.core

import kotlinx.serialization.Serializable
import java.util.UUID

const val DEFAULT_FOLDER = "General"

fun newId(): String = UUID.randomUUID().toString()

/** Ids become file names, so anything that is not a UUID is rejected. */
fun requireValidId(id: String) =
    require(Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}").matches(id)) { "Invalid id" }

@Serializable
data class Attachment(val id: String, val name: String, val size: Long) {
    val isImage: Boolean
        get() = name.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
}

/** Something that an AI read. [client] is the name it gave. */
@Serializable
data class AiRead(val time: Long, val client: String, val tool: String, val detail: String)

/** What the person lets an AI read. It is encrypted because it has the names of folders and notes. */
@Serializable
data class AiAccess(val folders: Set<String> = emptySet(), val reads: List<AiRead> = emptyList())

@Serializable
data class Note(
    val id: String,
    val title: String = "",
    val content: String = "",
    val folder: String = DEFAULT_FOLDER,
    val tags: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val pinned: Boolean = false,
    val trashed: Boolean = false,
    val attachments: List<Attachment> = emptyList()
) {
    val isBlank: Boolean get() = title.isBlank() && content.isBlank() && attachments.isEmpty()
}
