package dev.carnager.noteriouscompanion.data

import dev.carnager.noteriouscompanion.model.ApiAuthSession
import dev.carnager.noteriouscompanion.model.ApiPageDetail
import dev.carnager.noteriouscompanion.model.ApiPageSummary
import dev.carnager.noteriouscompanion.model.ApiPagesResponse
import dev.carnager.noteriouscompanion.model.ApiTaskItem
import dev.carnager.noteriouscompanion.model.ApiTasksResponse
import dev.carnager.noteriouscompanion.model.ReminderItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class PageConflictException(message: String) : Exception(message)

class CompanionRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    suspend fun fetchReminders(
        url: String,
        scopePrefix: String,
        bearerToken: String,
        username: String,
        password: String,
    ): List<ReminderItem> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(url)

        ensureAuthenticated(baseUrl, bearerToken, username, password)

        val tasksResponse = json.decodeFromString<ApiTasksResponse>(
            performGet(apiEndpointUrl(baseUrl, "tasks"), bearerToken, scopePrefix),
        )
        val pagesResponse = json.decodeFromString<ApiPagesResponse>(
            performGet(apiEndpointUrl(baseUrl, "pages"), bearerToken, scopePrefix),
        )

        buildReminderItems(
            tasks = tasksResponse.tasks,
            pages = pagesResponse.pages,
        )
    }

    suspend fun fetchPageContent(
        url: String,
        pagePath: String,
        scopePrefix: String,
        bearerToken: String,
        username: String,
        password: String,
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(url)
        val resolvedPagePath = resolveScopedPagePath(pagePath, scopePrefix)

        ensureAuthenticated(baseUrl, bearerToken, username, password)

        val response = json.decodeFromString<ApiPageDetail>(
            performGet(pageUrl(baseUrl, resolvedPagePath), bearerToken, scopePrefix),
        )
        response.rawMarkdown
    }

    suspend fun fetchOptionalPageContent(
        url: String,
        pagePath: String,
        scopePrefix: String,
        bearerToken: String,
        username: String,
        password: String,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            fetchPageContent(url, pagePath, scopePrefix, bearerToken, username, password)
        }.getOrElse { error ->
            if (isNotFoundError(error)) {
                null
            } else {
                throw error
            }
        }
    }

    suspend fun savePageContent(
        url: String,
        pagePath: String,
        scopePrefix: String,
        bearerToken: String,
        username: String,
        password: String,
        rawMarkdown: String,
        baseRawMarkdown: String,
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(url)
        val resolvedPagePath = resolveScopedPagePath(pagePath, scopePrefix)
        ensureAuthenticated(baseUrl, bearerToken, username, password)

        val response = performJSONRequest(
            url = pageUrl(baseUrl, resolvedPagePath),
            method = "PUT",
            bearerToken = bearerToken,
            scopePrefix = scopePrefix,
            requestBody = json.encodeToString(
                mapOf(
                    "rawMarkdown" to rawMarkdown,
                    "baseRawMarkdown" to baseRawMarkdown,
                ),
            ),
        )
        return@withContext json.decodeFromString<ApiPageDetail>(response).rawMarkdown
    }

    private fun buildReminderItems(
        tasks: List<ApiTaskItem>,
        pages: List<ApiPageSummary>,
    ): List<ReminderItem> {
        val taskReminders = tasks
            .asSequence()
            .filterNot(ApiTaskItem::done)
            .mapNotNull(::toTaskReminderItem)
        val noteReminders = pages
            .asSequence()
            .filterNot(::isTemplateSummary)
            .flatMap { page -> frontmatterReminderItems(page).asSequence() }

        return (taskReminders + noteReminders)
            .toList()
            .sortedWith(
                compareBy<ReminderItem>({ it.remind.orEmpty() }, { it.title }, { it.key }),
            )
    }

    private fun toTaskReminderItem(task: ApiTaskItem): ReminderItem? {
        val remind = task.remind?.trim()?.takeIf(String::isNotBlank) ?: return null
        val key = task.ref.ifBlank { "task:${task.page}|${task.text}|$remind" }
        val title = task.text.ifBlank { task.page.substringAfterLast('/').ifBlank { "Reminder" } }
        val content = when {
            !task.due.isNullOrBlank() -> "Due ${task.due}"
            task.page.isNotBlank() -> "Page: ${task.page}"
            else -> "From Noterious"
        }
        return ReminderItem(
            key = key,
            title = title,
            remind = remind,
            content = content,
            click = task.click?.trim()?.takeIf(String::isNotBlank),
        )
    }

    private fun frontmatterReminderItems(page: ApiPageSummary): List<ReminderItem> {
        val title = page.title.ifBlank { page.path.substringAfterLast('/').ifBlank { page.path } }
        return page.frontmatter.entries.mapNotNull { (key, value) ->
            if (!isReminderFrontmatterKey(key)) {
                return@mapNotNull null
            }
            val remind = value.jsonPrimitiveContentOrNull()?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            ReminderItem(
                key = "page:${page.path}|$key",
                title = title,
                remind = remind,
                content = buildPageReminderContent(page.path, key),
                click = reminderClickTarget(page.frontmatter, key),
            )
        }
    }

    private fun isTemplateSummary(page: ApiPageSummary): Boolean {
        return page.path.startsWith("_templates/") || page.path.contains("/_templates/")
    }

    private fun isReminderFrontmatterKey(key: String): Boolean {
        val normalized = key.trim().lowercase()
        if (normalized.isBlank() || isReminderClickKey(normalized)) {
            return false
        }
        return normalized == "notification" ||
            normalized == "notify" ||
            normalized == "remind" ||
            normalized == "reminder" ||
            Regex("""(^|[_-])(notify|notification|remind|reminder)([_-]|$)""").containsMatchIn(normalized)
    }

    private fun reminderClickTarget(frontmatter: JsonObject, fieldKey: String): String? {
        listOf("${fieldKey}_click", "${fieldKey}-click").forEach { key ->
            frontmatter[key]
                ?.jsonPrimitiveContentOrNull()
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?.let { return it }
        }
        return null
    }

    private fun isReminderClickKey(key: String): Boolean {
        return key == "click" || key.endsWith("_click") || key.endsWith("-click")
    }

    private fun isGenericReminderFrontmatterKey(key: String): Boolean {
        return when (key.trim().lowercase()) {
            "notification", "notify", "remind", "reminder" -> true
            else -> false
        }
    }

    private fun buildPageReminderContent(pagePath: String, fieldKey: String): String {
        return if (isGenericReminderFrontmatterKey(fieldKey)) {
            "Page: $pagePath"
        } else {
            "${fieldKey.replace('_', ' ').replace('-', ' ')} · $pagePath"
        }
    }

    private fun ensureAuthenticated(baseUrl: String, bearerToken: String, username: String, password: String) {
        if (bearerToken.isNotBlank() || username.isBlank() || password.isBlank()) {
            return
        }

        val currentSession = runCatching {
            loadSession(baseUrl)
        }.getOrNull()
        if (currentSession?.authenticated == true) {
            return
        }
        if (currentSession?.setupRequired == true) {
            throw IllegalStateException("Server requires initial account setup before the companion can log in.")
        }

        runCatching {
            login(baseUrl, username, password)
        }.onFailure { error ->
            if (!isSkippableLoginError(error)) {
                throw error
            }
        }
    }

    private fun isMissingApiLoginEndpoint(error: Throwable): Boolean {
        val message = error.message.orEmpty()
        return message.startsWith("API login failed: HTTP 404:") ||
            message.startsWith("API login failed: HTTP 405:") ||
            message.startsWith("API login failed: HTTP 501:")
    }

    private fun isSkippableLoginError(error: Throwable): Boolean {
        val message = error.message.orEmpty()
        return isMissingApiLoginEndpoint(error) ||
            message.startsWith("Login failed: HTTP 404:") ||
            message.startsWith("Login failed: HTTP 405:") ||
            message.startsWith("Login failed: HTTP 501:") ||
            message.startsWith("API login failed: HTTP 503:")
    }

    private fun isNotFoundError(error: Throwable): Boolean {
        val message = error.message.orEmpty()
        return message.startsWith("API endpoint not found:") ||
            message.startsWith("HTTP 404 from")
    }

    private fun login(baseUrl: String, username: String, password: String) {
        clearCookies()
        runCatching {
            loginWithApi(baseUrl, username, password)
        }.onFailure { error ->
            if (!isMissingApiLoginEndpoint(error)) {
                throw error
            }
            loginWithLegacyEndpoint(baseUrl, username, password)
        }
    }

    private fun loadSession(baseUrl: String): ApiAuthSession {
        return json.decodeFromString(performGet(apiEndpointUrl(baseUrl, "auth/me"), "", ""))
    }

    private fun loginWithApi(baseUrl: String, username: String, password: String) {
        val authUrl = apiEndpointUrl(baseUrl, "auth/login")
        val requestBody = json.encodeToString(
            mapOf(
                "username" to username,
                "password" to password,
            ),
        )

        val connection = (URL(authUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            instanceFollowRedirects = false
            applyCommonRequestHeaders(
                bearerToken = "",
                scopePrefix = "",
                contentType = "application/json",
            )
        }

        try {
            writeBody(connection.outputStream, requestBody)
            val status = connection.responseCode
            val responseBody = connection.inputStreamOrError()
            if (status !in 200..299) {
                throw IllegalStateException("API login failed: HTTP $status: $responseBody")
            }

            val session = runCatching {
                json.decodeFromString<ApiAuthSession>(responseBody)
            }.getOrElse {
                throw IllegalStateException("API login failed: invalid response body")
            }
            if (!session.authenticated) {
                throw IllegalStateException("API login failed: session not authenticated")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun loginWithLegacyEndpoint(baseUrl: String, username: String, password: String) {
        val authUrl = "$baseUrl/.auth"
        val body = buildString {
            append("username=")
            append(URLEncoder.encode(username, Charsets.UTF_8.name()))
            append("&password=")
            append(URLEncoder.encode(password, Charsets.UTF_8.name()))
            append("&rememberMe=true")
        }

        val connection = (URL(authUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            instanceFollowRedirects = false
            applyCommonRequestHeaders(
                bearerToken = "",
                scopePrefix = "",
                contentType = "application/x-www-form-urlencoded",
            )
        }

        try {
            writeBody(connection.outputStream, body)

            val status = connection.responseCode
            val responseBody = connection.inputStreamOrError()

            if (status !in 200..299) {
                throw IllegalStateException("Login failed: HTTP $status: $responseBody")
            }

            if (!responseBody.contains("\"status\":\"ok\"")) {
                throw IllegalStateException("Login failed: $responseBody")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun clearCookies() {
        cookieManager.cookieStore.removeAll()
    }

    private fun performGet(url: String, bearerToken: String, scopePrefix: String): String {
        return performRequest(url, "GET", bearerToken, scopePrefix)
    }

    private fun performJSONRequest(
        url: String,
        method: String,
        bearerToken: String,
        scopePrefix: String,
        requestBody: String,
    ): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            applyCommonRequestHeaders(
                bearerToken = bearerToken,
                scopePrefix = scopePrefix,
                contentType = "application/json",
            )
        }

        try {
            writeBody(connection.outputStream, requestBody)
            val status = connection.responseCode
            val body = connection.inputStreamOrError()
            if (body.isBlank() && status !in 200..299) {
                throw IllegalStateException("HTTP $status with empty response body")
            }

            if (status !in 200..299) {
                if (status == 404) {
                    throw IllegalStateException("API endpoint not found: $url")
                }
                if (status == 409) {
                    throw PageConflictException("HTTP 409 from $url: $body")
                }
                throw IllegalStateException("HTTP $status from $url: $body")
            }

            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun performRequest(url: String, method: String, bearerToken: String, scopePrefix: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 10_000
            applyCommonRequestHeaders(
                bearerToken = bearerToken,
                scopePrefix = scopePrefix,
                contentType = null,
            )
        }

        try {
            val status = connection.responseCode
            val body = connection.inputStreamOrError()
            if (body.isBlank() && status !in 200..299) {
                throw IllegalStateException("HTTP $status with empty response body")
            }

            if (status !in 200..299) {
                if (status == 404) {
                    throw IllegalStateException("API endpoint not found: $url")
                }
                throw IllegalStateException("HTTP $status from $url: $body")
            }

            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun normalizeBaseUrl(rawUrl: String): String {
        var trimmed = rawUrl.trim().removeSuffix("/")
        if (trimmed.isBlank()) {
            return trimmed
        }

        val knownSuffixes = listOf(
            "/api",
            "/api/tasks",
            "/api/pages",
            "/api/auth/login",
            "/api/auth/me",
        )
        for (suffix in knownSuffixes) {
            if (trimmed.contains(suffix)) {
                trimmed = trimmed.substringBefore(suffix)
                break
            }
        }

        return trimmed.removeSuffix("/")
    }

    private fun apiEndpointUrl(baseUrl: String, endpoint: String): String {
        return "$baseUrl/api/$endpoint"
    }

    private fun pageUrl(baseUrl: String, pagePath: String): String {
        val encodedPath = pagePath.trim().split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
        }
        return "${apiEndpointUrl(baseUrl, "pages")}/$encodedPath"
    }

    private fun resolveScopedPagePath(pagePath: String, scopePrefix: String): String {
        val normalizedPath = pagePath.trim().trim('/').replace("\\", "/")
        val normalizedScope = normalizedScopePrefix(scopePrefix)
        if (normalizedPath.isBlank() || normalizedScope.isBlank()) {
            return normalizedPath
        }
        return when {
            normalizedPath == normalizedScope -> normalizedPath
            normalizedPath.startsWith("$normalizedScope/") -> normalizedPath
            else -> "$normalizedScope/$normalizedPath"
        }
    }

    private fun normalizedScopePrefix(scopePrefix: String): String {
        return scopePrefix.trim().trim('/')
    }

    private fun HttpURLConnection.applyCommonRequestHeaders(
        bearerToken: String,
        scopePrefix: String,
        contentType: String?,
    ) {
        setRequestProperty("Accept", "application/json")
        setRequestProperty("X-Noterious-Client-Id", clientInstanceId)
        contentType?.takeIf(String::isNotBlank)?.let { value ->
            setRequestProperty("Content-Type", value)
        }
        if (bearerToken.isNotBlank()) {
            setRequestProperty("Authorization", "Bearer $bearerToken")
        }
        normalizedScopePrefix(scopePrefix).takeIf(String::isNotBlank)?.let { scope ->
            setRequestProperty("X-Noterious-Scope", scope)
        }
    }

    private fun JsonElement?.jsonPrimitiveContentOrNull(): String? {
        return (this as? JsonPrimitive)?.content
    }

    private fun HttpURLConnection.inputStreamOrError(): String {
        val stream = if (responseCode in 200..299) inputStream else errorStream
        return stream?.let(::readStream).orEmpty()
    }

    private fun readStream(stream: InputStream): String {
        return BufferedReader(InputStreamReader(stream)).use { reader -> reader.readText() }
    }

    private fun writeBody(outputStream: OutputStream, body: String) {
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(body)
        }
    }

    companion object {
        private val clientInstanceId = "android-${UUID.randomUUID()}"
        private val cookieManager = CookieManager(null, CookiePolicy.ACCEPT_ALL).also {
            java.net.CookieHandler.setDefault(it)
        }
    }
}
