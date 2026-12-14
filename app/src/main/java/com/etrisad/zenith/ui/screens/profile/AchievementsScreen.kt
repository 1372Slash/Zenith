package com.etrisad.zenith.ui.screens.profile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.StaggeredItem
import com.etrisad.zenith.ui.components.achievementsTierStripSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import kotlinx.coroutines.delay
import com.etrisad.zenith.ui.icons.ZenithIcon

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AchievementsScreen(
    profileViewModel: ProfileViewModel,
    innerPadding: PaddingValues,
    highlightAchievementId: String? = null,
    sharedOrigin: String? = null
) {
    val state by profileViewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }

    val explorer = remember(state.achievements) {
        state.achievements.filter { it.def.category == AchievementCategory.EXPLORER }
    }
    val accumulation = remember(state.achievements) {
        state.achievements.filter { it.def.category == AchievementCategory.ACCUMULATION }
    }
    val unlocked = remember(state.achievements) {
        state.achievements.count { it.earnedTier != null }
    }
    val symbolCounts = remember(state.achievements) {
        countTierSymbols(state.achievements)
    }
    val listState = rememberLazyListState()
    var hasStaggered by remember { mutableStateOf(false) }
    var staggerStage by remember { mutableIntStateOf(0) }
    val tierStripKey = remember(sharedOrigin) {
        if (sharedOrigin == AppSharedTransition.ORIGIN_PROFILE_ACHIEVEMENTS) {
            achievementsTierStripSharedKey()
        } else {
            null
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            staggerStage = 5
        }
    }

    LaunchedEffect(Unit) {
        if (!hasStaggered) {
            hasStaggered = true
            staggerStage = 1
            for (i in 2..5) {
                delay(AppSharedTransition.STAGGER_INTERVAL_MS)
                if (staggerStage < i) {
                    staggerStage = i
                }
            }
        }
    }
    var pulseId by remember { mutableStateOf<String?>(highlightAchievementId) }
    LaunchedEffect(highlightAchievementId) {
        pulseId = highlightAchievementId
        if (highlightAchievementId != null) {
            kotlinx.coroutines.delay(3000)
            pulseId = null
        }
    }
    val highlightedId = pulseId ?: selectedId
    LaunchedEffect(highlightAchievementId, state.achievements) {
        val target = highlightAchievementId ?: return@LaunchedEffect
        val explorerIdx = explorer.indexOfFirst { it.def.id == target }
        val accumIdx = accumulation.indexOfFirst { it.def.id == target }
        val lazyIndex = when {
            explorerIdx >= 0 -> 3
            accumIdx >= 0 -> 5
            else -> -1
        }
        if (lazyIndex >= 0) {
            kotlinx.coroutines.delay(200)
            listState.animateScrollToItem(lazyIndex.coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = innerPadding.calculateTopPadding() + 16.dp,
            bottom = innerPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "summary") {
            StaggeredItem(index = 0, staggerStage = staggerStage) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$unlocked",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "of ${state.achievements.size} badges unlocked",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "symbol_strip") {
            TierCountStrip(
                counts = symbolCounts,
                modifier = Modifier.appSharedBounds(
                    key = tierStripKey,
                    zIndexInOverlay = AppSharedTransition.Z_ICON,
                    clipShape = RoundedCornerShape(20.dp)
                )
            )
        }

        item(key = "explorer_rows") {
            StaggeredItem(index = 1, staggerStage = staggerStage) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    explorer.forEachIndexed { index, ach ->
                        AchievementFullRow(
                            achievement = ach,
                            index = index,
                            total = explorer.size,
                            highlighted = ach.def.id == highlightedId,
                            onClick = { selectedId = ach.def.id }
                        )
                    }
                }
            }
        }

        item(key = "acc_label") {
            StaggeredItem(index = 2, staggerStage = staggerStage) {
                Text(
                    text = "Accumulation - grow over time",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        item(key = "acc_rows") {
            StaggeredItem(index = 3, staggerStage = staggerStage) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    accumulation.forEachIndexed { index, ach ->
                        AchievementFullRow(
                            achievement = ach,
                            index = index,
                            total = accumulation.size,
                            highlighted = ach.def.id == highlightedId,
                            onClick = { selectedId = ach.def.id }
                        )
                    }
                }
            }
        }
    }

    selectedId?.let { id ->
        state.achievements.find { it.def.id == id }?.let { ach ->
            AchievementDetailSheet(
                achievement = ach,
                onDismiss = { selectedId = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AchievementFullRow(
    achievement: AchievementState,
    index: Int,
    total: Int,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val earned = achievement.earnedTier != null
    val bringIntoViewRequester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            kotlinx.coroutines.delay(500)
            try { bringIntoViewRequester.bringIntoView() } catch (_: Exception) {}
        }
    }
    val hlContainer by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else if (earned) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "AchHighlight"
    )
    val shape = when {
        total == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp
        )
        index == total - 1 -> RoundedCornerShape(
            topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp
        )
        else -> RoundedCornerShape(8.dp)
    }
    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = hlContainer),
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(bringIntoViewRequester)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                        modifier = Modifier.size(26.dp),
                        filled = earned
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (earned) tierDisplayName(achievement.def, achievement.earnedLevel)
                        else achievement.def.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (earned) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = achievement.def.desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (earned) {
                    TierSymbolsRow(
                        level = achievement.earnedLevel,
                        iconSize = 14.dp,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                } else {
                    Text(
                        text = "Locked",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
