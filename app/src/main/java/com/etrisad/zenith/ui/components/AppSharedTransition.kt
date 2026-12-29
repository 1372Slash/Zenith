@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.etrisad.zenith.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavBackStackEntry
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import kotlin.math.hypot

data class AppClickTarget(
    val packageName: String,
    val appName: String,
    val sharedOrigin: String? = null,
    val streak: Int = 0
)

data class CategoryClickTarget(
    val categoryId: String,
    val sharedOrigin: String? = null
)

sealed interface ZenithSharedKey {
    enum class Slot {
        Container,
        Icon,
        Title,
        Description,
        Badge,
        Strip,
        Switch
    }

    data class App(
        val packageName: String,
        val origin: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class Category(
        val categoryId: String,
        val origin: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class PausePointTask(
        val taskType: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class SettingsCategory(
        val categoryId: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class RecapEntry(
        val origin: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class FeatureSwitch(
        val featureKey: String
    ) : ZenithSharedKey

    data class ProfileSection(
        val section: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class QuickActionTile(
        val actionId: String
    ) : ZenithSharedKey

    data class FeatureEntry(
        val featureId: String,
        val origin: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class UsageStatsEntry(
        val origin: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class SettingsSubScreen(
        val screenId: String,
        val origin: String,
        val slot: Slot
    ) : ZenithSharedKey

    data class TranslationLocale(
        val locale: String,
        val slot: Slot
    ) : ZenithSharedKey

    data object SearchBar : ZenithSharedKey
}

typealias AppSharedKey = ZenithSharedKey

sealed interface ActiveRouteTransition {
    val usesContainerOverlay: Boolean get() = false

    fun matches(key: ZenithSharedKey): Boolean = false

    data object None : ActiveRouteTransition

    data class App(val packageName: String, val origin: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.App && key.packageName == packageName && key.origin == origin
    }

    data class Category(val categoryId: String, val origin: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.Category && key.categoryId == categoryId && key.origin == origin
    }

    data object Level : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.ProfileSection && key.section == "level"
    }

    data object ProfileAvatar : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = false
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.ProfileSection && key.section == "avatar"
    }

    data object Achievements : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = false
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.ProfileSection && key.section == "achievements"
    }

    data class Recap(val origin: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.RecapEntry && key.origin == origin
    }

    data class PausePointTask(val taskType: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.PausePointTask && key.taskType == taskType
    }

    data class SettingsCategory(val categoryId: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.SettingsCategory && key.categoryId == categoryId
    }

    data class FeatureScreen(val featureId: String, val origin: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.FeatureEntry && key.featureId == featureId && key.origin == origin
    }

    data class UsageStats(val origin: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.UsageStatsEntry && key.origin == origin
    }

    data class SettingsSubScreen(val screenId: String, val origin: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.SettingsSubScreen && key.screenId == screenId && key.origin == origin
    }

    data class TranslationLocale(val locale: String) : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = true
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.TranslationLocale && key.locale == locale
    }

    data object SearchBar : ActiveRouteTransition {
        override val usesContainerOverlay: Boolean get() = false
        override fun matches(key: ZenithSharedKey): Boolean =
            key is ZenithSharedKey.SearchBar
    }
}

object AppSharedTransition {
    const val ANIMATE_PLACEHOLDER_SIZE = false

    const val ORIGIN_HOME = "home"
    const val ORIGIN_FOCUS = "focus"
    const val ORIGIN_USAGE_STATS = "usage_stats"
    const val ORIGIN_TOP_APPS = "home_top_apps"
    const val ORIGIN_USAGE_STATS_HOURLY = "usage_stats_hourly"
    const val ORIGIN_CATEGORY = "category_detail"
    const val ORIGIN_PROFILE = "profile"
    const val ORIGIN_HEATMAP = "heatmap"

    const val ORIGIN_HEADER_AVATAR = "header_avatar"
    const val ORIGIN_PROFILE_ACHIEVEMENTS = "profile_achievements"
    const val ORIGIN_HOME_RECAP = "home_recap"
    const val ORIGIN_PROFILE_RECAP = "profile_recap"
    const val ORIGIN_USAGE_STATS_DASHBOARD = "usage_stats_dashboard"
    const val ORIGIN_USAGE_STATS_INSIGHT = "usage_stats_insight"
    const val ORIGIN_APP_DETAIL_CATEGORY = "app_detail_category"

    const val ORIGIN_HOME_QUICK_ACTION = "home_quick_action"
    const val ORIGIN_SETTINGS_FEATURES = "settings_features"
    const val ORIGIN_SETTINGS_PROTECTION = "settings_protection"
    const val ORIGIN_SETTINGS_FOCUS_TRACKING = "settings_focus_tracking"
    const val ORIGIN_SETTINGS_NOTIFICATIONS = "settings_notifications"
    const val ORIGIN_HOME_TOP_APPS_LIST = "home_top_apps_list"
    const val ORIGIN_SETTINGS_APPEARANCE = "settings_appearance"
    const val ORIGIN_SETTINGS_ABOUT = "settings_about"
    const val ORIGIN_LANGUAGE_SETTINGS = "language_settings"
    const val ORIGIN_FLOATING_SEARCH_PILL = "floating_search_pill"

    const val DURATION_MILLIS = 380
    const val STAGGER_INTERVAL_MS = 65L

    const val Z_CONTAINER = 0.1f
    const val Z_CHROME = 0.8f
    const val Z_ICON = 1.5f
    const val Z_TITLE = 2.0f
    const val Z_HERO_CHROME = 2.5f

    private val animationDurationScaleState = mutableFloatStateOf(ZenithMotion.DEFAULT_DURATION_SCALE)

    val animationDurationScale: Float
        get() = animationDurationScaleState.floatValue

    fun setAnimationDurationScale(scale: Float) {
        val clamped = ZenithMotion.clampScale(scale)
        if (animationDurationScaleState.floatValue != clamped) {
            animationDurationScaleState.floatValue = clamped
        }
    }

    val staggerIntervalMs: Long
        get() = ZenithMotion.scaledDurationMillis(STAGGER_INTERVAL_MS, animationDurationScale)

    val BoundsSpring
        get() = ZenithMotion.defaultSpatial<Rect>(
            durationScale = animationDurationScale
        )

    val ContentFade
        get() = ZenithMotion.defaultEffects<Float>(
            durationScale = animationDurationScale
        )

    internal val boundsTransform = BoundsTransform { _, _ -> BoundsSpring }

    internal val searchBarBoundsTransform = BoundsTransform { _, _ ->
        ZenithMotion.defaultSpatial(
            durationScale = animationDurationScale,
            visibilityThreshold = Rect.VisibilityThreshold
        )
    }

    private const val QUICK_ACTION_RETURN_DURATION_MS = 420
    private const val QUICK_ACTION_RETURN_FADE_DURATION_MS = 160
    private const val QUICK_ACTION_RETURN_FADE_DELAY_MS = 240

    internal val quickActionBoundsTransform = BoundsTransform { initial, target ->
        val shrinking = target.width * target.height < initial.width * initial.height
        if (shrinking) {
            arcBoundsSpec(
                initial = initial,
                target = target,
                durationMillis = ZenithMotion.scaledDurationMillis(
                    QUICK_ACTION_RETURN_DURATION_MS,
                    animationDurationScale
                )
            )
        } else {
            BoundsSpring
        }
    }

    internal val quickActionReturnEnter: EnterTransition
        get() = fadeIn(
            animationSpec = tween(
                durationMillis = ZenithMotion.scaledDurationMillis(
                    QUICK_ACTION_RETURN_FADE_DURATION_MS,
                    animationDurationScale
                ),
                delayMillis = ZenithMotion.scaledDurationMillis(
                    QUICK_ACTION_RETURN_FADE_DELAY_MS,
                    animationDurationScale
                )
            )
        )

    internal val quickActionReturnExit: ExitTransition
        get() = fadeOut(
            animationSpec = tween(
                durationMillis = ZenithMotion.scaledDurationMillis(
                    QUICK_ACTION_RETURN_FADE_DURATION_MS,
                    animationDurationScale
                ),
                delayMillis = ZenithMotion.scaledDurationMillis(
                    QUICK_ACTION_RETURN_FADE_DELAY_MS,
                    animationDurationScale
                )
            )
        )

    internal val containerEnter: EnterTransition
        get() = fadeIn(
            animationSpec = ZenithMotion.defaultEffects(
                durationScale = animationDurationScale
            )
        )
    internal val containerExit: ExitTransition
        get() = fadeOut(
            animationSpec = ZenithMotion.fastEffects(
                durationScale = animationDurationScale
            )
        )

    internal val routeEnterFade: EnterTransition
        get() = fadeIn(
            animationSpec = ZenithMotion.slowEffects(
                durationScale = animationDurationScale
            )
        )

    internal val routeExitFade: ExitTransition
        get() = fadeOut(
            animationSpec = ZenithMotion.defaultEffects(
                durationScale = animationDurationScale
            )
        )

    private val activeRouteTransitionState = mutableStateOf<ActiveRouteTransition>(ActiveRouteTransition.None)

    val activeRouteTransition: ActiveRouteTransition
        get() = activeRouteTransitionState.value

    val isSharedRouteActive: Boolean
        get() = activeRouteTransitionState.value !is ActiveRouteTransition.None

    fun setActiveRouteTransition(transition: ActiveRouteTransition) {
        if (activeRouteTransitionState.value != transition) {
            activeRouteTransitionState.value = transition
        }
    }

    fun matchesActiveRouteTransition(key: ZenithSharedKey): Boolean =
        activeRouteTransitionState.value.matches(key)

    fun activeTransitionForEntry(entry: NavBackStackEntry?): ActiveRouteTransition {
        val route = entry?.destination?.route ?: return ActiveRouteTransition.None
        val args = entry.arguments
        return when {
            route.startsWith("app_detail") -> {
                val pkg = args?.getString("packageName").orEmpty()
                val origin = args?.getString("origin").orEmpty()
                if (pkg.isNotBlank() && origin.isNotBlank()) {
                    ActiveRouteTransition.App(packageName = pkg, origin = origin)
                } else {
                    ActiveRouteTransition.None
                }
            }
            route.startsWith("category_detail") -> {
                val cat = args?.getString("category").orEmpty()
                val origin = args?.getString("origin").orEmpty()
                if (cat.isNotBlank() && origin.isNotBlank()) {
                    ActiveRouteTransition.Category(categoryId = cat, origin = origin)
                } else {
                    ActiveRouteTransition.None
                }
            }
            route == Screen.Level.route -> ActiveRouteTransition.Level
            route.startsWith("profile") -> {
                val origin = args?.getString("origin").orEmpty()
                if (origin == ORIGIN_HEADER_AVATAR) ActiveRouteTransition.ProfileAvatar
                else ActiveRouteTransition.None
            }
            route.startsWith("achievements") -> {
                val origin = args?.getString("origin").orEmpty()
                if (origin == ORIGIN_PROFILE_ACHIEVEMENTS) ActiveRouteTransition.Achievements
                else ActiveRouteTransition.None
            }
            route.startsWith("recap") -> {
                val origin = args?.getString("origin").orEmpty()
                if (origin.isNotBlank()) ActiveRouteTransition.Recap(origin = origin)
                else ActiveRouteTransition.None
            }
            route.startsWith("pause_point_type") -> {
                val type = args?.getString("type").orEmpty()
                if (type.isNotBlank()) ActiveRouteTransition.PausePointTask(taskType = type)
                else ActiveRouteTransition.None
            }
            route.startsWith("settings_category") -> {
                val cat = args?.getString("category").orEmpty().lowercase()
                if (cat.isNotBlank()) ActiveRouteTransition.SettingsCategory(categoryId = cat)
                else ActiveRouteTransition.None
            }
            route.startsWith("usage_stats") -> {
                val origin = args?.getString("origin").orEmpty()
                if (origin.isNotBlank()) ActiveRouteTransition.UsageStats(origin = origin)
                else ActiveRouteTransition.None
            }
            route.startsWith("bedtime") ||
                route.startsWith("alarm") ||
                route.startsWith("pomodoro") ||
                route.startsWith("eye_care") ||
                route.startsWith("grace_period") ||
                route.startsWith("lockdown") ||
                route.startsWith("reels_shield") ||
                route.startsWith("redirect_shield") ||
                route.startsWith("pause_point?") ||
                route == "pause_point" ||
                route.startsWith("app_categories") ||
                route.startsWith("tamper_protection") -> {
                val origin = args?.getString("origin").orEmpty()
                val featureId = route.substringBefore("?")
                if (origin.isNotBlank()) ActiveRouteTransition.FeatureScreen(featureId = featureId, origin = origin)
                else ActiveRouteTransition.None
            }
            route.startsWith("language_settings") ||
                route.startsWith("translation_languages") ||
                route.startsWith("overlay_appearance") ||
                route.startsWith("liquid_glass_customizer") ||
                route.startsWith("hud_appearance") ||
                route.startsWith("gs_flex_customizer") -> {
                val origin = args?.getString("origin").orEmpty()
                val screenId = route.substringBefore("?")
                if (origin.isNotBlank()) ActiveRouteTransition.SettingsSubScreen(screenId = screenId, origin = origin)
                else ActiveRouteTransition.None
            }
            route.startsWith("translation_strings") -> {
                val locale = android.net.Uri.decode(args?.getString("locale").orEmpty())
                if (locale.isNotBlank()) ActiveRouteTransition.TranslationLocale(locale = locale)
                else ActiveRouteTransition.None
            }
            route.startsWith("search") -> {
                val origin = args?.getString("origin").orEmpty()
                if (origin == ORIGIN_FLOATING_SEARCH_PILL) ActiveRouteTransition.SearchBar
                else ActiveRouteTransition.None
            }
            else -> ActiveRouteTransition.None
        }
    }

    fun resolveActiveRouteTransition(
        enabled: Boolean,
        visibleEntries: List<NavBackStackEntry>,
        currentEntry: NavBackStackEntry?,
        previousEntry: NavBackStackEntry?
    ): ActiveRouteTransition {
        if (!enabled || visibleEntries.size < 2 || currentEntry == null) {
            return ActiveRouteTransition.None
        }
        val otherEntries = visibleEntries.filter { it.id != currentEntry.id }
        if (otherEntries.isEmpty()) return ActiveRouteTransition.None
        val ownerEntry = if (previousEntry != null && otherEntries.any { it.id == previousEntry.id }) {
            currentEntry
        } else {
            otherEntries.last()
        }
        return activeTransitionForEntry(ownerEntry)
    }

    fun isSharedRoute(route: String?): Boolean {
        if (route == null) return false
        return route.startsWith("app_detail") ||
            route == Screen.Level.route ||
            route.startsWith("profile") ||
            route.startsWith("achievements") ||
            route.startsWith("recap") ||
            route.startsWith("category_detail") ||
            route.startsWith("pause_point_type") ||
            route.startsWith("settings_category") ||
            route.startsWith("usage_stats") ||
            route.startsWith("bedtime") ||
            route.startsWith("alarm") ||
            route.startsWith("pomodoro") ||
            route.startsWith("eye_care") ||
            route.startsWith("grace_period") ||
            route.startsWith("lockdown") ||
            route.startsWith("reels_shield") ||
            route.startsWith("redirect_shield") ||
            route.startsWith("pause_point?") ||
            route == "pause_point" ||
            route.startsWith("app_categories") ||
            route.startsWith("tamper_protection") ||
            route.startsWith("language_settings") ||
            route.startsWith("translation_languages") ||
            route.startsWith("translation_strings") ||
            route.startsWith("overlay_appearance") ||
            route.startsWith("liquid_glass_customizer") ||
            route.startsWith("hud_appearance") ||
            route.startsWith("gs_flex_customizer") ||
            route.startsWith("search")
    }

    fun hasSharedSource(entry: NavBackStackEntry): Boolean =
        activeTransitionForEntry(entry) !is ActiveRouteTransition.None

    fun shouldUseSharedNavTransition(
        enabled: Boolean,
        entry: NavBackStackEntry
    ): Boolean {
        if (!enabled) return false
        return isSharedRoute(entry.destination.route) && hasSharedSource(entry)
    }
}

val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalSharedTransitionAnimationScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }
val LocalSharedTransitionsEnabled = staticCompositionLocalOf { true }

fun appIconSharedKey(packageName: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.App(packageName = packageName, origin = it, slot = ZenithSharedKey.Slot.Icon)
    }

fun appTitleSharedKey(packageName: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.App(packageName = packageName, origin = it, slot = ZenithSharedKey.Slot.Title)
    }

fun appContainerSharedKey(packageName: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.App(packageName = packageName, origin = it, slot = ZenithSharedKey.Slot.Container)
    }

fun levelCardSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "level", slot = ZenithSharedKey.Slot.Container)

fun levelBadgeSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "level", slot = ZenithSharedKey.Slot.Icon)

fun levelXpSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "level", slot = ZenithSharedKey.Slot.Title)

