package com.etrisad.zenith.ui.components
import com.etrisad.zenith.ui.theme.liquidGlass
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.ui.viewmodel.AppUsageInfo
import kotlin.math.roundToInt
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun appCategoryColor(category: AppCategory): Color {
    category.colorArgb?.let { return Color(it) }
    return when (category.id) {
        AppCategory.PRODUCTIVE.id -> MaterialTheme.colorScheme.primary
        AppCategory.SOCIAL.id -> MaterialTheme.colorScheme.tertiary
        AppCategory.LEISURE.id -> MaterialTheme.colorScheme.secondary
        AppCategory.UTILITIES.id -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.outline
    }
}

val customCategoryIcons: List<Pair<String, MaterialSymbol>> = listOf(
    "work" to ZenithIcons.Work,
    "business" to ZenithIcons.BusinessCenter,
    "engineering" to ZenithIcons.Engineering,
    "school" to ZenithIcons.School,
    "science" to ZenithIcons.Science,
    "book" to ZenithIcons.Book,
    "reading" to ZenithIcons.MenuBook,
    "library" to ZenithIcons.LocalLibrary,
    "docs" to ZenithIcons.Description,
    "article" to ZenithIcons.Article,
    "news" to ZenithIcons.Newspaper,
    "notes" to ZenithIcons.StickyNote2,
    "tasks" to ZenithIcons.TaskAlt,
    "calendar" to ZenithIcons.CalendarMonth,
    "code" to ZenithIcons.Code,
    "idea" to ZenithIcons.Lightbulb,
    "translate" to ZenithIcons.Translate,
    "chart" to ZenithIcons.BarChart,
    "trending" to ZenithIcons.TrendingUp,
    "apps" to ZenithIcons.Apps,
    "star" to ZenithIcons.Star,
    "favorite" to ZenithIcons.Favorite,
    "chat" to ZenithIcons.ChatBubbleOutline,
    "groups" to ZenithIcons.Groups,
    "call" to ZenithIcons.Call,
    "email" to ZenithIcons.Email,
    "celebration" to ZenithIcons.Celebration,
    "volunteer" to ZenithIcons.VolunteerActivism,
    "child" to ZenithIcons.ChildCare,
    "movie" to ZenithIcons.Movie,
    "video" to ZenithIcons.Videocam,
    "tv" to ZenithIcons.Tv,
    "music" to ZenithIcons.MusicNote,
    "headphones" to ZenithIcons.Headphones,
    "podcast" to ZenithIcons.Mic,
    "radio" to ZenithIcons.Radio,
    "games" to ZenithIcons.SportsEsports,
    "museum" to ZenithIcons.Museum,
    "theater" to ZenithIcons.TheaterComedy,
    "camera" to ZenithIcons.CameraAlt,
    "photo" to ZenithIcons.PhotoCamera,
    "photos" to ZenithIcons.PhotoLibrary,
    "fitness" to ZenithIcons.FitnessCenter,
    "health" to ZenithIcons.HealthAndSafety,
    "medical" to ZenithIcons.MedicalServices,
    "medication" to ZenithIcons.Medication,
    "mindfulness" to ZenithIcons.SelfImprovement,
    "spa" to ZenithIcons.Spa,
    "water" to ZenithIcons.WaterDrop,
    "sleep" to ZenithIcons.Hotel,
    "sports" to ZenithIcons.SportsSoccer,
    "basketball" to ZenithIcons.SportsBasketball,
    "tennis" to ZenithIcons.SportsTennis,
    "bike" to ZenithIcons.DirectionsBike,
    "motorsport" to ZenithIcons.SportsMotorsports,
    "hiking" to ZenithIcons.Hiking,
    "pool" to ZenithIcons.Pool,
    "coffee" to ZenithIcons.Coffee,
    "restaurant" to ZenithIcons.Restaurant,
    "fastfood" to ZenithIcons.Fastfood,
    "grocery" to ZenithIcons.LocalGroceryStore,
    "bar" to ZenithIcons.LocalBar,
    "bakery" to ZenithIcons.BakeryDining,
    "shopping" to ZenithIcons.ShoppingCart,
    "finance" to ZenithIcons.Paid,
    "wallet" to ZenithIcons.AccountBalanceWallet,
    "savings" to ZenithIcons.Savings,
    "card" to ZenithIcons.CreditCard,
    "receipt" to ZenithIcons.ReceiptLong,
    "security" to ZenithIcons.Security,
    "shield" to ZenithIcons.Shield,
    "folder" to ZenithIcons.Folder,
    "cloud" to ZenithIcons.Cloud,
    "web" to ZenithIcons.Language,
    "home" to ZenithIcons.Home,
    "pets" to ZenithIcons.Pets,
    "nature" to ZenithIcons.Park,
    "forest" to ZenithIcons.Forest,
    "beach" to ZenithIcons.BeachAccess,
    "map" to ZenithIcons.Map,
    "place" to ZenithIcons.Place,
    "explore" to ZenithIcons.TravelExplore,
    "flight" to ZenithIcons.Flight,
    "travel" to ZenithIcons.Luggage,
    "car" to ZenithIcons.DirectionsCar,
    "train" to ZenithIcons.Train,
    "palette" to ZenithIcons.Palette,
    "brush" to ZenithIcons.Brush,
    "design" to ZenithIcons.Draw,
    "build" to ZenithIcons.Build,
    "robot" to ZenithIcons.SmartToy,
    "psychology" to ZenithIcons.Psychology
)

