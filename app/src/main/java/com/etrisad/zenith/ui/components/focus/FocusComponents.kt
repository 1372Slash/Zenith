package com.etrisad.zenith.ui.components.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.*
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.isAccessibilityServiceEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MultiAppIconGroup(
    packageNames: List<String>,
    totalCount: Int,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val sunnyShape = MaterialShapes.Sunny.toShape()

    fun iconModel(pkg: String): String {
        return "app-icon://$pkg"
    }

    @Composable fun iconShape(pkg: String) = appIconShape(WebsiteRepository.isWebsitePackageName(pkg))

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (packageNames.size <= 1) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            packageNames.isEmpty() -> {
                ZenithIcon(
                    symbol = ZenithIcons.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.6f)
                )
            }
            packageNames.size == 1 -> {
                val pkg = packageNames[0]
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(iconModel(pkg))
                        .crossfade(500)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier.size(size)
                        .clip(iconShape(pkg))
                        .then(
                            if (WebsiteRepository.isWebsitePackageName(pkg)) Modifier.background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                iconShape(pkg)
                            ) else Modifier
                        ),
                    contentScale = ContentScale.Crop
                )
            }
            else -> {
                val iconSize = (size / 2) - 2.dp
                val spacing = 1.dp
                val context = LocalContext.current
                Column(
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        packageNames.take(2).forEach { pkg ->
                            val shape = iconShape(pkg)
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(iconModel(pkg))
                                    .crossfade(500)
                                    .build(),
                                contentDescription = null,
                                modifier = Modifier.size(iconSize)
                                    .clip(shape)
                                    .then(
                                        if (WebsiteRepository.isWebsitePackageName(pkg)) Modifier.background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            shape
                                        ) else Modifier
                                    ),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    if (packageNames.size > 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            packageNames.drop(2).take(1).forEach { pkg ->
                                val shape = iconShape(pkg)
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(iconModel(pkg))
                                        .crossfade(500)
                                        .build(),
                                    contentDescription = null,
                                    modifier = Modifier.size(iconSize)
                                        .clip(shape)
                                        .then(
                                            if (WebsiteRepository.isWebsitePackageName(pkg)) Modifier.background(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                shape
                                            ) else Modifier
                                        ),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            if (packageNames.size == 4 && totalCount <= 4) {
                                packageNames.drop(3).forEach { pkg ->
                                    val shape = iconShape(pkg)
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(iconModel(pkg))
                                            .crossfade(500)
                                            .build(),
                                        contentDescription = null,
                                        modifier = Modifier.size(iconSize)
                                            .clip(shape)
                                            .then(
                                                if (WebsiteRepository.isWebsitePackageName(pkg)) Modifier.background(
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                    shape
                                                ) else Modifier
                                            ),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            } else if (totalCount > 3) {
                                Box(
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(sunnyShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+${totalCount - 3}",
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        style = androidx.compose.ui.text.TextStyle(fontSize = (size.value * 0.2f).sp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatRemainingTime(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

@Composable
fun PreferenceCategory(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun CardGroup(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardGroupAlpha"
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        ),
        content = content
    )
}

@Composable
fun SettingsToggle(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: MaterialSymbol,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    enabled: Boolean = true,
    showDivider: Boolean = false
) {
    Column {
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(if (enabled) Modifier.clickable { onCheckedChange(!checked) } else Modifier)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                    filled = checked
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                AnimatedContent(
                    targetState = description,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) + slideInVertically { it / 3 })
                            .togetherWith(fadeOut(animationSpec = tween(140)) + slideOutVertically { -it / 3 })
                    },
                    label = "settingsToggleDescription"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                thumbContent = {
                    val thumbSize by animateDpAsState(
                        targetValue = if (checked) 28.dp else 24.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "thumb_size"
                    )

                    val iconColor by animateColorAsState(
                        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "switch_icon_color"
                    )

                    Box(
                        modifier = Modifier.size(thumbSize),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = checked,
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleIn(initialScale = 0.5f, animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow)))
                                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleOut(targetScale = 0.5f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                            },
                            label = "switch_icon_anim"
                        ) { isChecked ->
                            ZenithIcon(
                                symbol = if (isChecked) ZenithIcons.Check else ZenithIcons.Close,
                                contentDescription = null,
                                modifier = Modifier.size(if (isChecked) 18.dp else 16.dp),
                                tint = iconColor
                            )
                        }
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    disabledUncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    disabledUncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                )
            )
        }
    }
}

@Composable
fun EmptyFocusMessage(message: String) {
    AnimatedVisibility(
        visible = true,
        enter = scaleIn(animationSpec = spring(dampingRatio = 0.5f, stiffness = 200f)) + fadeIn()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ZenithIcon(
                    symbol = ZenithIcons.Security,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun PickerSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun RowScope.GroupedOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    isFirst: Boolean,
    isLast: Boolean
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val widthScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.5f
            selected -> 1.25f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "WidthScale"
    )

    val backgroundColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer
                      else MaterialTheme.colorScheme.surface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "BgColor"
    )
    
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ContentColor"
    )

    val innerRadius by animateDpAsState(
        targetValue = if (selected) 24.dp else 8.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "InnerRadius"
    )
    
    val outerRadius = 24.dp
    
    val shape = when {
        selected -> CircleShape
        isFirst -> RoundedCornerShape(
            topStart = outerRadius, 
            bottomStart = outerRadius, 
            topEnd = innerRadius, 
            bottomEnd = innerRadius
        )
        isLast -> RoundedCornerShape(
            topEnd = outerRadius, 
            bottomEnd = outerRadius, 
            topStart = innerRadius, 
            bottomStart = innerRadius
        )
        else -> RoundedCornerShape(innerRadius)
    }

    Box(
        modifier = Modifier
            .weight(widthScale)
            .height(48.dp)
            .clip(shape)
            .background(backgroundColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            if (selected) {
                ZenithIcon(
                    symbol = ZenithIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = contentColor
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ZenithDropdown(
    options: List<Pair<String, T>>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 150.dp,
    height: Dp = 44.dp,
    shape: Shape = RoundedCornerShape(20.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    enabled: Boolean = true
) {
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }
    val selectedText = options.find { it.second == selectedOption }?.first ?: "Select"

    val menuScale by animateFloatAsState(
        targetValue = if (expanded || reduceMotion) 1f else 0.92f,
        animationSpec = ZenithMotion.scaledSpring(
            dampingRatio = 0.85f,
            baseStiffness = ZenithMotion.DEFAULT_SPATIAL_STIFFNESS,
            durationScale = durationScale
        ),
        label = "menuScale"
    )

    val menuAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = ZenithMotion.defaultEffects(durationScale = durationScale),
        label = "menuAlpha"
    )

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .width(width)
                .height(height)
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
            shape = shape,
            color = containerColor,
            enabled = enabled,
            onClick = { }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                val rotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = ZenithMotion.scaledSpring(
                        dampingRatio = 0.85f,
                        baseStiffness = ZenithMotion.DEFAULT_SPATIAL_STIFFNESS,
                        durationScale = durationScale
                    ),
                    label = "Rotation"
                )

                ZenithIcon(
                    symbol = ZenithIcons.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = if (reduceMotion) (if (expanded) 180f else 0f) else rotation },
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .graphicsLayer {
                    scaleX = menuScale
                    scaleY = menuScale
                    alpha = menuAlpha
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .width(width + 40.dp),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(22.dp)
        ) {
                options.forEach { option ->
                    val isSelected = option.second == selectedOption

                    val backgroundColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.tertiary
                                      else Color.Transparent,
                        animationSpec = ZenithMotion.defaultEffects(durationScale = durationScale),
                        label = "itemBg"
                    )

                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onTertiary
                                      else MaterialTheme.colorScheme.onTertiaryContainer,
                        animationSpec = ZenithMotion.defaultEffects(durationScale = durationScale),
                        label = "itemContent"
                    )

                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn() + scaleIn(initialScale = 0.7f),
                                    exit = fadeOut() + scaleOut(targetScale = 0.7f)
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = contentColor
                                    )
                                }
                                if (isSelected) Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = option.first,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor
                                )
                            }
                        },
                        onClick = {
                            onOptionSelected(option.second)
                            expanded = false
                        },
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(backgroundColor)
                    )
                }
            }
        }
    }