fun achievementsCardSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "achievements", slot = ZenithSharedKey.Slot.Container)

fun achievementsBadgeSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "achievements", slot = ZenithSharedKey.Slot.Icon)

fun achievementsTierStripSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "achievements", slot = ZenithSharedKey.Slot.Strip)

fun profileAvatarSharedKey(): ZenithSharedKey =
    ZenithSharedKey.ProfileSection(section = "avatar", slot = ZenithSharedKey.Slot.Icon)

fun recapEntryContainerSharedKey(origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.RecapEntry(origin = it, slot = ZenithSharedKey.Slot.Container)
    }

fun categoryContainerSharedKey(categoryId: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.Category(categoryId = categoryId, origin = it, slot = ZenithSharedKey.Slot.Container)
    }

fun categoryIconSharedKey(categoryId: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.Category(categoryId = categoryId, origin = it, slot = ZenithSharedKey.Slot.Icon)
    }

fun categoryTitleSharedKey(categoryId: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.Category(categoryId = categoryId, origin = it, slot = ZenithSharedKey.Slot.Title)
    }

fun pausePointContainerSharedKey(taskType: String): ZenithSharedKey =
    ZenithSharedKey.PausePointTask(taskType = taskType, slot = ZenithSharedKey.Slot.Container)

fun pausePointIconSharedKey(taskType: String): ZenithSharedKey =
    ZenithSharedKey.PausePointTask(taskType = taskType, slot = ZenithSharedKey.Slot.Icon)

