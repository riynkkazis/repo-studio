package app.riynkk.repostudio.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.AppScreen
import app.riynkk.repostudio.data.DiffLine
import app.riynkk.repostudio.data.DiffType
import app.riynkk.repostudio.ui.theme.StudioColors

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xE0192030), Color(0xEB101520))
                )
            )
            .border(1.dp, StudioColors.Border, RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun GradientActionButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgBrush = if (enabled) {
        Brush.horizontalGradient(listOf(StudioColors.Cyan, StudioColors.Indigo))
    } else {
        Brush.horizontalGradient(listOf(StudioColors.SurfaceElevated, StudioColors.SurfaceElevated))
    }
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgBrush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) StudioColors.DarkOnAccent else StudioColors.TextDim,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = if (enabled) StudioColors.DarkOnAccent else StudioColors.TextDim,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
fun FloatingBottomNav(
    currentScreen: AppScreen,
    stagedCount: Int,
    onSelect: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple(AppScreen.HOME, Icons.Rounded.Home, "Home"),
        Triple(AppScreen.EDITOR, Icons.Rounded.Code, "Editor"),
        Triple(AppScreen.STUDIOS, Icons.Rounded.AutoAwesome, "Studio"),
        Triple(AppScreen.GIT, Icons.Rounded.Source, "Git"),
        Triple(AppScreen.MORE, Icons.Rounded.MoreHoriz, "More")
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xEC131823))
            .border(1.dp, Color(0x3094A3B8), RoundedCornerShape(32.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (screen, icon, label) ->
            val active = screen == currentScreen
            val contentColor by animateColorAsState(
                if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted,
                label = "navColor"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        if (active) Brush.horizontalGradient(listOf(StudioColors.Cyan, StudioColors.Violet))
                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable { onSelect(screen) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        if (screen == AppScreen.GIT && stagedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-4).dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(StudioColors.Rose),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (stagedCount > 9) "9+" else stagedCount.toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun StatusToastBanner(
    statusMessage: String?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = !statusMessage.isNullOrBlank() || !errorMessage.isNullOrBlank()
    val isError = !errorMessage.isNullOrBlank()
    val message = if (isError) errorMessage.orEmpty() else statusMessage.orEmpty()

    LaunchedEffect(statusMessage, errorMessage) {
        if (visible) {
            delay(if (isError) 6_000L else 3_000L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isError) Color(0xE63B1320) else Color(0xE6102A3A))
                .border(
                    1.dp,
                    if (isError) StudioColors.Rose else StudioColors.Cyan,
                    RoundedCornerShape(14.dp)
                )
                .clickable { onDismiss() }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                color = StudioColors.TextPrimary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Tutup",
                color = if (isError) StudioColors.Rose else StudioColors.Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DiffBlock(diffLines: List<DiffLine>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A0D14))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (diffLines.isEmpty()) {
            Text(
                text = "Tidak ada perbedaan baris yang ditampilkan.",
                color = StudioColors.TextMuted,
                fontSize = 11.sp
            )
        } else {
            diffLines.forEach { line ->
                val bg = when (line.type) {
                    DiffType.ADDED -> Color(0x2234D399)
                    DiffType.REMOVED -> Color(0x22FB7185)
                    DiffType.CONTEXT -> Color.Transparent
                }
                val fg = when (line.type) {
                    DiffType.ADDED -> StudioColors.Emerald
                    DiffType.REMOVED -> StudioColors.Rose
                    DiffType.CONTEXT -> StudioColors.TextMuted
                }
                val prefix = when (line.type) {
                    DiffType.ADDED -> "+ "
                    DiffType.REMOVED -> "- "
                    DiffType.CONTEXT -> "  "
                }
                Text(
                    text = "${line.lineNumber ?: ""}: $prefix${line.text}",
                    color = fg,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(bg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
