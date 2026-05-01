package dev.carnager.noteriouscompanion

import android.content.Intent
import android.net.Uri

enum class AppDestination {
    Shopping,
    Catalog,
    Settings,
}

data class AppLink(
    val destination: AppDestination,
)

object AppLinks {
    private val supportedSchemes = setOf("noteriousshopping", "noterious-shopping")

    fun fromIntent(intent: Intent?): AppLink? {
        val uri = intent?.data ?: return null
        return fromUri(uri)
    }

    fun fromUri(uri: Uri?): AppLink? {
        if (uri == null) {
            return null
        }
        val scheme = uri.scheme?.trim()?.lowercase().orEmpty()
        if (scheme !in supportedSchemes) {
            return null
        }
        return AppLink(destination = destinationFromUri(uri) ?: AppDestination.Shopping)
    }

    fun defaultUri(destination: AppDestination = AppDestination.Shopping): Uri {
        return Uri.parse("noteriousshopping://${destination.segment}")
    }

    private fun destinationFromUri(uri: Uri): AppDestination? {
        val host = uri.host?.trim().orEmpty()
        val firstSegment = uri.pathSegments.firstOrNull()?.trim().orEmpty()
        val queryScreen = uri.getQueryParameter("screen")?.trim().orEmpty()

        return parseDestination(host)
            ?: parseDestination(firstSegment)
            ?: parseDestination(queryScreen)
    }

    private fun parseDestination(raw: String): AppDestination? {
        return when (raw.lowercase()) {
            "shopping", "list", "einkauf", "einkaufsliste" -> AppDestination.Shopping
            "catalog", "katalog" -> AppDestination.Catalog
            "settings", "prefs", "preferences" -> AppDestination.Settings
            else -> null
        }
    }

    private val AppDestination.segment: String
        get() = when (this) {
            AppDestination.Shopping -> "shopping"
            AppDestination.Catalog -> "catalog"
            AppDestination.Settings -> "settings"
        }
}
