package dev.carnager.noteriouscompanion.model

data class ShoppingListDocument(
    val title: String = "Einkaufsliste",
    val sections: List<ShoppingListSection> = emptyList(),
    val reminder: String? = null,
    val frontmatterLines: List<String> = emptyList(),
)

data class ShoppingListSection(
    val title: String,
    val items: List<ShoppingListItem> = emptyList(),
)

data class ShoppingListItem(
    val id: String,
    val category: String,
    val name: String,
    val checked: Boolean,
    val properties: Map<String, String> = emptyMap(),
) {
    val value: String?
        get() = properties["value"]?.takeIf(String::isNotBlank)

    val note: String?
        get() = properties["note"]?.takeIf(String::isNotBlank)
}

data class ShoppingCatalogDocument(
    val title: String = "Artikelkatalog",
    val sections: List<ShoppingCatalogSection> = emptyList(),
)

data class ShoppingCatalogSection(
    val title: String,
    val items: List<ShoppingCatalogItem> = emptyList(),
)

data class ShoppingCatalogItem(
    val id: String,
    val category: String,
    val name: String,
    val properties: Map<String, String> = emptyMap(),
) {
    val value: String?
        get() = properties["value"]?.takeIf(String::isNotBlank)

    val favorite: Boolean
        get() = properties["fav"]?.equals("true", ignoreCase = true) == true
}
