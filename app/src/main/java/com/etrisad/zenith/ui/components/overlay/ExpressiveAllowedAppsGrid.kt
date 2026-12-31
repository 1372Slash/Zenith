package com.etrisad.zenith.ui.components.overlay

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.etrisad.zenith.ui.components.ZenithGroupedCardDefaults
import com.etrisad.zenith.ui.components.focus.PreferenceCategory

data class ExpressiveAllowedApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val AllowedAppIconPolygons by lazy {
    listOf(
        MaterialShapes.Cookie4Sided,
        MaterialShapes.Arch,
        MaterialShapes.Sunny,
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Gem,
        MaterialShapes.Cookie7Sided,
        MaterialShapes.Slanted,
        MaterialShapes.Flower,
        MaterialShapes.Pentagon,
        MaterialShapes.Cookie9Sided,
        MaterialShapes.PuffyDiamond,
        MaterialShapes.Clover8Leaf,
        MaterialShapes.Cookie6Sided,
        MaterialShapes.VerySunny,
        MaterialShapes.Cookie12Sided,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun expressiveAppIconShape(position: Int): Shape =
    AllowedAppIconPolygons[position.mod(AllowedAppIconPolygons.size)].toShape()

/**
 * Computes 2D CardGrouped corner radii for a cell inside a grouped grid:
 * outer corners of the grid use [ZenithGroupedCardDefaults.OuterRadius] (24.dp),
 * and interior corners use [ZenithGroupedCardDefaults.InnerRadius] (6.dp).
 */
private fun groupedGridCellShape(
    rowIndex: Int,
    lastRowIndex: Int,
    colIndex: Int,
    lastColInRow: Int
): RoundedCornerShape {
    val outer = ZenithGroupedCardDefaults.OuterRadius
    val inner = ZenithGroupedCardDefaults.InnerRadius
    val isTopRow = rowIndex == 0
    val isBottomRow = rowIndex == lastRowIndex
    val isStartCol = colIndex == 0
    val isEndCol = colIndex == lastColInRow
    return RoundedCornerShape(
        topStart = if (isTopRow && isStartCol) outer else inner,
        topEnd = if (isTopRow && isEndCol) outer else inner,
        bottomStart = if (isBottomRow && isStartCol) outer else inner,
        bottomEnd = if (isBottomRow && isEndCol) outer else inner
    )
}

@Composable
fun ExpressiveAllowedAppsGrid(
    allowedApps: List<ExpressiveAllowedApp>,
    onLaunchAllowedApp: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Allowed Apps",
    columns: Int = 3
) {
    if (allowedApps.isEmpty()) return

    val rows = remember(allowedApps, columns) { allowedApps.chunked(columns) }
    val lastRowIndex = rows.lastIndex

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            PreferenceCategory(title = title)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ZenithGroupedCardDefaults.ItemSpacing)
        ) {
            rows.forEachIndexed { rowIndex, rowApps ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ZenithGroupedCardDefaults.ItemSpacing)
                ) {
                    rowApps.forEachIndexed { colIndex, app ->
                        val globalPosition = rowIndex * columns + colIndex
                        val cardShape = groupedGridCellShape(
                            rowIndex = rowIndex,
                            lastRowIndex = lastRowIndex,
                            colIndex = colIndex,
                            lastColInRow = rowApps.lastIndex
                        )
                        val iconBadgeShape = expressiveAppIconShape(globalPosition)
                        val bitmap = remember(app.packageName) {
                            try {
                                app.icon?.toBitmap(width = 112, height = 112)?.asImageBitmap()
                            } catch (_: Exception) {
                                null
                            }
                        }

                        Card(
                            onClick = { onLaunchAllowedApp(app.packageName) },
                            shape = cardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = iconBadgeShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (bitmap != null) {
                                            Image(
                                                bitmap = bitmap,
                                                contentDescription = app.label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        } else {
                                            Text(
                                                text = app.label.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    repeat(columns - rowApps.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