@Composable
fun AppPickerItem(
    app: AppInfo,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    isSelected: Boolean = false,
    itemScale: Float = 1f,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    showCheckbox: Boolean = false,
    isTopApp: Boolean = false
) {
    Card(
        onClick = { onClick() },
        modifier = Modifier
            .fillMaxWidth()
            .scale(itemScale),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            supportingContent = {
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            leadingContent = {
                val iconSize = 44.dp
                val imageModel = "app-icon://${app.packageName}"
                val isWebsite = app.packageName.startsWith("zenith-web:")
                val shape = appIconShape(isWebsite)
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageModel)
                        .crossfade(400)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(iconSize)
                        .then(
                            if (isWebsite) Modifier.background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                shape
                            ) else Modifier
                        )
                        .clip(shape),
                    contentScale = ContentScale.Crop,
                    error = {
                        Box(
                            modifier = Modifier
                                .size(iconSize)
                                .clip(shape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = if (isWebsite) ZenithIcons.Language else ZenithIcons.Android,
                                contentDescription = null
                            )
                        }
                    }
                )
            },
            trailingContent = {
                if (showCheckbox) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            uncheckedColor = MaterialTheme.colorScheme.outline
                        )
                    )
                } else if (isTopApp) {
                    ZenithIcon(
                        symbol = ZenithIcons.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onConfirm) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { content() }
    )
}

