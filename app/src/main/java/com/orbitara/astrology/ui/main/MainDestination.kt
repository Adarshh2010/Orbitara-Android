package com.orbitara.astrology.ui.main

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.orbitara.astrology.R
import com.orbitara.astrology.data.DeepLinkTab

/** The five persistent app destinations and every piece of metadata that identifies them. */
@Immutable
enum class MainDestination(
    @param:StringRes val labelRes: Int,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector,
    val analyticsName: String,
    val deepLinkTab: DeepLinkTab,
) {
    Home(R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home, "Tab_0_Home", DeepLinkTab.Home),
    Ask(R.string.nav_ask, Icons.Outlined.Forum, Icons.Filled.Forum, "Tab_1_Ask", DeepLinkTab.Ask),
    Journal(R.string.nav_journal, Icons.Outlined.Book, Icons.Filled.Book, "Tab_2_Journal", DeepLinkTab.Journal),
    Explore(R.string.nav_explore, Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome, "Tab_3_Explore", DeepLinkTab.Explore),
    Profile(R.string.nav_profile, Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle, "Tab_4_Profile", DeepLinkTab.Profile),
    ;

    companion object {
        fun fromDeepLink(tab: DeepLinkTab): MainDestination? = entries.firstOrNull {
            it.deepLinkTab == tab
        }

        fun fromSavedName(name: String?): MainDestination = entries.firstOrNull {
            it.name == name
        } ?: Home
    }
}

/** Pure navigation state, kept outside Compose so history and restoration are unit-testable. */
@Immutable
data class MainNavigationState(
    val selected: MainDestination = MainDestination.Home,
    val history: List<MainDestination> = emptyList(),
) {
    fun navigate(target: MainDestination): MainNavigationState {
        if (target == selected) return this
        return MainNavigationState(
            selected = target,
            history = history.filterNot { it == target } + selected,
        )
    }

    fun back(): MainNavigationState? {
        val previous = history.lastOrNull() ?: return null
        return MainNavigationState(previous, history.dropLast(1))
    }

    companion object {
        fun restore(selectedName: String?, historyNames: List<String>): MainNavigationState {
            val selected = MainDestination.fromSavedName(selectedName)
            val history = historyNames.mapNotNull { saved ->
                MainDestination.entries.firstOrNull { it.name == saved }
            }.filterNot { it == selected }.distinct()
            return MainNavigationState(selected, history)
        }
    }
}