val customCategoryColors: List<Int> = listOf(
    0xFFEF5350, 0xFFF44336, 0xFFE53935, 0xFFE91E63, 0xFFEC407A, 0xFFF06292,
    0xFFAB47BC, 0xFF9C27B0, 0xFF7E57C2, 0xFF673AB7, 0xFF4A148C, 0xFF880E4F,
    0xFF5C6BC0, 0xFF3F51B5, 0xFF1A237E, 0xFF42A5F5, 0xFF2196F3, 0xFF1565C0,
    0xFF29B6F6, 0xFF03A9F4, 0xFF0D47A1, 0xFF26C6DA, 0xFF00BCD4, 0xFF00838F,
    0xFF26A69A, 0xFF009688, 0xFF004D40, 0xFF66BB6A, 0xFF4CAF50, 0xFF2E7D32,
    0xFF9CCC65, 0xFF8BC34A, 0xFF33691E, 0xFFD4E157, 0xFFCDDC39, 0xFF827717,
    0xFFFFCA28, 0xFFFFC107, 0xFFFF8F00, 0xFFFFA726, 0xFFFF9800, 0xFFE65100,
    0xFFFF7043, 0xFFFF5722, 0xFFBF360C, 0xFF8D6E63, 0xFF795548, 0xFF5D4037,
    0xFF78909C, 0xFF607D8B, 0xFF455A64, 0xFF9E9E9E, 0xFF616161, 0xFF212121
).map { it.toInt() }

fun customCategoryIcon(iconKey: String): MaterialSymbol =
    customCategoryIcons.firstOrNull { it.first == iconKey }?.second
        ?: ZenithIcons.Label

fun appCategoryIcon(category: AppCategory): MaterialSymbol {
    customCategoryIcons.firstOrNull { it.first == category.iconKey }?.let { return it.second }
    return when (category.id) {
        AppCategory.PRODUCTIVE.id -> ZenithIcons.School
        AppCategory.SOCIAL.id -> ZenithIcons.Groups
        AppCategory.LEISURE.id -> ZenithIcons.SportsEsports
        AppCategory.UTILITIES.id -> ZenithIcons.Apps
        AppCategory.UNCATEGORIZED.id -> ZenithIcons.Label
        else -> customCategoryIcon(category.iconKey)
    }
}

fun categoryIconPickerKey(category: AppCategory?): String {
    if (category != null) {
        if (customCategoryIcons.any { it.first == category.iconKey }) return category.iconKey
        when (category.id) {
            AppCategory.PRODUCTIVE.id -> return "school"
            AppCategory.SOCIAL.id -> return "groups"
            AppCategory.LEISURE.id -> return "games"
            AppCategory.UTILITIES.id -> return "apps"
        }
    }
    return customCategoryIcons.first().first
}