fun pausePointTitleSharedKey(taskType: String): ZenithSharedKey =
    ZenithSharedKey.PausePointTask(taskType = taskType, slot = ZenithSharedKey.Slot.Title)

fun pausePointDescSharedKey(taskType: String): ZenithSharedKey =
    ZenithSharedKey.PausePointTask(taskType = taskType, slot = ZenithSharedKey.Slot.Description)

fun settingsCategoryContainerSharedKey(categoryId: String): ZenithSharedKey =
    ZenithSharedKey.SettingsCategory(categoryId = categoryId.lowercase(), slot = ZenithSharedKey.Slot.Container)

fun featureSwitchSharedKey(featureKey: String): ZenithSharedKey =
    ZenithSharedKey.FeatureSwitch(featureKey = featureKey)

fun quickActionTileSharedKey(actionId: String): ZenithSharedKey =
    ZenithSharedKey.QuickActionTile(actionId = actionId)

fun featureContainerSharedKey(featureId: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.FeatureEntry(featureId = featureId, origin = it, slot = ZenithSharedKey.Slot.Container)
    }

fun usageStatsContainerSharedKey(origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.UsageStatsEntry(origin = it, slot = ZenithSharedKey.Slot.Container)
    }

fun settingsSubScreenContainerSharedKey(screenId: String, origin: String?): ZenithSharedKey? =
    origin?.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.SettingsSubScreen(screenId = screenId, origin = it, slot = ZenithSharedKey.Slot.Container)
    }

