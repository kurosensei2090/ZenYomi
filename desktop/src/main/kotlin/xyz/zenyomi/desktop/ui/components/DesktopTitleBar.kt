package xyz.zenyomi.desktop.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import xyz.zenyomi.desktop.data.DesktopPaths

@Composable
fun WindowScope.DesktopTitleBar(
    logoBitmap: ImageBitmap?,
    title: String,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().height(28.dp),
    ) {
        if (DesktopPaths.isMac) {
            MacTitleBarContent(
                logoBitmap = logoBitmap,
                title = title,
                isMaximized = isMaximized,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose,
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WindowDraggableArea(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = title,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                TitleBarButton(
                    icon = Icons.Default.Minimize,
                    contentDescription = "Minimize",
                    isClose = false,
                    onClick = onMinimize,
                )
                TitleBarMaximizeButton(
                    isMaximized = isMaximized,
                    onClick = onToggleMaximize,
                )
                TitleBarButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    isClose = true,
                    onClick = onClose,
                )
            }
        }
    }
}

@Composable
private fun WindowScope.MacTitleBarContent(
    logoBitmap: ImageBitmap?,
    title: String,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    val groupInteraction = remember { MutableInteractionSource() }
    val showSymbols by groupInteraction.collectIsHoveredAsState()

    Box(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
    ) {
        WindowDraggableArea(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap,
                        contentDescription = title,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .hoverable(groupInteraction),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MacTrafficLightButton(
                color = Color(0xFFFF5F57),
                pressedColor = Color(0xFFE0443E),
                icon = Icons.Default.Close,
                symbolTint = Color(0xFF4D0000),
                contentDescription = "Close",
                showSymbol = showSymbols,
                onClick = onClose,
            )
            MacTrafficLightButton(
                color = Color(0xFFFEBC2E),
                pressedColor = Color(0xFFDDA01D),
                icon = Icons.Default.Remove,
                symbolTint = Color(0xFF6B4500),
                contentDescription = "Minimize",
                showSymbol = showSymbols,
                onClick = onMinimize,
            )
            MacTrafficLightButton(
                color = Color(0xFF28C840),
                pressedColor = Color(0xFF1FA634),
                icon = Icons.Default.Add,
                symbolTint = Color(0xFF004D0E),
                contentDescription = if (isMaximized) "Restore" else "Maximize",
                showSymbol = showSymbols,
                onClick = onToggleMaximize,
            )
        }
    }
}

@Composable
private fun MacTrafficLightButton(
    color: Color,
    pressedColor: Color,
    icon: ImageVector,
    symbolTint: Color,
    contentDescription: String,
    showSymbol: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val dotColor by animateColorAsState(
        targetValue = if (isPressed) pressedColor else color,
        animationSpec = tween(durationMillis = 120),
    )

    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(dotColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (showSymbol) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = symbolTint,
                modifier = Modifier.size(8.dp),
            )
        }
    }
}

@Composable
private fun TitleBarMaximizeButton(
    isMaximized: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val bgColor by animateColorAsState(
        targetValue = if (isHovered) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 150),
    )
    val tint by animateColorAsState(
        targetValue = if (isHovered) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 150),
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.85f
            isHovered -> 1.08f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
    )

    Box(
        modifier = Modifier
            .width(40.dp)
            .fillMaxHeight()
            .hoverable(interactionSource)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = isMaximized,
            animationSpec = tween(durationMillis = 160),
        ) { maximized ->
            Icon(
                imageVector = if (maximized) Icons.Default.FilterNone else Icons.Default.CropSquare,
                contentDescription = if (maximized) "Restore" else "Maximize",
                tint = tint,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale),
            )
        }
    }
}

@Composable
private fun TitleBarButton(
    icon: ImageVector,
    contentDescription: String,
    isClose: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val bgColor by animateColorAsState(
        targetValue = when {
            isClose && isPressed -> Color(0xFFC42B1C)
            isClose && isHovered -> Color(0xFFE81123)
            isPressed -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
            isHovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 150),
    )
    val tint by animateColorAsState(
        targetValue = when {
            isClose && (isHovered || isPressed) -> Color.White
            isHovered -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 150),
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.85f
            isHovered -> 1.08f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
    )

    Box(
        modifier = Modifier
            .width(40.dp)
            .fillMaxHeight()
            .hoverable(interactionSource)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale),
        )
    }
}