@Composable
fun rememberAccessibilityServiceEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            enabled = withContext(Dispatchers.IO) { isAccessibilityServiceEnabled(context) }
        }
    }
    return enabled
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccessibilityWarningCard(
    modifier: Modifier = Modifier,
    title: String = "Accessibility Required",
    description: String = "Website blocking requires the Accessibility Service to be enabled.",
    actionLabel: String = "Enable"
) {
    val context = LocalContext.current
    Surface(
        onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.AccessibilityNew,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape
            ) {
                Text(
                    text = actionLabel,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

private val ConsumeVerticalNestedScroll = object : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = Offset(x = 0f, y = available.y)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        Velocity(x = 0f, y = available.y)
}

@Composable
internal fun resolveScrollFieldContainerColor(parentContainerColor: Color): Color {
    val defaultContainer = ScrollFieldDefaults.colors().containerColor
    return if (defaultContainer == parentContainerColor) {
        MaterialTheme.colorScheme.surface
    } else {
        defaultContainer
    }
}

private const val ZenithScrollFieldInfinitePages = 100_000

@Stable
class ZenithScrollFieldState(internal val pagerState: PagerState, val itemCount: Int) {
    init {
        require(itemCount > 0) { "itemCount must be greater than 0" }
    }

    var selectedOption: Int
        get() = if (itemCount > 0) pagerState.currentPage % itemCount else 0
        set(value) {
            if (itemCount > 0) {
                pagerState.requestScrollToPage(
                    calculateTargetPage(value.coerceIn(0, itemCount - 1))
                )
            }
        }

    suspend fun scrollToOption(option: Int) {
        val targetPage = calculateTargetPage(option.coerceIn(0, itemCount - 1))
        pagerState.scrollToPage(targetPage)
    }

    suspend fun animateScrollToOption(option: Int) {
        val targetPage = calculateTargetPage(option.coerceIn(0, itemCount - 1))
        pagerState.animateScrollToPage(targetPage)
    }

    private fun calculateTargetPage(option: Int): Int {
        val currentContextPage = pagerState.currentPage
        val currentOption = currentContextPage % itemCount
        val diff = option - currentOption
        return currentContextPage + diff
    }

    val targetOption: Int
        get() = if (itemCount > 0) pagerState.targetPage % itemCount else 0

    val isScrollInProgress: Boolean
        get() = pagerState.isScrollInProgress
}

@Composable
fun rememberZenithScrollFieldState(itemCount: Int, index: Int = 0): ZenithScrollFieldState {
    val initialPage = remember(itemCount, index) {
        val coercedIndex = if (itemCount > 0) index.coerceIn(0, itemCount - 1) else 0
        (ZenithScrollFieldInfinitePages / 2) - (ZenithScrollFieldInfinitePages / 2 % itemCount) + coercedIndex
    }
    val pagerState = rememberPagerState(initialPage = initialPage) { ZenithScrollFieldInfinitePages }
    return remember(pagerState, itemCount) { ZenithScrollFieldState(pagerState, itemCount) }
}

@Composable
internal fun rememberScrollFieldTypography(compact: Boolean): Typography {
    val base = MaterialTheme.typography
    return remember(base, compact) {
        val inactiveFontFamily = base.bodyLarge.fontFamily
        val activeFontFamily = base.displayLarge.fontFamily
        if (compact) {
            base.copy(
                displayLarge = base.displayLarge.copy(
                    fontFamily = activeFontFamily,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                displayLargeEmphasized = base.displayLarge.copy(
                    fontFamily = activeFontFamily,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                displayMedium = base.displayMedium.copy(
                    fontFamily = inactiveFontFamily,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Normal
                )
            )
        } else {
            base.copy(
                displayLarge = base.displayLarge.copy(
                    fontFamily = activeFontFamily,
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold
                ),
                displayLargeEmphasized = base.displayLarge.copy(
                    fontFamily = activeFontFamily,
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold
                ),
                displayMedium = base.displayMedium.copy(
                    fontFamily = inactiveFontFamily,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Normal
                )
            )
        }
    }
}

@Composable
internal fun rememberTimePickerScrollTypography(): Typography {
    val base = MaterialTheme.typography
    return remember(base) {
        val inactiveFontFamily = base.bodyLarge.fontFamily
        val activeFontFamily = base.displayLarge.fontFamily
        base.copy(
            displayLarge = base.displayLarge.copy(
                fontFamily = activeFontFamily,
                fontSize = 48.sp,
                lineHeight = 54.sp,
                fontWeight = FontWeight.Bold
            ),
            displayLargeEmphasized = base.displayLarge.copy(
                fontFamily = activeFontFamily,
                fontSize = 48.sp,
                lineHeight = 54.sp,
                fontWeight = FontWeight.Bold
            ),
            displayMedium = base.displayMedium.copy(
                fontFamily = inactiveFontFamily,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Normal
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZenithScrollField(
    state: ZenithScrollFieldState,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    parentContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    showContainer: Boolean = true,
    compact: Boolean = false,
    itemHeight: Dp = if (compact) 24.dp else 32.dp,
    valueOffset: Int = 0,
    fieldAccessibilityDescription: (index: Int) -> String = { index -> (index + valueOffset).toString() }
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state) {
        snapshotFlow { state.selectedOption }
            .distinctUntilChanged()
            .drop(1)
            .collect {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
    }

    val containerColor = if (showContainer) {
        resolveScrollFieldContainerColor(parentContainerColor)
    } else {
        Color.Transparent
    }
    val colors = ScrollFieldDefaults.colors(
        containerColor = containerColor,
        disabledContainerColor = if (showContainer) Color.Unspecified else Color.Transparent
    )
    val containerShape = if (showContainer) ScrollFieldDefaults.shape else RectangleShape
    val fieldTypography = rememberScrollFieldTypography(compact = compact)
    val interactionSource = remember { MutableInteractionSource() }
    val isPagerFocused by interactionSource.collectIsFocusedAsState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    val minVal = valueOffset
    val maxVal = valueOffset + state.itemCount - 1
    val maxDigits = maxVal.toString().length.coerceAtLeast(2)

    var isEditing by remember { mutableStateOf(false) }
    var hasReceivedFocus by remember { mutableStateOf(false) }
    var textFieldValue by remember { mutableStateOf(TextFieldValue("")) }

    val fadeEdgeStrength by animateFloatAsState(
        targetValue = if (!showContainer && !isEditing && !isPagerFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "scrollFieldEdgeFade"
    )

    fun enterEditMode() {
        if (!enabled) return
        val currentText = (state.selectedOption + valueOffset).toString()
        textFieldValue = TextFieldValue(
            text = currentText,
            selection = TextRange(0, currentText.length)
        )
        hasReceivedFocus = false
        isEditing = true
    }

    fun commitEdit() {
        if (!isEditing) return
        val parsed = textFieldValue.text.toIntOrNull()
        if (parsed != null) {
            val clamped = parsed.coerceIn(minVal, maxVal)
            val targetIndex = (clamped - valueOffset).coerceIn(0, state.itemCount - 1)
            scope.launch { state.scrollToOption(targetIndex) }
        }
        isEditing = false
        hasReceivedFocus = false
        keyboardController?.hide()
    }

    LaunchedEffect(enabled) {
        if (!enabled && isEditing) {
            isEditing = false
            hasReceivedFocus = false
        }
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    MaterialTheme(
        motionScheme = MotionScheme.expressive(),
        typography = fieldTypography
    ) {
        Box(modifier = Modifier.nestedScroll(ConsumeVerticalNestedScroll)) {
            if (isEditing) {
                Box(
                    modifier = modifier
                        .then(
                            if (showContainer) {
                                Modifier.background(
                                    color = colors.containerColor,
                                    shape = ScrollFieldDefaults.shape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = ScrollFieldDefaults.shape
                        )
                        .clip(ScrollFieldDefaults.shape),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { next ->
                            if (next.text.all { it.isDigit() } && next.text.length <= maxDigits) {
                                textFieldValue = next
                            }
                        },
                        textStyle = fieldTypography.displayLargeEmphasized.copy(
                            textAlign = TextAlign.Center,
                            color = colors.selectedContentColor
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                commitEdit()
                                focusManager.clearFocus()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .focusRequester(focusRequester)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    hasReceivedFocus = true
                                } else if (hasReceivedFocus) {
                                    commitEdit()
                                }
                            }
                    )
                }
            } else {
                VerticalPager(
                    state = state.pagerState,
                    userScrollEnabled = enabled,
                    modifier = modifier
                        .clip(containerShape)
                        .then(
                            if (fadeEdgeStrength > 0.001f) {
                                Modifier
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        val edgeAlpha = (1f - fadeEdgeStrength).coerceIn(0f, 1f)
                                        val midAlpha = (1f - 0.45f * fadeEdgeStrength).coerceIn(0f, 1f)
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.00f to Color.Black.copy(alpha = edgeAlpha),
                                                0.10f to Color.Black.copy(alpha = midAlpha),
                                                0.24f to Color.Black,
                                                0.76f to Color.Black,
                                                0.90f to Color.Black.copy(alpha = midAlpha),
                                                1.00f to Color.Black.copy(alpha = edgeAlpha)
                                            ),
                                            blendMode = BlendMode.DstIn
                                        )
                                    }
                            } else {
                                Modifier
                            }
                        )
                        .indication(
                            interactionSource,
                            ripple(focusRingShape = ScrollFieldDefaults.shape)
                        )
                        .then(
                            if (showContainer) {
                                Modifier.background(
                                    color = if (enabled) colors.containerColor else colors.disabledContainerColor,
                                    shape = ScrollFieldDefaults.shape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .onKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    val nextPage = state.pagerState.targetPage + 1
                                    scope.launch { state.pagerState.animateScrollToPage(nextPage) }
                                    true
                                }
                                Key.DirectionUp -> {
                                    val nextPage = state.pagerState.targetPage - 1
                                    scope.launch { state.pagerState.animateScrollToPage(nextPage) }
                                    true
                                }
                                Key.Enter, Key.NumPadEnter -> {
                                    enterEditMode()
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusable(interactionSource = interactionSource, enabled = enabled)
                        .clearAndSetSemantics {
                            this.contentDescription = contentDescription
                            stateDescription = fieldAccessibilityDescription(state.targetOption)
                            progressBarRangeInfo = ProgressBarRangeInfo(
                                current = state.pagerState.targetPage.toFloat(),
                                range = 0f..(ZenithScrollFieldInfinitePages - 1).toFloat(),
                                steps = ZenithScrollFieldInfinitePages - 2
                            )
                            setProgress { targetValue ->
                                val targetPage = targetValue.roundToInt()
                                if (targetPage != state.pagerState.targetPage) {
                                    scope.launch { state.pagerState.animateScrollToPage(targetPage) }
                                    true
                                } else {
                                    false
                                }
                            }
                        },
                    pageSize = PageSize.Fixed(itemHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    snapPosition = SnapPosition.Center
                ) { page ->
                    val index = page % state.itemCount
                    val isSelected = state.pagerState.currentPage == page
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .focusProperties { canFocus = false }
                            .clickable(
                                enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (isSelected && !state.isScrollInProgress) {
                                    enterEditMode()
                                } else {
                                    scope.launch { state.animateScrollToOption(index) }
                                }
                            }
                            .semantics { selected = isSelected }
                            .wrapContentHeight(unbounded = true),
                        contentAlignment = Alignment.Center
                    ) {
                        ScrollFieldDefaults.Item(
                            index = index + valueOffset,
                            selected = isSelected,
                            enabled = enabled,
                            colors = colors
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun rememberIs24HourFormat(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var is24Hour by remember(context) { mutableStateOf(DateTimeUtils.is24HourFormat(context)) }
    LaunchedEffect(lifecycleOwner, context) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            is24Hour = DateTimeUtils.is24HourFormat(context)
        }
    }
    return is24Hour
}

@Composable
fun ZenithTimeDisplayCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZenithVibrantTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    is24Hour: Boolean = rememberIs24HourFormat(),
    confirmText: String = "OK",
    dismissText: String = "Cancel",
    initialMode: TimePickerDisplayMode = TimePickerDisplayMode.Scroll,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = is24Hour
    )
    var displayMode by remember { mutableStateOf(initialMode) }
    val pickerTypography = rememberTimePickerScrollTypography()
    val scheme = MaterialTheme.colorScheme
    val isZenithExpressive = scheme.surfaceContainer == scheme.surfaceContainerLowest
    val dialogContainerColor = if (isZenithExpressive) {
        scheme.surface
    } else {
        TimePickerDialogDefaults.vibrantContainerColor
    }
    val fieldSurfaceColor = if (isZenithExpressive) {
        scheme.surfaceContainerLow
    } else {
        scheme.surfaceContainerLowest
    }

    val vibrantPickerColors = TimePickerDefaults.vibrantColors(
        clockDialColor = fieldSurfaceColor,
        containerColor = dialogContainerColor,
        periodSelectorContainerColor = fieldSurfaceColor,
        timeSelectorContainerColor = fieldSurfaceColor,
        timeSelectorSelectedContainerColor = if (isZenithExpressive) scheme.primaryContainer else fieldSurfaceColor,
        timeSelectorSelectedContentColor = if (isZenithExpressive) scheme.onPrimaryContainer else scheme.primary
    )
    val vibrantInputColors = TimeInputDefaults.vibrantColors(
        containerColor = dialogContainerColor,
        periodSelectorContainerColor = fieldSurfaceColor,
        timeTextFieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = fieldSurfaceColor,
            unfocusedContainerColor = fieldSurfaceColor,
            focusedTextColor = scheme.primary,
            unfocusedTextColor = scheme.onSurface,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = Color.Transparent,
            errorContainerColor = scheme.errorContainer,
            errorBorderColor = scheme.error
        )
    )

    MaterialTheme(
        motionScheme = MotionScheme.expressive(),
        typography = pickerTypography
    ) {
        VibrantTimePickerDialog(
            onDismissRequest = onDismiss,
            containerColor = dialogContainerColor,
            confirmButton = {
                TextButton(
                    enabled = pickerState.isInputValid,
                    onClick = { onConfirm(pickerState.hour, pickerState.minute) }
                ) {
                    Text(
                        text = confirmText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = dismissText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            modeToggleButton = {
                TimePickerDialogDefaults.ScrollDisplayModeToggle(
                    onDisplayModeChange = {
                        displayMode = if (displayMode == TimePickerDisplayMode.Scroll) {
                            TimePickerDisplayMode.Input
                        } else {
                            TimePickerDisplayMode.Scroll
                        }
                    },
                    displayMode = displayMode
                )
            }
        ) {
            if (displayMode == TimePickerDisplayMode.Input) {
                TimeInput(
                    state = pickerState,
                    shapes = TimePickerDefaults.shapes(),
                    colors = vibrantInputColors
                )
            } else {
                TimeScroll(
                    state = pickerState,
                    shapes = TimePickerDefaults.shapes(),
                    colors = vibrantPickerColors
                )
            }
        }
    }
}