fun translationLocaleContainerSharedKey(locale: String): ZenithSharedKey? =
    locale.takeIf { it.isNotBlank() }?.let {
        ZenithSharedKey.TranslationLocale(locale = it, slot = ZenithSharedKey.Slot.Container)
    }

fun searchBarSharedKey(origin: String?): ZenithSharedKey? =
    if (origin == AppSharedTransition.ORIGIN_FLOATING_SEARCH_PILL) ZenithSharedKey.SearchBar else null

fun floatingSearchPillSharedKey(): ZenithSharedKey = ZenithSharedKey.SearchBar

@Composable
fun Modifier.appSharedElement(
    key: ZenithSharedKey?,
    zIndexInOverlay: Float = 0f,
    animatePlaceholderSize: Boolean = AppSharedTransition.ANIMATE_PLACEHOLDER_SIZE,
    alwaysActive: Boolean = false,
    animatedVisibilityScopeOverride: AnimatedVisibilityScope? = null,
    clipShape: Shape? = null
): Modifier {
    if (!LocalSharedTransitionsEnabled.current || LocalReduceMotion.current || key == null) return this
    if (!alwaysActive && !AppSharedTransition.matchesActiveRouteTransition(key)) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = animatedVisibilityScopeOverride
        ?: LocalSharedTransitionAnimationScope.current
        ?: return this
    val base = this

    return with(sharedScope) {
        val csState = rememberSharedContentState(key = key)
        if (clipShape != null) {
            base.sharedElement(
                sharedContentState = csState,
                animatedVisibilityScope = animatedScope,
                boundsTransform = AppSharedTransition.boundsTransform,
                placeholderSize = placeholderSize(animatePlaceholderSize),
                zIndexInOverlay = zIndexInOverlay,
                clipInOverlayDuringTransition = OverlayClip(clipShape)
            )
        } else {
            base.sharedElement(
                sharedContentState = csState,
                animatedVisibilityScope = animatedScope,
                boundsTransform = AppSharedTransition.boundsTransform,
                placeholderSize = placeholderSize(animatePlaceholderSize),
                zIndexInOverlay = zIndexInOverlay
            )
        }
    }
}

