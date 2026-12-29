package app.riynkk.repostudio.ui.components

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.riynkk.repostudio.data.AnimationPreviewData
import app.riynkk.repostudio.data.AssetEngine
import app.riynkk.repostudio.data.AssetItem
import app.riynkk.repostudio.data.AssetKind
import app.riynkk.repostudio.data.ShapePreviewData
import app.riynkk.repostudio.data.VectorPreviewData
import app.riynkk.repostudio.ui.theme.StudioColors
import java.nio.ByteBuffer

@Composable
fun AssetPreviewDialog(
    asset: AssetItem,
    binaryBytes: ByteArray?,
    textContent: String?,
    references: List<String>,
    projectBuffers: Map<String, String> = emptyMap(),
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onReplace: () -> Unit,
    onOpenInEditor: (() -> Unit)?
) {
    var showSource by remember(asset.path) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(StudioColors.ObsidianBg)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        asset.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = StudioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val dim = if (asset.widthPx != null && asset.heightPx != null) " · ${asset.widthPx}×${asset.heightPx}px" else ""
                    Text(
                        "${asset.format} · ${asset.sizeBytes} B$dim",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.Cyan
                    )
                }
                if (textContent != null) {
                    IconButton(onClick = { showSource = !showSource }) {
                        Icon(
                            Icons.Rounded.Code,
                            contentDescription = "Lihat sumber",
                            tint = if (showSource) StudioColors.Cyan else StudioColors.TextMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = StudioColors.TextMuted)
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 300.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = StudioColors.Cyan, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("Mengunduh aset dari GitHub...", fontSize = 11.sp, color = StudioColors.TextMuted)
                    }
                } else if (showSource && textContent != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0F1A))
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            textContent.take(8000),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextPrimary,
                            lineHeight = 14.sp
                        )
                    }
                } else if (errorMessage != null && binaryBytes == null && textContent == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Gagal memuat aset: $errorMessage",
                            fontSize = 11.sp,
                            color = StudioColors.Rose
                        )
                        if (onRetry != null) {
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.Cyan)
                                    .clickable(onClick = onRetry)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text("Coba Lagi", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.DarkOnAccent)
                            }
                        }
                    }
                } else {
                    CheckerboardBackground(modifier = Modifier.fillMaxSize())
                    when (asset.kind) {
                        AssetKind.PNG, AssetKind.JPEG, AssetKind.WEBP -> RasterPreview(binaryBytes)
                        AssetKind.GIF -> GifPreview(binaryBytes)
                        AssetKind.VECTOR_XML -> {
                            val colorMap = remember(asset.path, projectBuffers) {
                                AssetEngine.resolveColorMap(projectBuffers, preferNight = asset.path.contains("night"))
                            }
                            val vec = remember(textContent, colorMap) { textContent?.let { AssetEngine.parseVectorPreview(it, colorMap) } }
                            if (vec != null && vec.paths.isNotEmpty()) {
                                VectorXmlCanvasPreview(vec)
                            } else {
                                FallbackInfoPreview("Pratinjau vektor belum dapat dirender; ketuk ikon kode untuk melihat XML.")
                            }
                        }
                        AssetKind.ANIMATION_XML -> {
                            val colorMap = remember(asset.path, projectBuffers) {
                                AssetEngine.resolveColorMap(projectBuffers, preferNight = asset.path.contains("night"))
                            }
                            val anim = remember(textContent) { textContent?.let { AssetEngine.parseAnimationPreview(it) } }
                            val embeddedVec = remember(textContent, colorMap) { textContent?.let { AssetEngine.parseVectorPreview(it, colorMap) } }
                            if (anim != null) {
                                AnimationXmlLivePreview(anim, embeddedVec)
                            } else {
                                FallbackInfoPreview("File animasi XML")
                            }
                        }
                        AssetKind.SPLASH_XML, AssetKind.SHAPE_XML, AssetKind.XML_DRAWABLE -> {
                            val colorMap = remember(asset.path, projectBuffers) {
                                AssetEngine.resolveColorMap(projectBuffers, preferNight = asset.path.contains("night"))
                            }
                            val shape = remember(textContent, colorMap) { textContent?.let { AssetEngine.parseShapePreview(it, colorMap) } }
                            if (shape != null) {
                                ShapeOrSplashPreview(shape, isSplash = asset.kind == AssetKind.SPLASH_XML)
                            } else {
                                FallbackInfoPreview("Drawable XML (${asset.format}). Ketuk ikon kode untuk melihat isi.")
                            }
                        }
                        AssetKind.LOTTIE_JSON -> {
                            LottieMetadataPreview(textContent.orEmpty())
                        }
                        AssetKind.SVG -> {
                            FallbackInfoPreview("SVG tidak dapat dirender langsung sebagai Android drawable.\nKetuk ikon kode untuk melihat sumber SVG.")
                        }
                        AssetKind.OTHER -> {
                            FallbackInfoPreview("Format ${asset.format} tidak memiliki pratinjau visual.")
                        }
                    }
                }
            }

            if (asset.warning != null) {
                Spacer(Modifier.height(8.dp))
                Text(asset.warning, fontSize = 10.sp, color = StudioColors.Amber)
            }

            Spacer(Modifier.height(8.dp))
            Text(
                asset.path,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = StudioColors.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (references.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Direferensikan di ${references.size} file: ${references.take(3).joinToString { it.substringAfterLast('/') }}",
                    fontSize = 10.sp,
                    color = StudioColors.Emerald,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.Cyan)
                        .clickable(onClick = onReplace)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SwapHoriz, null, tint = StudioColors.DarkOnAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ganti Aset", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioColors.DarkOnAccent)
                    }
                }
                if (onOpenInEditor != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.SurfaceElevated)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenInEditor)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Edit, null, tint = StudioColors.TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka Editor", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssetMiniThumbnail(
    asset: AssetItem,
    binaryBytes: ByteArray?,
    textContent: String?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(asset.path, binaryBytes) {
        if (binaryBytes != null && asset.kind in setOf(AssetKind.PNG, AssetKind.JPEG, AssetKind.WEBP, AssetKind.GIF)) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeByteArray(binaryBytes, 0, binaryBytes.size, opts)?.asImageBitmap()
            }.getOrNull()
        } else null
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF141B29))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> Image(bitmap = bitmap, contentDescription = asset.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            asset.kind == AssetKind.VECTOR_XML -> {
                val vec = remember(textContent) { textContent?.let { AssetEngine.parseVectorPreview(it) } }
                if (vec != null && vec.paths.isNotEmpty()) {
                    VectorXmlCanvasPreview(vec, modifier = Modifier.size(28.dp))
                } else {
                    Icon(Icons.Rounded.Image, null, tint = StudioColors.Cyan, modifier = Modifier.size(18.dp))
                }
            }
            asset.kind == AssetKind.ANIMATION_XML || asset.kind == AssetKind.LOTTIE_JSON -> {
                Icon(Icons.Rounded.Animation, null, tint = StudioColors.Violet, modifier = Modifier.size(18.dp))
            }
            else -> Icon(Icons.Rounded.Image, null, tint = StudioColors.Cyan, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val step = 18f
        val light = Color(0xFF232938)
        val dark = Color(0xFF181D28)
        val cols = (size.width / step).toInt() + 1
        val rows = (size.height / step).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) light else dark,
                    topLeft = Offset(c * step, r * step),
                    size = Size(step, step)
                )
            }
        }
    }
}

