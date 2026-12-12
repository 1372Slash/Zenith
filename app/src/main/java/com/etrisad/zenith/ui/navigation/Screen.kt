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
        Screen("usage_stats", "Usage Stats", Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List)

    object Bedtime : Screen("bedtime", "Bedtime", Icons.Filled.Bedtime, Icons.Outlined.Bedtime)

    object Alarm : Screen("alarm", "Alarm", Icons.Filled.Alarm, Icons.Outlined.Alarm)

    object GracePeriod : Screen("grace_period", "Grace Period", Icons.Filled.FreeBreakfast, Icons.Outlined.FreeBreakfast)

    object EyeCare : Screen("eye_care", "Eye Care", Icons.Filled.Settings, Icons.Outlined.RemoveRedEye)

    object ReelsShield : Screen("reels_shield", "Reels Shield", Icons.Filled.Shield, Icons.Outlined.Shield)

    object RedirectShield : Screen("redirect_shield", "Redirect Shield", Icons.Filled.Shield, Icons.Outlined.Shield)

    object AppCategories : Screen("app_categories", "App Categories", Icons.Filled.Settings, Icons.Outlined.Settings)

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

    object GSFlexCustomizer : Screen("gs_flex_customizer", "GS Flex Customizer", Icons.Filled.Settings, Icons.Outlined.Settings)

    object SystemUsageDebug : Screen("system_usage_debug", "System Usage Fetch", Icons.Filled.Settings, Icons.Outlined.Settings)

    object ScreenTimeDebug : Screen("screen_time_debug", "Usage Diagnostics", Icons.Filled.Settings, Icons.Outlined.Settings)

    object OverlayAppearance : Screen("overlay_appearance", "Overlay Appearance", Icons.Filled.Settings, Icons.Outlined.Settings)

    object SettingsCategory : Screen("settings_category/{category}", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String) = "settings_category/$category"
    }

    object LanguageSettings :
        Screen("language_settings", "Language", Icons.Filled.Translate, Icons.Outlined.Translate)

    object TranslationLanguages :
        Screen("translation_languages", "Translations", Icons.Filled.Translate, Icons.Outlined.Translate)

    object TranslationStrings :
        Screen("translation_strings/{locale}", "Strings", Icons.Filled.Translate, Icons.Outlined.Translate) {
        fun createRoute(locale: String) = "translation_strings/${android.net.Uri.encode(locale)}"
    }

    object Lockdown : Screen("lockdown", "Lockdown", Icons.Filled.Settings, Icons.Outlined.Settings)

    object TamperProtection :
        Screen("tamper_protection", "Tamper Protection", Icons.Filled.Settings, Icons.Outlined.Settings)

    object Pomodoro :
        Screen("pomodoro", "Pomodoro", Icons.Filled.Settings, Icons.Outlined.Settings)

    object PausePoint :
        Screen("pause_point", "Pause Point", Icons.Filled.Settings, Icons.Outlined.Settings)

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