@Composable
fun Modifier.appSharedBounds(
    key: ZenithSharedKey?,
    scaleToBounds: Boolean = false,
    zIndexInOverlay: Float = 0f,
    animatePlaceholderSize: Boolean = AppSharedTransition.ANIMATE_PLACEHOLDER_SIZE,
    enter: EnterTransition = AppSharedTransition.containerEnter,
    exit: ExitTransition = AppSharedTransition.containerExit,
    alwaysActive: Boolean = false,
    animatedVisibilityScopeOverride: AnimatedVisibilityScope? = null,
    clipShape: Shape? = null,
    boundsTransform: BoundsTransform = AppSharedTransition.boundsTransform
): Modifier {
    if (!LocalSharedTransitionsEnabled.current || LocalReduceMotion.current || key == null) return this
    if (!alwaysActive && !AppSharedTransition.matchesActiveRouteTransition(key)) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = animatedVisibilityScopeOverride
        ?: LocalSharedTransitionAnimationScope.current
        ?: return this
    val base = this

    return with(sharedScope) {
        val csState = rememberSharedContentState(key = key)
        val resizeMode = if (scaleToBounds) {
            SharedTransitionScope.ResizeMode.scaleToBounds()
        } else {
            SharedTransitionScope.ResizeMode.RemeasureToBounds
        }
        if (clipShape != null) {
            base.sharedBounds(
                sharedContentState = csState,
                animatedVisibilityScope = animatedScope,
                enter = enter,
                exit = exit,
                boundsTransform = boundsTransform,
                resizeMode = resizeMode,
                placeholderSize = placeholderSize(animatePlaceholderSize),
                zIndexInOverlay = zIndexInOverlay,
                clipInOverlayDuringTransition = OverlayClip(clipShape)
            )
        } else {
            base.sharedBounds(
                sharedContentState = csState,
                animatedVisibilityScope = animatedScope,
                enter = enter,
                exit = exit,
                boundsTransform = boundsTransform,
                resizeMode = resizeMode,
                placeholderSize = placeholderSize(animatePlaceholderSize),
                zIndexInOverlay = zIndexInOverlay
            )
        }
    }
}

