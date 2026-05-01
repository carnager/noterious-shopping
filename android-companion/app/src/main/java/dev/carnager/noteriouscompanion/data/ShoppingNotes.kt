package dev.carnager.noteriouscompanion.data

import dev.carnager.noteriouscompanion.model.ShoppingCatalogDocument
import dev.carnager.noteriouscompanion.model.ShoppingCatalogItem
import dev.carnager.noteriouscompanion.model.ShoppingCatalogSection
import dev.carnager.noteriouscompanion.model.ShoppingListDocument
import dev.carnager.noteriouscompanion.model.ShoppingListItem
import dev.carnager.noteriouscompanion.model.ShoppingListSection

object ShoppingNotes {
    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val listItemRegex = Regex("""^- \[( |x|X)]\s+(.*)$""")
    private val catalogItemRegex = Regex("""^- (.+)$""")
    private val checkboxPrefixRegex = Regex("""^\[( |x|X)]\s+""")
    private val inlinePropertyRegex = Regex("""\s*\[([A-Za-z0-9_-]+):\s*([^\]]*)]""")
    private val frontmatterKeyRegex = Regex("""^([A-Za-z0-9_-]+):(?:\s*(.*))?$""")

    fun parseList(markdown: String?, fallbackTitle: String): ShoppingListDocument {
        val split = splitFrontmatter(normalizeMarkdown(markdown))
        val lines = split.bodyLines
        val sections = linkedMapOf<String, MutableList<ShoppingListItem>>()
        var title = fallbackTitle.ifBlank { "Einkaufsliste" }
        var currentSection = "Allgemein"
        var occurrence = 0
        var reminder: String? = extractFrontmatterReminder(split.frontmatterLines)

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank() || line.startsWith(">")) {
                continue
            }
            val heading = headingRegex.matchEntire(line)
            if (heading != null) {
                val level = heading.groupValues[1].length
                val text = heading.groupValues[2].trim()
                if (level == 1 && text.isNotBlank()) {
                    title = text
                } else if (level >= 2 && text.isNotBlank()) {
                    currentSection = text
                    sections.putIfAbsent(currentSection, mutableListOf())
                }
                continue
            }