@Composable
fun CategoryChip(category: AppCategory, modifier: Modifier = Modifier) {
    val color = appCategoryColor(category)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.12f),
        contentColor = color
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZenithIcon(
                symbol = appCategoryIcon(category),
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCategoryCard(
    category: AppCategory,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    isSuggested: Boolean = false,
    sharedOrigin: String? = null,
    onDetailsClick: (() -> Unit)? = null
) {
    val color = appCategoryColor(category)
    val containerKey = remember(category.id, sharedOrigin) {
        categoryContainerSharedKey(category.id, sharedOrigin)
    }
    val iconKey = remember(category.id, sharedOrigin) {
        categoryIconSharedKey(category.id, sharedOrigin)
    }
    val titleKey = remember(category.id, sharedOrigin) {
        categoryTitleSharedKey(category.id, sharedOrigin)
    }
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .appSharedBounds(
                key = containerKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                clipShape = shape
            )
            .liquidGlass(shape = shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (LocalLiquidGlassEnabled.current) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .appSharedBounds(
                        key = iconKey,
                        scaleToBounds = true,
                        zIndexInOverlay = AppSharedTransition.Z_ICON,
                        clipShape = CircleShape
                    )
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = appCategoryIcon(category),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = color
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isSuggested) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Suggested",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.appSharedBounds(
                        key = titleKey,
                        scaleToBounds = true,
                        zIndexInOverlay = AppSharedTransition.Z_TITLE
                    )
                )
                Text(
                    text = category.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Change",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (onDetailsClick != null) {
                IconButton(onClick = onDetailsClick) {
                    ZenithIcon(
                        symbol = ZenithIcons.ArrowForward,
                        contentDescription = "Category details",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCategoryPickerSheet(
    appName: String,
    packageName: String,
    selected: AppCategory,
    onDismiss: () -> Unit,
    onSelect: (AppCategory) -> Unit,
    categories: List<AppCategory> = AppCategory.builtIns,
    onCreateNew: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Categorize App",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = appName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
            if (packageName.isNotEmpty()) {
                val website = com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(packageName)
                Text(
                    text = if (website) {
                        "Website · ${com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(packageName)}"
                    } else {
                        packageName
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Zenith suggests a category for well-known apps and sites. Pick one to override it, or choose Uncategorized to clear your choice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))

            categories.forEachIndexed { index, category ->
                if (index > 0) Spacer(modifier = Modifier.height(4.dp))
                val isSelected = category == selected
                val color = appCategoryColor(category)
                val shape = when {
                    categories.size == 1 -> RoundedCornerShape(24.dp)
                    index == 0 -> RoundedCornerShape(
                        topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp
                    )
                    index == categories.lastIndex -> RoundedCornerShape(
                        topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp
                    )
                    else -> RoundedCornerShape(8.dp)
                }
                Surface(
                    onClick = { onSelect(category) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = appCategoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = color,
                                filled = isSelected
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = category.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            ZenithIcon(
                                symbol = ZenithIcons.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (onCreateNew != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    onClick = onCreateNew,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "New category",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    slices: List<Pair<AppCategory, Long>>,
    total: Long,
    centerLabel: String,
    centerCaption: String = "screen time",
    modifier: Modifier = Modifier
) {
    val visible = remember(slices) { slices.filter { it.second > 0 } }
    val progress = remember(visible) { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    val sliceColors = visible.map { it.first to appCategoryColor(it.first) }
    val sliceValues = visible.map { it.first to it.second }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    Box(modifier = modifier.size(152.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 20.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )
            if (total <= 0L) return@Canvas
            var startAngle = -90f
            val gap = if (sliceColors.size > 1) 4f else 0f
            sliceColors.forEach { (category, color) ->
                val millis = sliceValues.firstOrNull { it.first == category }?.second ?: 0L
                val sweep = (millis.toFloat() / total.toFloat()) * 360f * progress.value
                if (sweep > 1.2f) {
                    drawArc(
                        color = color,
                        startAngle = startAngle + gap / 2f,
                        sweepAngle = (sweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                }
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerCaption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CategoryBreakdownCard(
    apps: List<AppUsageInfo>,
    catalog: CategoryCatalog,
    formatDuration: (Long) -> String,
    onCategoryClick: (AppCategory) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val grouped = remember(apps, catalog) {
        apps.filter { it.totalTimeVisible > 0 }
            .groupBy { catalog.resolve(it.packageName, it.appName) }
            .mapValues { (_, list) -> list.sortedByDescending { it.totalTimeVisible } }
    }
    val total = remember(grouped) {
        grouped.values.sumOf { list -> list.sumOf { it.totalTimeVisible } }
    }
    if (total <= 0L) return

    val ordered = remember(grouped, catalog) {
        catalog.categories
            .filter { grouped.containsKey(it) }
            .sortedByDescending { category ->
                grouped[category]?.sumOf { it.totalTimeVisible } ?: 0L
            }
    }
    val visibleAppCount = remember(apps) { apps.count { it.totalTimeVisible > 0 } }
    val categorizedCount = remember(apps, catalog) {
        apps.count {
            it.totalTimeVisible > 0 &&
                catalog.resolve(it.packageName, it.appName) != AppCategory.UNCATEGORIZED
        }
    }
    val slices = remember(ordered, grouped) {
        ordered.map { category ->
            category to (grouped[category]?.sumOf { it.totalTimeVisible } ?: 0L)
        }
    }

    Card(
        modifier = modifier.fillMaxWidth().liquidGlass(shape = shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (LocalLiquidGlassEnabled.current) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Label,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$categorizedCount of $visibleAppCount apps categorized · Tap a category for details",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            CategoryDonutChart(
                slices = slices,
                total = total,
                centerLabel = formatDuration(total),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(16.dp))

            ordered.forEach { category ->
                val millis = grouped[category]?.sumOf { it.totalTimeVisible } ?: 0L
                CategoryStatRow(
                    category = category,
                    millis = millis,
                    appCount = grouped[category]?.size ?: 0,
                    total = total,
                    formatDuration = formatDuration,
                    onClick = { onCategoryClick(category) }
                )
            }
        }
    }
}

@Composable
private fun CategoryStatRow(
    category: AppCategory,
    millis: Long,
    appCount: Int,
    total: Long,
    formatDuration: (Long) -> String,
    onClick: () -> Unit
) {
    val share = if (total > 0L) (millis.toFloat() / total).coerceIn(0f, 1f) else 0f
    val animatedShare by animateFloatAsState(targetValue = share, label = "CategoryShare")
    val color = appCategoryColor(category)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = appCategoryIcon(category),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = color
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$appCount ${if (appCount == 1) "app" else "apps"} · ${(share * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatDuration(millis),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            ZenithIcon(
                symbol = ZenithIcons.ArrowForward,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedShare)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
fun CreateCategoryDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, iconKey: String, colorArgb: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf(customCategoryIcons.first().first) }
    var colorArgb by remember { mutableStateOf(customCategoryColors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New category") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                customCategoryIcons.chunked(6).forEach { iconRow ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        iconRow.forEach { (key, icon) ->
                            val selectedIcon = key == iconKey
                            Surface(
                                onClick = { iconKey = key },
                                shape = CircleShape,
                                color = if (selectedIcon) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    ZenithIcon(
                                        symbol = icon,
                                        contentDescription = key,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (selectedIcon) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        filled = selectedIcon
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                customCategoryColors.chunked(6).forEach { colorRow ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        colorRow.forEach { option ->
                            val selectedColor = option == colorArgb
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(option))
                                    .clickable { colorArgb = option },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectedColor) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Check,
                                        contentDescription = "Selected color",
                                        modifier = Modifier.size(16.dp),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.trim(), iconKey, colorArgb) },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CategoryHeader(
    title: String,
    description: String,
    icon: MaterialSymbol,
    color: Color,
    modifier: Modifier = Modifier,
    iconSharedKey: ZenithSharedKey? = null,
    titleSharedKey: ZenithSharedKey? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .appSharedBounds(
                    key = iconSharedKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_ICON,
                    clipShape = CircleShape
                )
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            ZenithIcon(
                symbol = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = color
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.appSharedBounds(
                key = titleSharedKey,
                scaleToBounds = true,
                zIndexInOverlay = AppSharedTransition.Z_TITLE
            )
        )

        if (description.isNotBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun CategoryHeader(
    category: AppCategory,
    color: Color = Color(category.colorArgb ?: MaterialTheme.colorScheme.primary.toArgb()),
    modifier: Modifier = Modifier,
    iconSharedKey: ZenithSharedKey? = null,
    titleSharedKey: ZenithSharedKey? = null
) {
    CategoryHeader(
        title = category.label,
        description = category.description,
        icon = appCategoryIcon(category),
        color = color,
        modifier = modifier,
        iconSharedKey = iconSharedKey,
        titleSharedKey = titleSharedKey
    )
}