@Composable
private fun RasterPreview(bytes: ByteArray?) {
    val bmp = remember(bytes) {
        bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = "Pratinjau gambar",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        )
    } else {
        FallbackInfoPreview("Gambar tidak dapat didekode (file mungkin kosong atau belum diunduh penuh).")
    }
}

@Composable
private fun GifPreview(bytes: ByteArray?) {
    if (bytes == null || bytes.isEmpty()) {
        FallbackInfoPreview("File GIF kosong.")
        return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            factory = { ctx ->
                ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
            },
            update = { view ->
                runCatching {
                    val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                    val drawable = ImageDecoder.decodeDrawable(source)
                    view.setImageDrawable(drawable)
                    if (drawable is AnimatedImageDrawable) drawable.start()
                }.onFailure {
                    val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                    view.setImageBitmap(bmp)
                }
            }
        )
    } else {
        RasterPreview(bytes)
    }
}

@Composable
private fun VectorXmlCanvasPreview(vec: VectorPreviewData, modifier: Modifier = Modifier.size(160.dp)) {
    val parsedPaths = remember(vec) {
        vec.paths.mapNotNull { spec ->
            runCatching {
                Triple(
                    PathParser().parsePathString(spec.pathData).toPath(),
                    parseAndroidColor(spec.fillColorHex),
                    Pair(parseAndroidColor(spec.strokeColorHex), spec.strokeWidth)
                )
            }.getOrNull()
        }
    }
    Canvas(modifier = modifier.padding(12.dp)) {
        val sx = size.width / vec.viewportWidth.coerceAtLeast(1f)
        val sy = size.height / vec.viewportHeight.coerceAtLeast(1f)
        val s = minOf(sx, sy)
        val dx = (size.width - vec.viewportWidth * s) / 2f
        val dy = (size.height - vec.viewportHeight * s) / 2f
        translate(left = dx, top = dy) {
            scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
                for ((path, fill, strokePair) in parsedPaths) {
                    if (fill != null) drawPath(path = path, color = fill)
                    if (strokePair.first != null && strokePair.second > 0f) {
                        strokePair.first?.let { sc -> drawPath(path = path, color = sc, style = Stroke(width = strokePair.second)) }
                    }
                    if (fill == null && strokePair.first == null) {
                        drawPath(path = path, color = StudioColors.Cyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapeOrSplashPreview(shape: ShapePreviewData, isSplash: Boolean) {
    val solid = parseAndroidColor(shape.solidColorHex)
    val start = parseAndroidColor(shape.startColorHex)
    val end = parseAndroidColor(shape.endColorHex)
    val stroke = parseAndroidColor(shape.strokeColorHex)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(modifier = Modifier.size(if (isSplash) 130.dp else 150.dp, if (isSplash) 210.dp else 100.dp)) {
            val brush = when {
                start != null && end != null -> Brush.linearGradient(listOf(start, end))
                solid != null -> Brush.linearGradient(listOf(solid, solid))
                else -> Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
            }
            if (shape.isOval) {
                drawOval(brush = brush)
                if (stroke != null && shape.strokeWidthDp > 0f) {
                    drawOval(color = stroke, style = Stroke(width = shape.strokeWidthDp * 2f))
                }
            } else {
                val r = CornerRadius(shape.cornerRadiusDp * 2f, shape.cornerRadiusDp * 2f)
                drawRoundRect(brush = brush, cornerRadius = r)
                if (stroke != null && shape.strokeWidthDp > 0f) {
                    drawRoundRect(color = stroke, cornerRadius = r, style = Stroke(width = shape.strokeWidthDp * 2f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (isSplash) "Simulasi Layar Awal / Drawable" else "Simulasi Shape XML",
            fontSize = 10.sp,
            color = StudioColors.TextMuted
        )
    }
}

@Composable
private fun AnimationXmlLivePreview(anim: AnimationPreviewData, embeddedVector: VectorPreviewData? = null) {
    val transition = rememberInfiniteTransition(label = "xmlAnimPreview")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = anim.durationMs.coerceIn(250, 4000), easing = LinearEasing),
            repeatMode = if (anim.animType == "rotate") RepeatMode.Restart else RepeatMode.Reverse
        ),
        label = "xmlAnimProgress"
    )
    val value = anim.fromValue + (anim.toValue - anim.fromValue) * progress

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            modifier = Modifier
                .size(128.dp)
                .graphicsLayer {
                    when (anim.animType) {
                        "translate" -> translationX = value
                    }
                }
                .rotate(if (anim.animType == "rotate") value else 0f)
                .scale(if (anim.animType == "scale" || anim.animType == "animated-vector") value.coerceIn(0.25f, 1.8f) else 1f)
                .alpha(if (anim.animType == "alpha" || anim.animType == "set") value.coerceIn(0.1f, 1f) else 1f),
            contentAlignment = Alignment.Center
        ) {
            if (embeddedVector != null && embeddedVector.paths.isNotEmpty()) {
                VectorXmlCanvasPreview(embeddedVector, modifier = Modifier.size(128.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(StudioColors.Cyan, StudioColors.Violet))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Animation, null, tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(anim.summary, fontSize = 11.sp, color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold)
        Text("Simulasi langsung properti XML", fontSize = 10.sp, color = StudioColors.TextMuted)
    }
}

@Composable
private fun LottieMetadataPreview(json: String) {
    val w = Regex(""""w"\s*:\s*([0-9.]+)""").find(json)?.groupValues?.get(1) ?: "?"
    val h = Regex(""""h"\s*:\s*([0-9.]+)""").find(json)?.groupValues?.get(1) ?: "?"
    val fr = Regex(""""fr"\s*:\s*([0-9.]+)""").find(json)?.groupValues?.get(1) ?: "?"
    val op = Regex(""""op"\s*:\s*([0-9.]+)""").find(json)?.groupValues?.get(1) ?: "?"
    val layers = Regex(""""ty"\s*:\s*[0-9]+""").findAll(json).count()

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(16.dp)) {
        Icon(Icons.Rounded.Animation, null, tint = StudioColors.Violet, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(8.dp))
        Text("Lottie JSON Animation", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text("Dimensi: ${w}×${h} · FPS: $fr · Frame: $op · Layer: $layers", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = StudioColors.Cyan)
        Spacer(Modifier.height(4.dp))
        Text("Ketuk ikon kode untuk melihat/edit JSON mentah.", fontSize = 10.sp, color = StudioColors.TextMuted)
    }
}

@Composable
private fun FallbackInfoPreview(msg: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(msg, fontSize = 11.sp, color = StudioColors.TextMuted)
    }
}

private fun parseAndroidColor(raw: String?): Color? {
    if (raw.isNullOrBlank()) return null
    val clean = raw.trim()
    if (!clean.startsWith("#")) return null
    return runCatching {
        val hex = clean.removePrefix("#")
        when (hex.length) {
            6 -> Color(hex.toLong(16) or 0xFF000000L)
            8 -> Color(hex.toLong(16))
            else -> null
        }
    }.getOrNull()
}
