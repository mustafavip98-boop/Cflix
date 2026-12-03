package com.ciflix.app.ui.navigation

import kotlinx.serialization.Serializable

sealed interface CifliXRoute {
    @Serializable
    data object Home : CifliXRoute

    @Serializable
    data object Search : CifliXRoute

    @Serializable
    data object Library : CifliXRoute

    @Serializable
    data object Plugins : CifliXRoute

    @Serializable
    data object Settings : CifliXRoute

    @Serializable
    data class SectionAll(
        val sectionId: String,
        val title: String
    ) : CifliXRoute

    @Serializable
    data class Detail(
        val compositeKey: String,
        val autoResolve: Boolean = false
    ) : CifliXRoute

    @Serializable
    data class Player(val mediaKey: String) : CifliXRoute
}
