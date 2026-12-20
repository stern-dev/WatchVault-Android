package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VaultAmbientOrbPrimary
import com.example.ui.theme.VaultAmbientOrbSecondary
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultGlassElevatedBottom
import com.example.ui.theme.VaultGlassElevatedTop
import com.example.ui.theme.VaultGlassFillBottom
import com.example.ui.theme.VaultGlassFillTop
import com.example.ui.theme.VaultGlassSpecularEnd
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultSurface

@Composable
fun AmbientGlassBackdrop(
    modifier: Modifier = Modifier,
    showBottomGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = VaultBackground
    val primaryOrb = VaultAmbientOrbPrimary
    val secondaryOrb = VaultAmbientOrbSecondary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val topOrbCenter = Offset(x = size.width * 0.16f, y = size.height * 0.10f)
                    val topOrbRadius = size.maxDimension * 0.54f
                    val topBrush = Brush.radialGradient(
                        colors = listOf(primaryOrb, primaryOrb.copy(alpha = primaryOrb.alpha * 0.35f), Color.Transparent),
                        center = topOrbCenter,
                        radius = topOrbRadius
                    )

                    val midOrbCenter = Offset(x = size.width * 0.88f, y = size.height * 0.36f)
                    val midOrbRadius = size.maxDimension * 0.58f
                    val midBrush = Brush.radialGradient(
                        colors = listOf(secondaryOrb, secondaryOrb.copy(alpha = secondaryOrb.alpha * 0.3f), Color.Transparent),
                        center = midOrbCenter,
                        radius = midOrbRadius
                    )

                    val lowerOrbCenter = Offset(x = size.width * 0.28f, y = size.height * 0.86f)
                    val lowerOrbRadius = size.maxDimension * 0.52f
                    val lowerBrush = if (showBottomGlow) {
                        Brush.radialGradient(
                            colors = listOf(
                                primaryOrb.copy(alpha = primaryOrb.alpha * 0.72f),
                                secondaryOrb.copy(alpha = secondaryOrb.alpha * 0.25f),
                                Color.Transparent
                            ),
                            center = lowerOrbCenter,
                            radius = lowerOrbRadius
                        )
                    } else null

                    onDrawBehind {
                        drawCircle(brush = topBrush, radius = topOrbRadius, center = topOrbCenter)
                        drawCircle(brush = midBrush, radius = midOrbRadius, center = midOrbCenter)
                        if (lowerBrush != null) {
                            drawCircle(brush = lowerBrush, radius = lowerOrbRadius, center = lowerOrbCenter)
                        }
                    }
                }
        )
        content()
    }
}

@Composable
fun glassSpecularBorder(
    width: Dp = 1.dp,
    accentGlow: Color? = null
): BorderStroke {
    val start = accentGlow ?: VaultGlassSpecularStart
    val mid = accentGlow?.copy(alpha = accentGlow.alpha * 0.45f) ?: VaultGlassSpecularStart.copy(alpha = 0.20f)
    val end = accentGlow?.copy(alpha = accentGlow.alpha * 0.6f) ?: VaultGlassSpecularEnd
    return BorderStroke(
        width = width,
        brush = Brush.linearGradient(colors = listOf(start, mid, end))
    )
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    elevated: Boolean = false,
    tintColor: Color? = null,
    borderOverride: BorderStroke? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val topColor = tintColor?.copy(alpha = 0.24f) ?: if (elevated) VaultGlassElevatedTop else VaultGlassFillTop
    val bottomColor = tintColor?.copy(alpha = 0.14f) ?: if (elevated) VaultGlassElevatedBottom else VaultGlassFillBottom
    val border = borderOverride ?: glassSpecularBorder()

    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        border = border,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .background(Brush.verticalGradient(colors = listOf(topColor, bottomColor)))
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = if (elevated) 0.08f else 0.06f),
                            0.22f to Color.Transparent,
                            1.0f to Color.Transparent
                        )
                    )
                ),
            content = content
        )
    }
}

@Composable
fun GlassSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    elevated: Boolean = false,
    tintColor: Color? = null,
    borderOverride: BorderStroke? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val topColor = tintColor?.copy(alpha = 0.24f) ?: if (elevated) VaultGlassElevatedTop else VaultGlassFillTop
    val bottomColor = tintColor?.copy(alpha = 0.14f) ?: if (elevated) VaultGlassElevatedBottom else VaultGlassFillBottom
    val border = borderOverride ?: glassSpecularBorder()

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        border = border,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .background(Brush.verticalGradient(colors = listOf(topColor, bottomColor)))
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = if (elevated) 0.08f else 0.06f),
                            0.22f to Color.Transparent,
                            1.0f to Color.Transparent
                        )
                    )
                ),
            content = content
        )
    }
}

@Composable
fun FrostedSheetDragHandle() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            VaultGlassSpecularStart,
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .padding(top = 12.dp, bottom = 14.dp)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(VaultGlassSpecularStart)
        )
    }
}

@Composable
fun frostedSheetContainerColor(): Color = VaultSurface.copy(alpha = 0.92f)

@Composable
fun frostedDialogContainerColor(): Color = VaultSurface.copy(alpha = 0.94f)

@Composable
fun frostedScrimColor(): Color = Color.Black.copy(alpha = 0.58f)

@Composable
fun frostedBarBrush(
    topAlpha: Float = 0.86f,
    bottomAlpha: Float = 0.72f
): Brush = Brush.verticalGradient(
    colors = listOf(
        VaultSurface.copy(alpha = topAlpha),
        VaultSurface.copy(alpha = bottomAlpha)
    )
)

@Composable
fun FrostedHairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        VaultGlassSpecularEnd,
                        VaultGlassSpecularStart,
                        VaultGlassSpecularEnd
                    )
                )
            )
    )
}
