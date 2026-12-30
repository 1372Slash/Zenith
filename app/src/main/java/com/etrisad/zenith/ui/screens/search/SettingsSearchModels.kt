package com.etrisad.zenith.ui.screens.search

import com.etrisad.zenith.ui.icons.MaterialSymbol

enum class SearchSection(val label: String) {
    PROTECTION("Protection"),
    FOCUS_TRACKING("Focus & Stats"),
    NOTIFICATIONS_OVERLAYS("Alerts & HUD"),
    GENERAL("General"),
    APPEARANCE("Appearance"),
    PRIVACY("Privacy"),
    PERFORMANCE("Performance"),
    DATA("Data"),
    NAVIGATION("Screens"),
    DEVELOPER("Developer")
}

sealed interface SearchDestination {
    data class Route(val route: String) : SearchDestination
    data class Tab(val route: String) : SearchDestination
    data object Permissions : SearchDestination
    data object GuidedPath : SearchDestination
}

data class SearchableFeature(
    val id: String,
    val title: String,
    val subtitle: String,
    val breadcrumb: String,
    val section: SearchSection,
    val icon: MaterialSymbol,
    val destination: SearchDestination,
    val keywords: List<String> = emptyList(),
    val intents: List<String> = emptyList(),
    val concepts: Set<String> = emptySet(),
    val requiresDeveloperMode: Boolean = false
)

data class SearchSuggestion(
    val query: String,
    val label: String,
    val isDescriptive: Boolean,
    val icon: MaterialSymbol
)

data class SearchResult(
    val item: SearchableFeature,
    val score: Int,
    val matchedByDescription: Boolean,
    val matchedIntentHint: String? = null
)
