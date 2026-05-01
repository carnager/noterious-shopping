package dev.carnager.noteriouscompanion.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ApiAuthSession(
    val authenticated: Boolean = false,
    val setupRequired: Boolean = false,
)

@Serializable
data class ApiTasksResponse(
    val tasks: List<ApiTaskItem> = emptyList(),
)

@Serializable
data class ApiPagesResponse(
    val pages: List<ApiPageSummary> = emptyList(),
)

@Serializable
data class ApiPageSummary(
    val path: String = "",
    val title: String = "",
    val frontmatter: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class ApiPageDetail(
    val rawMarkdown: String = "",
)

@Serializable
data class ApiTaskItem(
    val ref: String = "",
    val page: String = "",
    val text: String = "",
    val done: Boolean = false,
    @Serializable(with = FlexibleStringSerializer::class)
    val due: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val remind: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val click: String? = null,
)

@Serializable
data class ReminderItem(
    val key: String = "",
    val title: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val remind: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val content: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val click: String? = null,
)