@Composable
fun Modifier.sharedSkipToLookaheadSize(): Modifier {
    if (!LocalSharedTransitionsEnabled.current || LocalReduceMotion.current) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val base = this
    return with(sharedScope) {
        base.skipToLookaheadSize()
    }
}

@Composable
fun Modifier.renderInSharedChromeOverlay(
    zIndexInOverlay: Float = AppSharedTransition.Z_CHROME
): Modifier {
    if (!LocalSharedTransitionsEnabled.current || LocalReduceMotion.current) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val base = this
    return with(sharedScope) {
        base.renderInSharedTransitionScopeOverlay(
            zIndexInOverlay = zIndexInOverlay
        )
    }
}

@Composable
fun SharedScreenContainer(
    key: ZenithSharedKey?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(isExiting: Boolean) -> Unit
) {
    val animScope = LocalSharedTransitionAnimationScope.current
    val isExiting = animScope?.transition?.targetState == EnterExitState.PostExit
    val quickActionOrigin = when (key) {
        is ZenithSharedKey.FeatureEntry -> key.origin == AppSharedTransition.ORIGIN_HOME_QUICK_ACTION
        is ZenithSharedKey.UsageStatsEntry -> key.origin == AppSharedTransition.ORIGIN_HOME_QUICK_ACTION
        else -> false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(if (isExiting) -1f else 1f)
            .appSharedBounds(
                key = key,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                animatePlaceholderSize = false,
                enter = AppSharedTransition.containerEnter,
                exit = if (quickActionOrigin) {
                    AppSharedTransition.quickActionReturnExit
                } else {
                    AppSharedTransition.containerExit
                },
                boundsTransform = if (quickActionOrigin) {
                    AppSharedTransition.quickActionBoundsTransform
                } else {
                    AppSharedTransition.boundsTransform
                }
            )
            .background(MaterialTheme.colorScheme.background)
    ) {
        content(isExiting)
    }
}