            val match = listItemRegex.matchEntire(line) ?: continue
            val checked = match.groupValues[1].equals("x", ignoreCase = true)
            val parsedItem = parseInlineItem(match.groupValues[2])
            if (parsedItem.properties.containsKey("remind")) {
                if (reminder.isNullOrBlank()) {
                    reminder = parsedItem.properties["remind"]
                }
                continue
            }
            occurrence += 1
            sections.getOrPut(currentSection) { mutableListOf() } += ShoppingListItem(
                id = "${normalizeKey(currentSection)}:${normalizeKey(parsedItem.name)}:$occurrence",
                category = currentSection,
                name = parsedItem.name,
                checked = checked,
                properties = parsedItem.properties,
            )
        }

        return ShoppingListDocument(
            title = title,
            sections = sections.entries.map { (sectionTitle, items) ->
                ShoppingListSection(title = sectionTitle, items = items)
            },
            reminder = reminder,
            frontmatterLines = split.frontmatterLines.filterNot(::isReminderFrontmatterLine),
        )
    }

    fun renderList(document: ShoppingListDocument): String {
        val lines = mutableListOf<String>()
        val frontmatterLines = document.frontmatterLines
            .filterNot(::isReminderFrontmatterLine)
            .toMutableList()
        document.reminder?.takeIf(String::isNotBlank)?.let { remind ->
            frontmatterLines += "notification: ${renderFrontmatterScalar(remind)}"
        }
        if (frontmatterLines.isNotEmpty()) {
            lines += "---"
            lines += frontmatterLines
            lines += "---"
            lines += ""
        }
        lines += "# ${document.title.ifBlank { "Einkaufsliste" }}"
        document.sections.forEach { section ->
            if (lines.isNotEmpty()) {
                lines += ""
            }
            lines += "## ${section.title}"
            section.items.forEach { item ->
                val marker = if (item.checked) "x" else " "
                lines += "- [$marker] ${renderInlineItem(item.name, item.properties)}"
            }
        }
        return lines.joinToString("\n").trimEnd() + "\n"
    }

    fun parseCatalog(markdown: String?, fallbackTitle: String): ShoppingCatalogDocument {
        val lines = normalizeMarkdown(markdown).lines()
        val sections = linkedMapOf<String, MutableList<ShoppingCatalogItem>>()
        var title = fallbackTitle.ifBlank { "Artikelkatalog" }
        var currentSection = "Allgemein"
        var occurrence = 0

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank() || line.startsWith(">")) {
                continue
            }
            val heading = headingRegex.matchEntire(line)
            if (heading != null) {
                val level = heading.groupValues[1].length
                val text = heading.groupValues[2].trim()
                if (level == 1 && text.isNotBlank()) {
                    title = text
                } else if (level >= 2 && text.isNotBlank()) {
                    currentSection = text
                    sections.putIfAbsent(currentSection, mutableListOf())
                }
                continue
            }

            val match = catalogItemRegex.matchEntire(line) ?: continue
            val itemContent = match.groupValues[1].replace(checkboxPrefixRegex, "")
            if (itemContent.startsWith("[")) {
                continue
            }
            val parsedItem = parseInlineItem(itemContent)
            if (parsedItem.name.isBlank()) {
                continue
            }
            occurrence += 1
            sections.getOrPut(currentSection) { mutableListOf() } += ShoppingCatalogItem(
                id = "${normalizeKey(currentSection)}:${normalizeKey(parsedItem.name)}:$occurrence",
                category = currentSection,
                name = parsedItem.name,
                properties = parsedItem.properties,
            )
        }

        return ShoppingCatalogDocument(
            title = title,
            sections = sections.entries.map { (sectionTitle, items) ->
                ShoppingCatalogSection(title = sectionTitle, items = items)
            },
        )
    }

    fun renderCatalog(document: ShoppingCatalogDocument): String {
        val lines = mutableListOf<String>()
        lines += "# ${document.title.ifBlank { "Artikelkatalog" }}"
        document.sections.forEach { section ->
            if (lines.isNotEmpty()) {
                lines += ""
            }
            lines += "## ${section.title}"
            section.items.forEach { item ->
                lines += "- ${renderInlineItem(item.name, item.properties)}"
            }
        }
        return lines.joinToString("\n").trimEnd() + "\n"
    }

    fun toggleListItem(document: ShoppingListDocument, itemId: String): ShoppingListDocument {
        return document.copy(
            sections = document.sections.map { section ->
                section.copy(
                    items = section.items.map { item ->
                        if (item.id == itemId) item.copy(checked = !item.checked) else item
                    },
                )
            },
        )
    }

    fun removeListItem(document: ShoppingListDocument, itemId: String): ShoppingListDocument {
        return document.copy(
            sections = document.sections.mapNotNull { section ->
                val remaining = section.items.filterNot { it.id == itemId }
                if (remaining.isEmpty()) {
                    null
                } else {
                    section.copy(items = remaining)
                }
            },
        )
    }

    fun updateListItem(
        document: ShoppingListDocument,
        itemId: String,
        category: String,
        name: String,
        value: String,
        note: String,
    ): ShoppingListDocument {
        val existing = document.sections.flatMap { it.items }.firstOrNull { it.id == itemId } ?: return document
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return document
        }
        val cleanCategory = category.trim().ifBlank { "Allgemein" }
        val nextProperties = existing.properties
            .filterKeys { it != "value" && it != "note" }
            .toMutableMap()
        value.trim().takeIf(String::isNotBlank)?.let { nextProperties["value"] = it }
        note.trim().takeIf(String::isNotBlank)?.let { nextProperties["note"] = it }

        val updatedItem = existing.copy(
            category = cleanCategory,
            name = cleanName,
            properties = nextProperties,
        )

        val withoutItem = document.sections.mapNotNull { section ->
            val remaining = section.items.filterNot { it.id == itemId }
            if (remaining.isEmpty()) null else section.copy(items = remaining)
        }

        return document.copy(
            sections = upsertListSection(withoutItem, cleanCategory, updatedItem),
        )
    }

    fun addCatalogItemToList(document: ShoppingListDocument, catalogItem: ShoppingCatalogItem): ShoppingListDocument {
        val existing = document.sections.flatMap { it.items }
            .firstOrNull { normalizeKey(it.name) == normalizeKey(catalogItem.name) }
        if (existing != null) {
            return toggleListItemIfChecked(document, existing.id)
        }

        val targetSection = catalogItem.category.ifBlank { "Allgemein" }
        val item = ShoppingListItem(
            id = "${normalizeKey(targetSection)}:${normalizeKey(catalogItem.name)}:${document.sections.sumOf { it.items.size } + 1}",
            category = targetSection,
            name = catalogItem.name,
            checked = false,
            properties = catalogItem.properties.filterKeys { it != "fav" },
        )
        return document.copy(
            sections = upsertListSection(document.sections, targetSection, item),
        )
    }

    fun addOrUpdateCatalogItem(
        document: ShoppingCatalogDocument,
        category: String,
        name: String,
        value: String,
        favorite: Boolean,
    ): ShoppingCatalogDocument {
        val cleanCategory = category.trim().ifBlank { "Allgemein" }
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return document
        }
        val nextProperties = linkedMapOf<String, String>()
        value.trim().takeIf(String::isNotBlank)?.let { nextProperties["value"] = it }
        if (favorite) {
            nextProperties["fav"] = "true"
        }

        var replaced = false
        val sections = document.sections.map { section ->
            if (section.title != cleanCategory) {
                return@map section
            }
            val items = section.items.map { item ->
                if (normalizeKey(item.name) == normalizeKey(cleanName)) {
                    replaced = true
                    item.copy(name = cleanName, properties = nextProperties)
                } else {
                    item
                }
            }
            if (!replaced) {
                section.copy(
                    items = items + ShoppingCatalogItem(
                        id = "${normalizeKey(cleanCategory)}:${normalizeKey(cleanName)}:${section.items.size + 1}",
                        category = cleanCategory,
                        name = cleanName,
                        properties = nextProperties,
                    ),
                )
            } else {
                section.copy(items = items)
            }
        }

        if (sections.any { it.title == cleanCategory }) {
            return document.copy(sections = sections)
        }
        return document.copy(
            sections = document.sections + ShoppingCatalogSection(
                title = cleanCategory,
                items = listOf(
                    ShoppingCatalogItem(
                        id = "${normalizeKey(cleanCategory)}:${normalizeKey(cleanName)}:1",
                        category = cleanCategory,
                        name = cleanName,
                        properties = nextProperties,
                    ),
                ),
            ),
        )
    }

    fun deleteCatalogItem(document: ShoppingCatalogDocument, itemId: String): ShoppingCatalogDocument {
        return document.copy(
            sections = document.sections.mapNotNull { section ->
                val remaining = section.items.filterNot { it.id == itemId }
                if (remaining.isEmpty()) {
                    null
                } else {
                    section.copy(items = remaining)
                }
            },
        )
    }

    private fun toggleListItemIfChecked(document: ShoppingListDocument, itemId: String): ShoppingListDocument {
        val item = document.sections.flatMap { it.items }.firstOrNull { it.id == itemId } ?: return document
        return if (item.checked) {
            toggleListItem(document, itemId)
        } else {
            document
        }
    }

    private fun upsertListSection(
        sections: List<ShoppingListSection>,
        title: String,
        item: ShoppingListItem,
    ): List<ShoppingListSection> {
        if (sections.any { it.title == title }) {
            return sections.map { section ->
                if (section.title == title) section.copy(items = section.items + item) else section
            }
        }
        return sections + ShoppingListSection(title = title, items = listOf(item))
    }

    private fun parseInlineItem(raw: String): ParsedInlineItem {
        val properties = linkedMapOf<String, String>()
        inlinePropertyRegex.findAll(raw).forEach { match ->
            properties[match.groupValues[1]] = match.groupValues[2].trim()
        }
        val name = inlinePropertyRegex.replace(raw, "").replace(Regex("""\s+"""), " ").trim()
        return ParsedInlineItem(name = name, properties = properties)
    }

    private fun renderInlineItem(name: String, properties: Map<String, String>): String {
        val orderedKeys = listOf("value", "note", "fav")
        val renderedProperties = buildList {
            orderedKeys.forEach { key ->
                properties[key]?.takeIf(String::isNotBlank)?.let { value ->
                    add("[$key: $value]")
                }
            }
            properties.keys
                .filterNot { it in orderedKeys }
                .sorted()
                .forEach { key ->
                    properties[key]?.takeIf(String::isNotBlank)?.let { value ->
                        add("[$key: $value]")
                    }
                }
        }
        return (listOf(name.trim()) + renderedProperties).filter(String::isNotBlank).joinToString(" ").trim()
    }

    private fun normalizeMarkdown(markdown: String?): String {
        return markdown.orEmpty().replace("\r\n", "\n")
    }

    private fun splitFrontmatter(markdown: String): FrontmatterSplit {
        val lines = markdown.lines()
        if (lines.firstOrNull()?.trim() != "---") {
            return FrontmatterSplit(emptyList(), lines)
        }

        val closingIndex = (1 until lines.size).firstOrNull { index ->
            lines[index].trim() == "---"
        }
        if (closingIndex == null) {
            return FrontmatterSplit(emptyList(), lines)
        }

        return FrontmatterSplit(
            frontmatterLines = lines.subList(1, closingIndex),
            bodyLines = lines.drop(closingIndex + 1),
        )
    }

    private fun extractFrontmatterReminder(frontmatterLines: List<String>): String? {
        frontmatterLines.forEach { rawLine ->
            val match = frontmatterKeyRegex.matchEntire(rawLine.trim()) ?: return@forEach
            val key = match.groupValues[1]
            if (!isReminderFrontmatterKey(key)) {
                return@forEach
            }
            val value = parseFrontmatterScalar(match.groupValues.getOrNull(2).orEmpty())
            if (value.isNotBlank()) {
                return value
            }
        }
        return null
    }

    private fun isReminderFrontmatterLine(rawLine: String): Boolean {
        val match = frontmatterKeyRegex.matchEntire(rawLine.trim()) ?: return false
        return isReminderFrontmatterKey(match.groupValues[1])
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

    private fun isReminderClickKey(key: String): Boolean {
        return key == "click" || key.endsWith("_click") || key.endsWith("-click")
    }

    private fun parseFrontmatterScalar(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"') ->
                trimmed.substring(1, trimmed.length - 1).replace("""\"""", "\"").replace("""\\""", "\\")
            trimmed.length >= 2 && trimmed.startsWith('\'') && trimmed.endsWith('\'') ->
                trimmed.substring(1, trimmed.length - 1)
            else -> trimmed
        }
    }

    private fun renderFrontmatterScalar(value: String): String {
        return buildString {
            append('"')
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    else -> append(char)
                }
            }
            append('"')
        }
    }

    private fun normalizeKey(raw: String): String {
        return raw.lowercase().trim().replace(Regex("""\s+"""), "-")
    }

    private data class FrontmatterSplit(
        val frontmatterLines: List<String>,
        val bodyLines: List<String>,
    )

    private data class ParsedInlineItem(
        val name: String,
        val properties: Map<String, String>,
    )
}
