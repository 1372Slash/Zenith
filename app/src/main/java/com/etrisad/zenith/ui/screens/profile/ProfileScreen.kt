package com.etrisad.zenith.ui.screens.profile

import com.etrisad.zenith.ui.screens.recap.ExportRatioBottomSheet
import com.etrisad.zenith.ui.screens.recap.exportColorScheme
import androidx.compose.ui.graphics.luminance
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import com.etrisad.zenith.ui.onboarding.LocalOnboardingScroll
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.LongTermSection
import com.etrisad.zenith.ui.components.StreakCard
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.ZenithSharedKey
import com.etrisad.zenith.ui.components.achievementsTierStripSharedKey
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appSharedElement
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.levelCardSharedKey
import com.etrisad.zenith.ui.components.levelBadgeSharedKey
import com.etrisad.zenith.ui.components.levelXpSharedKey
import com.etrisad.zenith.ui.components.profileAvatarSharedKey
import com.etrisad.zenith.ui.components.recapEntryContainerSharedKey
import com.etrisad.zenith.ui.components.StaggeredItem
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.components.focus.SettingsToggle
import com.etrisad.zenith.ui.components.focus.appIconShape
import com.etrisad.zenith.ui.screens.home.GroupedCard
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.graphics.shapes.toPath
import java.io.File
import kotlin.math.sqrt
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
private suspend fun deleteProfileImage(context: Context, prefix: String) =
    withContext(Dispatchers.IO) {
        try {
            File(context.filesDir, "profile").listFiles()?.forEach { file ->
                if (file.name.startsWith("${prefix}_") || file.name == "$prefix.jpg") {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

private suspend fun persistPickedImage(
    context: Context,
    uri: Uri,
    prefix: String
): String? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val dir = File(context.filesDir, "profile").apply { mkdirs() }
            val out = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            out.outputStream().use { output -> input.copyTo(output) }
            dir.listFiles()?.forEach { file ->
                val stale = file.absolutePath != out.absolutePath &&
                    (file.name.startsWith("${prefix}_") || file.name == "$prefix.jpg")
                if (stale) file.delete()
            }
            out.absolutePath
        }
    } catch (_: Exception) {
        null
    }
}

private const val MAX_PROFILE_NAME_LENGTH = 20
private const val MAX_PROFILE_BIO_LENGTH = 120

private const val PROFILE_SUN_ROTATION_ENABLED = true
private const val PROFILE_SUN_ROTATION_MILLIS = 48_000
private const val PROFILE_SUN_SCALE = 1.45f
private const val PROFILE_SUN_VALLEY_RATIO = 0.4f
private const val PROFILE_HERO_CONTENT_RISE = 0.64f
private val ProfileHeroHeaderHeight = 64.dp
private val ProfileHeroSunTopOffset = 136.dp
private val ProfileHeroContentPadding = 24.dp
private val ProfileHeroContentGap = 12.dp
private val ProfileHeroBottomRoom = 16.dp

private val StatsGroupTopShape = RoundedCornerShape(
    topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp
)
private val StatsGroupMiddleShape = RoundedCornerShape(8.dp)
private val StatsGroupBottomShape = RoundedCornerShape(
    topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    profileViewModel: ProfileViewModel,
    homeViewModel: HomeViewModel,
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null,
    onAppClick: (AppClickTarget) -> Unit,
    onSeeAllAchievements: () -> Unit = {},
    onOpenLevel: () -> Unit = {},
    onOpenGuidedPathHub: () -> Unit = {},
    onOpenRecap: () -> Unit = {}
) {
    val state by profileViewModel.uiState.collectAsState()
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(
        initial = UserPreferences()
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareColors = MaterialTheme.colorScheme
    val shareTypography = MaterialTheme.typography
    val shareShapes = MaterialTheme.shapes

    LaunchedEffect(preferences.recapDurationUseDaysHours) {
        com.etrisad.zenith.ui.screens.recap.recapDurationUseDaysHours = preferences.recapDurationUseDaysHours
    }

    val hostLifecycleOwner = LocalActivity.current as? LifecycleOwner
    val hostLifecycleFlow = remember(hostLifecycleOwner) {
        hostLifecycleOwner?.lifecycle?.currentStateFlow ?: MutableStateFlow(Lifecycle.State.STARTED)
    }
    val hostState by hostLifecycleFlow.collectAsState()
    val isForeground = hostState.isAtLeast(Lifecycle.State.STARTED)

    var showNameDialog by remember { mutableStateOf(false) }
    var showBioDialog by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var showExportRatioSheet by remember { mutableStateOf(false) }
    var profileHeatmap by remember { mutableStateOf(emptyList<com.etrisad.zenith.ui.screens.recap.ShareHeatmapDay>()) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var selectedAchId by remember { mutableStateOf<String?>(null) }
    var installedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingLifetimeRemoval by remember { mutableStateOf<LifetimeApp?>(null) }
    LaunchedEffect(Unit) {
        profileViewModel.refresh()
        profileHeatmap = com.etrisad.zenith.ui.screens.recap.loadTrailingYearHeatmap(context)
        installedPackages = withContext(Dispatchers.IO) {
            com.etrisad.zenith.util.InstalledAppsCache.getInstalledPackageNames(context)
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = persistPickedImage(context, uri, "avatar")
                if (path != null) {
                    preferencesRepository.setUserAvatarUri(path)
                } else {
                    Toast.makeText(context, "Could not save photo", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val bannerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = persistPickedImage(context, uri, "banner")
                if (path != null) {
                    preferencesRepository.setUserBannerUri(path)
                } else {
                    Toast.makeText(context, "Could not save banner", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val explorer = remember(state.achievements) {
        state.achievements.filter { it.def.category == AchievementCategory.EXPLORER }
    }
    val accumulation = remember(state.achievements) {
        state.achievements.filter { it.def.category == AchievementCategory.ACCUMULATION }
    }
    val symbolCounts = remember(state.achievements) {
        countTierSymbols(state.achievements)
    }

    val guideListState = rememberLazyListState()
    val guideScrollHub = LocalOnboardingScroll.current
    val guideTopOffsetPx = with(LocalDensity.current) {
        (innerPadding.calculateTopPadding() + 24.dp).roundToPx()
    }

    var hasStaggered by rememberSaveable { mutableStateOf(false) }
    var staggerStage by rememberSaveable { mutableIntStateOf(0) }

    val equippedHeroShapeDef = remember(preferences.userHeroShape, state.level) {
        HERO_SHAPES.find { it.id == preferences.userHeroShape }
            ?.takeIf { it.requiredLevel <= state.level } ?: HERO_SHAPES.first()
    }
    val heroShape = equippedHeroShapeDef.resolveShape()

    LaunchedEffect(guideListState.isScrollInProgress) {
        if (guideListState.isScrollInProgress) {
            staggerStage = 6
        }
    }

    LaunchedEffect(Unit) {
        if (hasStaggered) {
            staggerStage = 6
            return@LaunchedEffect
        }
        hasStaggered = true
        staggerStage = 1
        for (i in 2..6) {
            delay(AppSharedTransition.STAGGER_INTERVAL_MS)
            if (staggerStage < i) {
                staggerStage = i
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(guideScrollHub) {
        guideScrollHub.register("profile.identity") { guideListState.animateScrollToItem(0) }
        guideScrollHub.register("profile.xp") { guideListState.animateScrollToItem(1) }
        guideScrollHub.register("profile.achievements") {
            guideListState.animateScrollToItem(4, scrollOffset = -guideTopOffsetPx)
        }
        onDispose {
            guideScrollHub.unregister("profile.identity")
            guideScrollHub.unregister("profile.xp")
            guideScrollHub.unregister("profile.achievements")
        }
    }

    val animScope = LocalSharedTransitionAnimationScope.current
    val isExiting = animScope?.transition?.targetState == EnterExitState.PostExit

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (isExiting) -1f else 1f)
            .background(MaterialTheme.colorScheme.background)
    ) {
    LazyColumn(
        state = guideListState,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !isExiting,
        contentPadding = PaddingValues(
            top = 0.dp,
            bottom = innerPadding.calculateBottomPadding() + 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "identity") {
            val equippedTitle = remember(preferences.userTitle, state.level) {
                LEVEL_TITLES.find { it.id == preferences.userTitle }
                    ?.takeIf { it.requiredLevel <= state.level }
            }
            val equippedBorder = remember(preferences.userAvatarBorder, state.level) {
                AVATAR_BORDERS.find { it.id == preferences.userAvatarBorder }
                    ?.takeIf { it.requiredLevel <= state.level }
            }
            val equippedShapeDef = remember(preferences.userProfileShape, state.level) {
                PROFILE_SHAPES.find { it.id == preferences.userProfileShape }
                    ?.takeIf { it.requiredLevel <= state.level } ?: PROFILE_SHAPES.first()
            }
            val equippedShape = equippedShapeDef.shapeResolver()
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.onboardingAnchor("profile.identity")
            ) {
                Column {
                    val avatarSharedKey = remember(sharedOrigin) {
                        if (sharedOrigin == AppSharedTransition.ORIGIN_HEADER_AVATAR) {
                            profileAvatarSharedKey()
                        } else {
                            null
                        }
                    }
                    ProfileHero(
                        userName = preferences.userName,
                        userBio = preferences.userBio,
                        avatarUri = preferences.userAvatarUri,
                        bannerUri = preferences.userBannerUri,
                        level = state.level,
                        equippedTitle = equippedTitle?.name ?: "",
                        equippedBorder = equippedBorder,
                        equippedShape = equippedShape,
                        heroShape = heroShape,
                        isEditing = isEditing,
                        rotationEnabled = PROFILE_SUN_ROTATION_ENABLED && isForeground,
                        avatarSharedKey = avatarSharedKey,
                        onEditName = { showNameDialog = true },
                        onEditBio = { showBioDialog = true },
                        onAvatarClick = { avatarPicker.launch("image/*") },
                        onBannerClick = { bannerPicker.launch("image/*") },
                        onDeleteAvatar = {
                            scope.launch {
                                deleteProfileImage(context, "avatar")
                                preferencesRepository.setUserAvatarUri("")
                            }
                        },
                        onDeleteBanner = {
                            scope.launch {
                                deleteProfileImage(context, "banner")
                                preferencesRepository.setUserBannerUri("")
                            }
                        }
                    )
                    AnimatedVisibility(
                        visible = isEditing,
                        enter = expandVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ),
                        exit = shrinkVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) + fadeOut(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 4.dp
                            )
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                SettingsToggle(
                                    title = "Show banner on Home",
                                    description = "Use your profile banner in the Daily Screen Time card",
                                    checked = preferences.profileBannerOnHome,
                                    onCheckedChange = {
                                        scope.launch {
                                            preferencesRepository.setProfileBannerOnHome(it)
                                        }
                                    },
                                    icon = ZenithIcons.Image,
                                    shape = RoundedCornerShape(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "xp") {
            StaggeredItem(
                index = 0,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                val unlockedBadges = remember(state.achievements) {
                    state.achievements.count { it.earnedTier != null }
                }
                Column(modifier = Modifier.onboardingAnchor("profile.xp")) {
                    PreferenceCategory(title = "Progress")
                    XpCard(
                        level = state.level,
                        levelProgress = state.levelProgress,
                        xpTotal = state.xpTotal,
                        unlockedBadges = unlockedBadges,
                        totalBadges = state.achievements.size,
                        onClick = onOpenLevel
                    )
                }
            }
        }

        item(key = "stats_group") {
            StaggeredItem(
                index = 1,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column {
                    PreferenceCategory(title = "Statistics")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LifetimeTopAppsCard(
                            topApps = state.topApps,
                            lifetimeTotal = state.lifetimeTotal,
                            lifetimeAppCount = state.lifetimeAppCount,
                            isLoading = state.isLoading,
                            formatDuration = homeViewModel::formatLongDuration,
                            onAppClick = onAppClick,
                            isEditing = isEditing,
                            installedPackages = installedPackages,
                            onRemoveApp = { pendingLifetimeRemoval = it },
                            shape = StatsGroupTopShape
                        )
                        ProfileHeatmapCard(
                            homeViewModel = homeViewModel,
                            onAppClick = onAppClick,
                            shape = StatsGroupMiddleShape
                        )
                        StreakCard(
                            currentStreak = state.streakCurrent,
                            bestStreak = state.streakBest,
                            expressiveColors = preferences.expressiveColors,
                            shape = StatsGroupMiddleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        RecapEntryRow(
                            onClick = onOpenRecap,
                            shape = StatsGroupBottomShape
                        )
                    }
                }
            }
        }
        item(key = "guided_path_card") {
            StaggeredItem(
                index = 2,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Card(
                    onClick = onOpenGuidedPathHub,
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Guided Path Hub",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Explore chapters, review badges & mastery",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ZenithIcon(
                            symbol = ZenithIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item(key = "achievements_section") {
            StaggeredItem(
                index = 3,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.onboardingAnchor("profile.achievements")) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = "Achievements",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onSeeAllAchievements,
                            modifier = Modifier.size(32.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.ChevronRight,
                                contentDescription = "See all achievements",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val tierStripKey = remember { achievementsTierStripSharedKey() }
                        TierCountStrip(
                            counts = symbolCounts,
                            modifier = Modifier.appSharedBounds(
                                key = tierStripKey,
                                zIndexInOverlay = AppSharedTransition.Z_ICON,
                                clipShape = RoundedCornerShape(20.dp)
                            )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                        ) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(explorer, key = { _, s -> "ach-${s.def.id}" }) { index, ach ->
                                    AchievementSquareCard(
                                        achievement = ach,
                                        index = index,
                                        total = explorer.size,
                                        onClick = { selectedAchId = ach.def.id }
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                        ) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(accumulation, key = { _, s -> "ach-${s.def.id}" }) { index, ach ->
                                    AchievementSquareCard(
                                        achievement = ach,
                                        index = index,
                                        total = accumulation.size,
                                        onClick = { selectedAchId = ach.def.id }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "share") {
            StaggeredItem(
                index = 4,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                val shareColors = MaterialTheme.colorScheme
                val shareTypography = MaterialTheme.typography
                val shareShapes = MaterialTheme.shapes
                ZenithButton(
                    onClick = {
                        showExportRatioSheet = true
                    },
                    text = if (isSharing) "Rendering card..." else "Share Your Profile",
                    icon = ZenithIcons.Share,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true,
                    enabled = !isSharing
                )
                if (isSharing) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }

    FloatingActionButton(
        onClick = { isEditing = !isEditing },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = innerPadding.calculateBottomPadding() + 16.dp),
        containerColor = if (isEditing) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.primary
    ) {
        ZenithIcon(
            symbol = if (isEditing) ZenithIcons.Close else ZenithIcons.Edit,
            contentDescription = if (isEditing) "Done editing" else "Edit profile"
        )
    }

    }

    pendingLifetimeRemoval?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingLifetimeRemoval = null },
            title = { Text("Remove from lifetime stats?") },
            text = {
                Text(
                    "\"${app.appName}\" is no longer installed on this device. Removing it deletes its lifetime usage history and frees the slot for the next app."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        profileViewModel.removeLifetimeApp(app.packageName)
                        pendingLifetimeRemoval = null
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLifetimeRemoval = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNameDialog) {
        var draft by remember(preferences.userName) {
            mutableStateOf(preferences.userName.take(MAX_PROFILE_NAME_LENGTH))
        }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Display name") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_PROFILE_NAME_LENGTH) },
                    singleLine = true,
                    placeholder = { Text("How should we call you?") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferencesRepository.setUserName(draft.trim().ifBlank { "User" }) }
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBioDialog) {
        var draft by remember(preferences.userBio) {
            mutableStateOf(preferences.userBio.take(MAX_PROFILE_BIO_LENGTH))
        }
        AlertDialog(
            onDismissRequest = { showBioDialog = false },
            title = { Text("Bio") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_PROFILE_BIO_LENGTH) },
                    placeholder = { Text("A line about you (optional)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferencesRepository.setUserBio(draft.trim()) }
                    showBioDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBioDialog = false }) { Text("Cancel") }
            }
        )
    }

    selectedAchId?.let { id ->
        state.achievements.find { it.def.id == id }?.let { ach ->
            AchievementDetailSheet(
                achievement = ach,
                onDismiss = { selectedAchId = null },
                onOpenGuidedPathHub = { onOpenGuidedPathHub(); selectedAchId = null }
            )
        }
    }

    if (showExportRatioSheet) {
        ExportRatioBottomSheet(
            title = "Share Profile Card",
            onDismiss = { showExportRatioSheet = false },
            hasBanner = preferences.userBannerUri.isNotBlank(),
            hasBackgroundShape = true,
            cardWidthDp = 600f,
            preview = { isYt, showBg, showDecor, useBanner ->
                val screenDensity = androidx.compose.ui.platform.LocalDensity.current
                var colors by remember(useBanner) { mutableStateOf(shareColors) }
                LaunchedEffect(useBanner) {
                    colors = com.etrisad.zenith.ui.screens.recap.exportColorScheme(
                        bannerUri = preferences.userBannerUri,
                        isDark = shareColors.background.luminance() < 0.5f,
                        useBannerColors = useBanner && preferences.userBannerUri.isNotBlank(),
                        fallback = shareColors
                    )
                }
                val contentScale = if (isYt) com.etrisad.zenith.ui.screens.profile.ProfileShareStoryContentScale else 1f
                val bannerTintAlpha = if (isYt) 0.45f else 0.4f
                val canvasHeightPx = if (isYt) (com.etrisad.zenith.ui.screens.profile.ProfileShareWidthPx * 16f / 9f).toInt() else (com.etrisad.zenith.ui.screens.profile.ProfileShareWidthPx * 1290f / 600f).toInt()
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                    val scale = minOf(
                        with(screenDensity) { maxWidth.toPx() } / com.etrisad.zenith.ui.screens.profile.ProfileShareWidthPx,
                        with(screenDensity) { maxHeight.toPx() } / canvasHeightPx
                    )
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        // Density override outside requiredSize for both story & classic (layout matches export)
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                                com.etrisad.zenith.ui.screens.profile.ProfileShareWidthPx / com.etrisad.zenith.ui.screens.profile.ProfileShareWidthDp,
                                fontScale = 1f
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .requiredSize(
                                        com.etrisad.zenith.ui.screens.profile.ProfileShareWidthDp.dp,
                                        (com.etrisad.zenith.ui.screens.profile.ProfileShareWidthDp * (canvasHeightPx.toFloat() / com.etrisad.zenith.ui.screens.profile.ProfileShareWidthPx)).dp
                                    )
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin.Center
                                    }
                            ) {
                                androidx.compose.material3.MaterialTheme(colorScheme = colors, typography = shareTypography, shapes = shareShapes) {
                                    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                                    androidx.compose.runtime.CompositionLocalProvider(
                                        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                                            baseDensity.density * contentScale,
                                            fontScale = 1.4f
                                        )
                                    ) {
                                        com.etrisad.zenith.ui.screens.profile.ProfileShareCard(
                                            userName = preferences.userName.ifBlank { "User" },
                                            userTitle = com.etrisad.zenith.ui.screens.profile.LEVEL_TITLES.find { it.id == preferences.userTitle }
                                                ?.takeIf { it.requiredLevel <= state.level }?.name ?: "",
                                            userBio = preferences.userBio,
                                            level = state.level,
                                            xpTotal = state.xpTotal,
                                            streakBest = state.streakBest,
                                            topApps = state.topApps,
                                            achievements = state.achievements,
                                            heatmap = profileHeatmap,
                                            avatarUri = preferences.userAvatarUri,
                                            bannerUri = preferences.userBannerUri,
                                            profileShapeId = preferences.userProfileShape,
                                            avatarBorderId = preferences.userAvatarBorder,
                                            heroShapeId = preferences.userHeroShape,
                                            showBackgroundShape = showBg,
                                            showDecorShapes = showDecor,
                                            contentScale = contentScale,
                                            bannerTintAlpha = bannerTintAlpha
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            onExport = { options ->
                showExportRatioSheet = false
                scope.launch {
                    isSharing = true
                    val exportColors = exportColorScheme(
                        bannerUri = preferences.userBannerUri,
                        isDark = shareColors.background.luminance() < 0.5f,
                        useBannerColors = options.useBannerColors,
                        fallback = shareColors
                    )
                    val ok = shareProfileImage(
                        context = context,
                        colors = exportColors,
                        typography = shareTypography,
                        shapes = shareShapes,
                        userName = preferences.userName.ifBlank { "User" },
                        level = state.level,
                        xpTotal = state.xpTotal,
                        userTitle = LEVEL_TITLES.find { it.id == preferences.userTitle }
                            ?.takeIf { it.requiredLevel <= state.level }?.name ?: "",
                        userBio = preferences.userBio,
                        streakBest = state.streakBest,
                        topApps = state.topApps,
                        achievements = state.achievements,
                        avatarUri = preferences.userAvatarUri,
                        bannerUri = preferences.userBannerUri,
                        profileShapeId = preferences.userProfileShape,
                        avatarBorderId = preferences.userAvatarBorder,
                        heroShapeId = preferences.userHeroShape,
                        showBackgroundShape = options.showBackgroundShape,
                        showDecorShapes = options.showDecorShapes,
                        isYouTubeMusicRatio = options.isYouTubeMusicRatio
                    )
                    isSharing = false
                    if (!ok) {
                        Toast.makeText(context, "Could not share profile", Toast.LENGTH_SHORT).show()
                    } else {
                        preferencesRepository.setUserSharedProfile(true)
                    }
                }
            }
        )
    }

}

@Composable
fun AchievementUnlockBanner(
    unlock: PendingUnlock,
    state: AchievementState?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val bannerShape = RoundedCornerShape(28.dp)
    Card(
        onClick = onOpen,
        shape = bannerShape,
        colors = CardDefaults.cardColors(
            containerColor = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (liquidGlassEnabled) 0.dp else 2.dp),
        modifier = modifier.then(
            if (liquidGlassEnabled) {
                Modifier.zenithLiquidGlass(
                    shape = { bannerShape },
                    refractionHeight = 16.dp,
                    refractionAmount = 24.dp
                )
            } else {
                Modifier
            }
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = state?.def?.icon ?: unlock.fallbackIcon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Achievement unlocked",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = state?.def?.let { tierDisplayName(it, unlock.tierLevel) }
                        ?: "New badge",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                TierSymbolsRow(
                    level = unlock.tierLevel,
                    iconSize = 12.dp,
                    tint = MaterialTheme.colorScheme.tertiary,
                    popLast = true
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun PendingUnlock.fallbackIcon() = ZenithIcons.EmojiEvents

@Composable
private fun RecapEntryRow(
    onClick: () -> Unit,
    shape: Shape = StatsGroupBottomShape
) {
    val recapKey = remember {
        recapEntryContainerSharedKey(AppSharedTransition.ORIGIN_PROFILE_RECAP)
    }
    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .appSharedBounds(
                key = recapKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                clipShape = shape
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    ZenithIcons.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Recap", fontWeight = FontWeight.Bold)
                Text(
                    "Your month and year, told as a story",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ZenithIcon(
                ZenithIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DefaultAvatarIcon() {
    ZenithIcon(
        symbol = ZenithIcons.Person,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.size(44.dp)
    )
}

@Composable
private fun EditRevealButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    containerColor: Color,
    content: @Composable () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "EditAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.6f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "EditScale"
    )
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            enabled = visible,
            shape = CircleShape,
            color = containerColor,
            modifier = buttonModifier
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProfileHero(
    userName: String,
    userBio: String,
    avatarUri: String,
    bannerUri: String,
    level: Int,
    equippedTitle: String,
    equippedBorder: AvatarBorder?,
    equippedShape: Shape = CircleShape,
    heroShape: Shape,
    isEditing: Boolean,
    rotationEnabled: Boolean,
    avatarSharedKey: ZenithSharedKey? = null,
    onEditName: () -> Unit,
    onEditBio: () -> Unit,
    onAvatarClick: () -> Unit,
    onBannerClick: () -> Unit,
    onDeleteAvatar: () -> Unit,
    onDeleteBanner: () -> Unit
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val sunTop = statusBarTop + ProfileHeroSunTopOffset

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val sunSize = maxWidth * PROFILE_SUN_SCALE
        val contentHalfWidth = (maxWidth / 2f) - ProfileHeroContentPadding
        val valleyRadius = sunSize * PROFILE_SUN_VALLEY_RATIO
        val arcDrop = sqrt(
            (valleyRadius.value * valleyRadius.value -
                contentHalfWidth.value * contentHalfWidth.value).coerceAtLeast(0f)
        )
        val contentTop =
            (sunTop + (sunSize / 2f - arcDrop.dp + ProfileHeroContentGap) * PROFILE_HERO_CONTENT_RISE - 26.dp).coerceAtLeast(0.dp)
        val bannerHeight = sunTop + sunSize / 2f

        val sunAngle = rememberInfiniteTransition(label = "profileSunRotation").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = PROFILE_SUN_ROTATION_MILLIS,
                    easing = LinearEasing
                )
            ),
            label = "profileSunAngle"
        )
        val rotation = if (rotationEnabled) sunAngle.value else 0f

        val animScope = LocalSharedTransitionAnimationScope.current
        val bannerRevealModifier = if (avatarSharedKey != null && animScope != null) {
            with(animScope) {
                Modifier.animateEnterExit(
                    enter = fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
                            initialOffsetY = { -it / 6 }
                        ),
                    exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        slideOutVertically(
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                            targetOffsetY = { -it / 8 }
                        )
                )
            }
        } else {
            Modifier
        }
        val identityTextRevealModifier = if (avatarSharedKey != null && animScope != null) {
            with(animScope) {
                Modifier.animateEnterExit(
                    enter = fadeIn(tween(280, delayMillis = 50, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
                            initialOffsetY = { it / 3 }
                        ),
                    exit = fadeOut(tween(140, easing = FastOutSlowInEasing))
                )
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight)
                .then(bannerRevealModifier)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
        ) {
            if (bannerUri.isNotEmpty()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(bannerUri)
                        .memoryCacheKey("profile_banner_$bannerUri")
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { },
                    error = { }
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        start = 8.dp,
                        end = 12.dp,
                        top = statusBarTop + ProfileHeroHeaderHeight + 4.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditRevealButton(
                    visible = isEditing && bannerUri.isNotEmpty(),
                    onClick = onDeleteBanner,
                    buttonModifier = Modifier.size(44.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Delete,
                        contentDescription = "Remove banner",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                EditRevealButton(
                    visible = isEditing,
                    onClick = onBannerClick,
                    buttonModifier = Modifier.size(44.dp),
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Image,
                        contentDescription = "Change banner",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = sunTop)
                    .requiredSize(sunSize)
                    .graphicsLayer { rotationZ = rotation }
                    .background(backgroundColor, heroShape)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ProfileHeroContentPadding,
                    end = ProfileHeroContentPadding,
                    top = contentTop,
                    bottom = ProfileHeroBottomRoom
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                var imgError by remember(avatarUri) { mutableStateOf(false) }
                val showPhotoAvatar = avatarUri.isNotEmpty() && !imgError
                val avatarSharedModifier = if (showPhotoAvatar) {
                    Modifier.appSharedElement(
                        key = avatarSharedKey,
                        zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                        alwaysActive = true,
                        clipShape = equippedShape
                    )
                } else {
                    Modifier.appSharedBounds(
                        key = avatarSharedKey,
                        scaleToBounds = true,
                        zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
                        alwaysActive = true,
                        clipShape = equippedShape
                    )
                }
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .then(avatarSharedModifier)
                        .then(
                            if (equippedBorder != null) {
                                Modifier
                                    .avatarRing(
                                        equippedBorder, 4.dp,
                                        SolidColor(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                        ),
                                        shape = equippedShape
                                    )
                                    .padding(4.dp)
                            } else {
                                Modifier
                                    .border(
                                        2.dp,
                                        SolidColor(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                        ),
                                        equippedShape
                                    )
                                    .padding(2.dp)
                            }
                        )
                        .clip(equippedShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (!showPhotoAvatar) {
                        DefaultAvatarIcon()
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(avatarUri)
                                .memoryCacheKey("profile_avatar_$avatarUri")
                                .crossfade(false)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onError = { imgError = true },
                            modifier = Modifier.fillMaxSize().clip(equippedShape)
                        )
                    }
                }
                EditRevealButton(
                    visible = isEditing,
                    onClick = onAvatarClick,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    buttonModifier = Modifier.size(32.dp),
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Edit,
                        contentDescription = "Change photo",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                EditRevealButton(
                    visible = isEditing && avatarUri.isNotEmpty(),
                    onClick = onDeleteAvatar,
                    modifier = Modifier.align(Alignment.TopEnd),
                    buttonModifier = Modifier.size(28.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Delete,
                        contentDescription = "Remove photo",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = identityTextRevealModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = userName.ifBlank { "User" },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                AnimatedVisibility(
                    visible = isEditing,
                    enter = fadeIn(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + expandHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ),
                    exit = fadeOut(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + shrinkHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    EditRevealButton(
                        visible = true,
                        onClick = onEditName,
                        buttonModifier = Modifier.size(36.dp),
                        containerColor = Color.Transparent
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Edit,
                            contentDescription = "Edit name",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                ) {
                    Text(
                        text = "Level $level",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                if (equippedTitle.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                        contentColor = MaterialTheme.colorScheme.tertiary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = equippedTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = userBio.ifBlank { "Add a bio..." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (userBio.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isEditing) 24.dp else 0.dp)
                )
                EditRevealButton(
                    visible = isEditing,
                    onClick = onEditBio,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    buttonModifier = Modifier.size(36.dp),
                    containerColor = Color.Transparent
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Edit,
                        contentDescription = "Edit bio",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LifetimeTopAppsCard(
    topApps: List<LifetimeApp>,
    lifetimeTotal: Long,
    lifetimeAppCount: Int,
    isLoading: Boolean,
    formatDuration: (Long) -> String,
    onAppClick: (AppClickTarget) -> Unit,
    isEditing: Boolean = false,
    installedPackages: Set<String> = emptySet(),
    onRemoveApp: (LifetimeApp) -> Unit = {},
    shape: Shape = RoundedCornerShape(24.dp)
) {
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Most Used - Lifetime",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (lifetimeAppCount > 0) {
                    "$lifetimeAppCount apps - ${formatDuration(lifetimeTotal)} total"
                } else {
                    "Cumulative totals build up as you use your phone"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (topApps.isEmpty()) {
                if (!isLoading) {
                    Text(
                        text = "No lifetime data yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LifetimePodium(
                    topApps = topApps,
                    formatDuration = formatDuration,
                    onAppClick = onAppClick,
                    isEditing = isEditing,
                    installedPackages = installedPackages,
                    onRemoveApp = onRemoveApp
                )
            }
        }
    }
}

@Composable
private fun LifetimePodium(
    topApps: List<LifetimeApp>,
    formatDuration: (Long) -> String,
    onAppClick: (AppClickTarget) -> Unit,
    isEditing: Boolean = false,
    installedPackages: Set<String> = emptySet(),
    onRemoveApp: (LifetimeApp) -> Unit = {}
) {
    if (topApps.isEmpty()) return
    val context = LocalContext.current
    val slots = remember(topApps) {
        when {
            topApps.size >= 3 -> listOf(
                2 to topApps[1], 1 to topApps[0], 3 to topApps[2]
            )
            topApps.size == 2 -> listOf(2 to topApps[1], 1 to topApps[0])
            topApps.size == 1 -> listOf(1 to topApps[0])
            else -> emptyList()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        slots.forEach { (rank, app) ->
            val isUninstalled = remember(app.packageName, installedPackages) {
                if (installedPackages.isEmpty()) {
                    if (app.packageName.startsWith("zenith-web:")) {
                        false
                    } else {
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                context.packageManager.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0L))
                            } else {
                                @Suppress("DEPRECATION")
                                context.packageManager.getPackageInfo(app.packageName, 0)
                            }
                        }.isFailure
                    }
                } else {
                    app.packageName !in installedPackages
                }
            }
            PodiumColumn(
                rank = rank,
                app = app,
                timeLabel = formatDuration(app.totalMillis),
                onClick = {
                    onAppClick(
                        AppClickTarget(
                            packageName = app.packageName,
                            appName = app.appName,
                            sharedOrigin = AppSharedTransition.ORIGIN_PROFILE
                        )
                    )
                },
                canRemove = isEditing && isUninstalled,
                onRemove = { onRemoveApp(app) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PodiumColumn(
    rank: Int,
    app: LifetimeApp,
    timeLabel: String,
    onClick: () -> Unit,
    canRemove: Boolean = false,
    onRemove: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val barHeight = when (rank) {
        1 -> 96.dp
        2 -> 64.dp
        else -> 48.dp
    }
    val barColor = when (rank) {
        1 -> MaterialTheme.colorScheme.primary
        2 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val onBarColor = when (rank) {
        1 -> MaterialTheme.colorScheme.onPrimary
        2 -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onTertiary
    }
    val titleKey = remember(app.packageName) {
        appTitleSharedKey(app.packageName, AppSharedTransition.ORIGIN_PROFILE)
    }
    val iconKey = remember(app.packageName) {
        appIconSharedKey(app.packageName, AppSharedTransition.ORIGIN_PROFILE)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = app.appName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .height(40.dp)
                .appSharedBounds(
                    key = titleKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_TITLE
                )
        )
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        val isWebsite = app.packageName.startsWith("zenith-web:")
        val iconShape = appIconShape(isWebsite)
        Box(
            modifier = Modifier
                .size(if (rank == 1) 56.dp else 48.dp)
                .appSharedBounds(
                    key = iconKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_ICON
                )
        ) {
            Surface(
                onClick = onClick,
                shape = iconShape,
                color = Color.Transparent,
                modifier = Modifier.fillMaxSize()
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data("app-icon://${app.packageName}").crossfade(300).build(),
                    contentDescription = app.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(iconShape),
                    error = {
                        Box(
                            modifier = Modifier.fillMaxSize().clip(iconShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                if (isWebsite) ZenithIcons.Language else ZenithIcons.Android,
                                null, modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            }
            if (canRemove) {
                Surface(
                    onClick = onRemove,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ZenithIcon(
                            symbol = ZenithIcons.Close,
                            contentDescription = "Remove ${app.appName} from lifetime stats",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(
                    RoundedCornerShape(
                        topStart = 12.dp, topEnd = 12.dp,
                        bottomStart = 4.dp, bottomEnd = 4.dp
                    )
                )
                .background(barColor),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = "$rank",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = onBarColor,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun ProfileHeatmapCard(
    homeViewModel: HomeViewModel,
    onAppClick: (AppClickTarget) -> Unit,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val selectedRange by homeViewModel.selectedStatsRange.collectAsState()
    val offset by homeViewModel.selectedPeriodOffset.collectAsState()
    val longTermUsage by remember(selectedRange, offset) {
        homeViewModel.getLongTermAppUsage(selectedRange, offset)
    }.collectAsState(initial = emptyList())
    val totalPeriod = remember(longTermUsage) { longTermUsage.sumOf { it.totalTimeVisible } }
    val prevTotal by remember(selectedRange, offset) {
        homeViewModel.getLongTermTotal(selectedRange, offset + 1)
    }.collectAsState(initial = 0L)
    val periodLabel = remember(selectedRange, offset) {
        homeViewModel.getPeriodRangeLabel(selectedRange, offset)
    }
    val periodDays = remember(selectedRange, offset) {
        homeViewModel.getPeriodDayMillis(selectedRange, offset)
    }
    val earliestTick by homeViewModel.earliestDataDate.collectAsState()
    val dataNote = remember(earliestTick, periodDays) {
        homeViewModel.dataStartNoteFor(periodDays)
    }
    val dailyHistory by remember(selectedRange, offset) {
        homeViewModel.getLongTermDailyHistory(selectedRange, offset)
    }.collectAsState(initial = emptyList())

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        LongTermSection(
            title = "Activity Heatmap",
            accentColor = MaterialTheme.colorScheme.primary,
            highlightColor = MaterialTheme.colorScheme.tertiary,
            selectedRange = selectedRange,
            onRangeSelected = homeViewModel::selectStatsRange,
            rangeLabel = periodLabel,
            canGoNewer = offset > 0,
            onPreviousPeriod = { homeViewModel.prevPeriod() },
            onNextPeriod = { homeViewModel.nextPeriod() },
            totalMillis = totalPeriod,
            prevTotal = prevTotal,
            dailyHistory = dailyHistory,
            heatmapEmptyText = "No daily data",
            formatDuration = homeViewModel::formatLongDuration,
            periodDays = periodDays,
            dayAppLoader = homeViewModel::getDayAppBreakdown,
            onAppClick = { pkg ->
                onAppClick(
                    AppClickTarget(
                        packageName = pkg,
                        appName = pkg,
                        sharedOrigin = AppSharedTransition.ORIGIN_HEATMAP
                    )
                )
            },
            dataNote = dataNote
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun XpCard(
    level: Int,
    levelProgress: Float,
    xpTotal: Long,
    unlockedBadges: Int,
    totalBadges: Int,
    onClick: () -> Unit
) {
    val xpToNext = xpToNextLevel(xpTotal)
    val nextReward = remember(level) { nextLevelReward(level) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale"
    )

    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val shape = RoundedCornerShape(24.dp)
    val cardKey = remember { levelCardSharedKey() }
    val badgeKey = remember { levelBadgeSharedKey() }
    val xpKey = remember { levelXpSharedKey() }

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .appSharedBounds(
                key = cardKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                animatePlaceholderSize = false,
                enter = AppSharedTransition.containerEnter,
                exit = AppSharedTransition.containerExit
            )
            .scale(scale)
            .clip(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val currentShapeDef = remember(level) {
                        PROFILE_SHAPES.lastOrNull { level >= it.requiredLevel } ?: PROFILE_SHAPES.first()
                    }
                    val progressiveShape = currentShapeDef.shapeResolver()
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = progressiveShape,
                        modifier = Modifier
                            .size(64.dp)
                            .appSharedBounds(
                                key = badgeKey,
                                scaleToBounds = true,
                                zIndexInOverlay = AppSharedTransition.Z_ICON
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$level",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "level",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Level Progress",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatXp(xpTotal)} XP",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.appSharedBounds(
                            key = xpKey,
                            scaleToBounds = true,
                            zIndexInOverlay = AppSharedTransition.Z_TITLE
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearWavyProgressIndicator(
                        progress = { levelProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${formatXp(xpToNext)} XP to Lvl ${level + 1} • ${nextReward?.let { (_, name) -> "Next: $name" } ?: "Max level"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ZenithIcon(
                    symbol = ZenithIcons.KeyboardArrowRight,
                    contentDescription = "Open level",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}




@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AchievementSquareCard(
    achievement: AchievementState,
    index: Int,
    total: Int,
    onClick: () -> Unit
) {
    val earned = achievement.earnedTier != null
    val shape = when {
        earned || total == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 24.dp, bottomStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp
        )
        index == total - 1 -> RoundedCornerShape(
            topStart = 8.dp, bottomStart = 8.dp, topEnd = 24.dp, bottomEnd = 24.dp
        )
        else -> RoundedCornerShape(8.dp)
    }
    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (earned) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ),
        modifier = Modifier.width(124.dp).aspectRatio(0.78f)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (earned) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = achievement.def.icon,
                    contentDescription = null,
                    tint = if (earned) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (earned) tierDisplayName(achievement.def, achievement.earnedLevel)
                else achievement.def.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = if (earned) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (earned) {
                Box(
                    modifier = Modifier.height(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TierSymbolsRow(
                        level = achievement.earnedLevel,
                        iconSize = 14.dp,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            } else {
                Text(
                    text = "Locked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { achievement.progressFraction },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = achievementProgressLabel(achievement),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AchievementDetailSheet(
    achievement: AchievementState,
    onDismiss: () -> Unit,
    onOpenGuidedPathHub: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = achievement.def.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tierDisplayName(achievement.def, achievement.earnedLevel),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = achievement.def.desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (achievement.def.id == "onboarding_path" && onOpenGuidedPathHub != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                            onOpenGuidedPathHub()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ZenithIcon(ZenithIcons.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Guided Path Hub")
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievementProgressLabel(achievement),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(achievement.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearWavyProgressIndicator(
                progress = { achievement.progressFraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                stroke = Stroke(
                    width = with(LocalDensity.current) { 4.dp.toPx() },
                    cap = StrokeCap.Round
                )
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Tiers",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            val level = achievement.earnedLevel
            val beforeLevel = level - 1
            val nextLevel = level + 1
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TierMiniCard(
                    label = "Before",
                    threshold = thresholdAtOrNull(achievement.def, beforeLevel),
                    tierLevel = beforeLevel,
                    tierName = tierDisplayName(achievement.def, beforeLevel)
                        .takeIf { beforeLevel >= 1 },
                    date = achievement.unlockedDates[historyKeyFor(achievement.def, beforeLevel)],
                    highlighted = false,
                    index = 0,
                    total = 3,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                TierMiniCard(
                    label = "Current",
                    threshold = thresholdAtOrNull(achievement.def, level),
                    tierLevel = level,
                    tierName = tierDisplayName(achievement.def, level)
                        .takeIf { level >= 1 },
                    date = achievement.unlockedDates[historyKeyFor(achievement.def, level)],
                    highlighted = true,
                    index = 1,
                    total = 3,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                TierMiniCard(
                    label = "Next",
                    threshold = thresholdAtOrNull(achievement.def, nextLevel),
                    tierLevel = nextLevel,
                    tierName = tierDisplayName(achievement.def, nextLevel),
                    date = null,
                    highlighted = false,
                    index = 2,
                    total = 3,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Unlock history",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            val history = achievement.unlockedDates.entries.mapNotNull { (key, date) ->
                val lvl = levelForHistoryKey(achievement.def, key)
                if (lvl < 1) null else lvl to date
            }.sortedBy { it.first }
            if (history.isEmpty()) {
                Text(
                    text = "No tier unlocked yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    history.forEach { (tierLevel, date) ->
                        val threshold = thresholdAtOrNull(achievement.def, tierLevel)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.width(64.dp)) {
                                TierSymbolsRow(
                                    level = tierLevel,
                                    iconSize = 14.dp,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tierDisplayName(achievement.def, tierLevel),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = threshold?.requireLabel ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = prettyProfileDate(date),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TierSymbolsRow(
    level: Int,
    iconSize: androidx.compose.ui.unit.Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    popLast: Boolean = false,
    popKey: Any? = null
) {
    val icons = remember(level) { tierIconsForLevel(level) }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icons.forEachIndexed { index, icon ->
            val isPopping = popLast && index == icons.lastIndex
            var shown by remember(popKey, level, index) { mutableStateOf(!isPopping) }
            LaunchedEffect(popKey, level, index) { shown = true }
            val scale by animateFloatAsState(
                targetValue = if (shown) 1f else 0.2f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "TierPop"
            )
            ZenithIcon(
                symbol = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
            )
        }
    }
}

@Composable
fun TierCountStrip(
    counts: Map<ProfileTier, Int>,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileTier.entries.forEach { tier ->
                val count = counts[tier] ?: 0
                val active = count > 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = tier.icon,
                            contentDescription = tier.title,
                            tint = if (active) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tier.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        maxLines = 1
                    )
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = if (active) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AchievementProgressBanner(
    title: String,
    icon: MaterialSymbol,
    beforeLabel: String,
    afterLabel: String,
    beforeFraction: Float,
    afterFraction: Float,
    isFull: Boolean = false,
    tierSymbols: List<MaterialSymbol> = emptyList(),
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var started by remember(title, beforeFraction, afterFraction) { mutableStateOf(false) }
    var starsShown by remember(title, afterFraction, isFull) { mutableStateOf(!isFull) }
    LaunchedEffect(title, beforeFraction, afterFraction) {
        delay(900)
        started = true
        if (isFull) {
            delay(1800)
            starsShown = true
        }
    }
    val fraction by animateFloatAsState(
        targetValue = if (started) afterFraction else beforeFraction,
        animationSpec = tween(
            durationMillis = 1200,
            easing = EaseOutCubic
        ),
        label = "ProgressBannerBar"
    )
    val starsAlpha by animateFloatAsState(
        targetValue = if (starsShown) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ProgressStarsAlpha"
    )
    val starsScale by animateFloatAsState(
        targetValue = if (starsShown) 1f else 0.6f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ProgressStarsScale"
    )
    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val bannerShape = RoundedCornerShape(28.dp)
    Card(
        onClick = onOpen,
        shape = bannerShape,
        colors = CardDefaults.cardColors(
            containerColor = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (liquidGlassEnabled) 0.dp else 2.dp),
        modifier = modifier.then(
            if (liquidGlassEnabled) {
                Modifier.zenithLiquidGlass(
                    shape = { bannerShape },
                    refractionHeight = 16.dp,
                    refractionAmount = 24.dp
                )
            } else {
                Modifier
            }
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearWavyProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                    stroke = Stroke(
                        width = with(LocalDensity.current) { 3.dp.toPx() },
                        cap = StrokeCap.Round
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$beforeLabel → $afterLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (isFull && tierSymbols.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.graphicsLayer {
                            alpha = starsAlpha
                            scaleX = starsScale
                            scaleY = starsScale
                        },
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tierSymbols.forEach { icon ->
                            ZenithIcon(
                                symbol = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierMiniCard(
    label: String,
    threshold: TierThreshold?,
    tierLevel: Int,
    tierName: String?,
    date: String?,
    highlighted: Boolean,
    index: Int,
    total: Int,
    modifier: Modifier = Modifier
) {
    val shape = when {
        total == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 24.dp, bottomStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp
        )
        index == total - 1 -> RoundedCornerShape(
            topStart = 8.dp, bottomStart = 8.dp, topEnd = 24.dp, bottomEnd = 24.dp
        )
        else -> RoundedCornerShape(8.dp)
    }
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                threshold == null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                date != null -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                highlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (threshold == null) Arrangement.Center
            else Arrangement.Top
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (threshold == null) {
                Text(
                    text = "-",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            } else {
                ZenithIcon(
                    symbol = threshold.tier.icon,
                    contentDescription = null,
                    tint = if (date != null) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                TierSymbolsRow(
                    level = tierLevel.coerceAtLeast(1),
                    iconSize = 12.dp,
                    tint = if (date != null) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (tierName != null) {
                    Text(
                        text = tierName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = threshold.requireLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = date?.let { prettyProfileDate(it) }
                        ?: if (highlighted) "In progress" else "Locked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }
    }
}

fun prettyProfileDate(raw: String): String {
    return try {
        val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH).parse(raw)
            ?: return raw
        java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.ENGLISH).format(parsed)
    } catch (_: Exception) {
        raw
    }
}