private fun arcBoundsSpec(
    initial: Rect,
    target: Rect,
    durationMillis: Int
): FiniteAnimationSpec<Rect> {
    val distance = hypot(
        target.center.x - initial.center.x,
        target.center.y - initial.center.y
    )
    val arcHeight = (distance * 0.24f).coerceAtMost(
        maxOf(initial.height, target.height) * 0.30f
    )
    val easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
    val samples = (durationMillis / 8).coerceIn(2, 32)
    return keyframes {
        this.durationMillis = durationMillis
        for (index in 0..samples) {
            val t = index / samples.toFloat()
            val progress = easing.transform(t)
            val yOffset = -arcHeight * 4f * progress * (1f - progress)
            val left = initial.left + (target.left - initial.left) * progress
            val top = initial.top + (target.top - initial.top) * progress + yOffset
            val right = initial.right + (target.right - initial.right) * progress
            val bottom = initial.bottom + (target.bottom - initial.bottom) * progress + yOffset
            Rect(left, top, right, bottom) at (t * durationMillis).toInt()
        }
    }
}

private fun placeholderSize(animated: Boolean): SharedTransitionScope.PlaceholderSize =
    if (animated) {
        SharedTransitionScope.PlaceholderSize.AnimatedSize
    } else {
        SharedTransitionScope.PlaceholderSize.ContentSize
    }

@Composable
fun StaggeredItem(
    index: Int,
    staggerStage: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val isRevealed = reduceMotion || staggerStage > index
    val alpha by animateFloatAsState(
        targetValue = if (isRevealed) 1f else 0f,
        animationSpec = ZenithMotion.defaultEffects(
            durationScale = durationScale
        ),
        label = "StaggerAlpha_$index"
    )
    val translateY by animateDpAsState(
        targetValue = if (isRevealed) 0.dp else 18.dp,
        animationSpec = ZenithMotion.defaultSpatial(
            durationScale = durationScale
        ),
        label = "StaggerTranslate_$index"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = if (reduceMotion) 1f else alpha
                this.translationY = if (reduceMotion) 0f else translateY.toPx()
            },
        content = content
    )
}
