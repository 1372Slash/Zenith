package com.etrisad.zenith.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    object Home : Screen("home", "Home", Icons.Filled.Home, Icons.Outlined.Home)
    object Focus : Screen("focus", "Focus", Icons.Filled.Shield, Icons.Outlined.Shield)
    object Settings : Screen("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    object UsageStats :
        Screen("usage_stats?origin={origin}", "Usage Stats", Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "usage_stats"
            else "usage_stats?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Bedtime : Screen("bedtime?origin={origin}", "Bedtime", Icons.Filled.Bedtime, Icons.Outlined.Bedtime) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "bedtime"
            else "bedtime?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Alarm : Screen("alarm?origin={origin}", "Alarm", Icons.Filled.Alarm, Icons.Outlined.Alarm) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "alarm"
            else "alarm?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object GracePeriod : Screen("grace_period?origin={origin}", "Grace Period", Icons.Filled.FreeBreakfast, Icons.Outlined.FreeBreakfast) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "grace_period"
            else "grace_period?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object EyeCare : Screen("eye_care?origin={origin}", "Eye Care", Icons.Filled.Settings, Icons.Outlined.RemoveRedEye) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "eye_care"
            else "eye_care?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object ReelsShield : Screen("reels_shield?origin={origin}", "Reels Shield", Icons.Filled.Shield, Icons.Outlined.Shield) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "reels_shield"
            else "reels_shield?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object RedirectShield : Screen("redirect_shield?origin={origin}", "Redirect Shield", Icons.Filled.Shield, Icons.Outlined.Shield) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "redirect_shield"
            else "redirect_shield?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object AppCategories : Screen("app_categories?origin={origin}", "App Categories", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "app_categories"
            else "app_categories?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object CategoryDetail : Screen("category_detail/{category}?origin={origin}", "Category", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String, sharedOrigin: String? = null): String {
            return if (sharedOrigin.isNullOrBlank()) {
                "category_detail/$category"
            } else {
                "category_detail/$category?origin=${android.net.Uri.encode(sharedOrigin)}"
            }
        }
    }



    object AppDetail : Screen(
        "app_detail/{packageName}?origin={origin}&appName={appName}&streak={streak}",
        "App Detail",
        Icons.Filled.Home,
        Icons.Outlined.Home
    ) {
        fun createRoute(
            packageName: String,
            sharedOrigin: String? = null,
            appName: String? = null,
            streak: Int = 0
        ): String {
            val query = buildList {
                if (!sharedOrigin.isNullOrBlank()) {
                    add("origin=${android.net.Uri.encode(sharedOrigin)}")
                }
                if (!appName.isNullOrBlank()) {
                    add("appName=${android.net.Uri.encode(appName)}")
                }
                if (streak > 0) {
                    add("streak=$streak")
                }
            }
            return if (query.isEmpty()) {
                "app_detail/$packageName"
            } else {
                "app_detail/$packageName?${query.joinToString("&")}"
            }
        }
    }

    object DatabaseDebug : Screen("database_debug", "Database Records", Icons.Filled.Settings, Icons.Outlined.Settings)

    object DataRepairment : Screen("data_repairment", "Data Repairment", Icons.Filled.Settings, Icons.Outlined.Settings)

    object FontTest : Screen("font_test", "Font Test", Icons.Filled.Settings, Icons.Outlined.Settings)

    object GSFlexCustomizer : Screen("gs_flex_customizer?origin={origin}", "GS Flex Customizer", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "gs_flex_customizer"
            else "gs_flex_customizer?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object SystemUsageDebug : Screen("system_usage_debug", "System Usage Fetch", Icons.Filled.Settings, Icons.Outlined.Settings)

    object ScreenTimeDebug : Screen("screen_time_debug", "Usage Diagnostics", Icons.Filled.Settings, Icons.Outlined.Settings)

    object OverlayAppearance : Screen("overlay_appearance?origin={origin}", "Overlay Appearance", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "overlay_appearance"
            else "overlay_appearance?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object SettingsCategory : Screen("settings_category/{category}", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String) = "settings_category/$category"
    }

    object LanguageSettings :
        Screen("language_settings?origin={origin}", "Language", Icons.Filled.Translate, Icons.Outlined.Translate) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "language_settings"
            else "language_settings?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object TranslationLanguages :
        Screen("translation_languages?origin={origin}", "Translations", Icons.Filled.Translate, Icons.Outlined.Translate) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "translation_languages"
            else "translation_languages?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object TranslationStrings :
        Screen("translation_strings/{locale}", "Strings", Icons.Filled.Translate, Icons.Outlined.Translate) {
        fun createRoute(locale: String) = "translation_strings/${android.net.Uri.encode(locale)}"
    }

    object Lockdown : Screen("lockdown?origin={origin}", "Lockdown", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "lockdown"
            else "lockdown?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object TamperProtection :
        Screen("tamper_protection?origin={origin}", "Tamper Protection", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "tamper_protection"
            else "tamper_protection?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Pomodoro :
        Screen("pomodoro?origin={origin}", "Pomodoro", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "pomodoro"
            else "pomodoro?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object PausePoint :
        Screen("pause_point?origin={origin}", "Pause Point", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "pause_point"
            else "pause_point?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object PausePointTypeSettings :
        Screen("pause_point_type/{type}", "Pause Point", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(type: String) = "pause_point_type/$type"
    }

    object Profile :
        Screen("profile?origin={origin}", "Profile", Icons.Filled.Person, Icons.Outlined.PersonOutline) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "profile"
            else "profile?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Recap :
        Screen("recap?origin={origin}", "Recap", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "recap"
            else "recap?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Achievements :
        Screen("achievements?highlightId={highlightId}&origin={origin}", "Achievements", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents) {
        fun createRoute(highlightId: String? = null, sharedOrigin: String? = null): String {
            val query = buildList {
                if (!highlightId.isNullOrBlank()) add("highlightId=${android.net.Uri.encode(highlightId)}")
                if (!sharedOrigin.isNullOrBlank()) add("origin=${android.net.Uri.encode(sharedOrigin)}")
            }
            return if (query.isEmpty()) "achievements" else "achievements?${query.joinToString("&")}"
        }
    }

    object Level :
        Screen("level", "Level", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)
}

val navItems = listOf(
    Screen.Home,
    Screen.Focus,
    Screen.Settings
)
