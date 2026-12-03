@file:Suppress("DEPRECATION", "UNUSED_PARAMETER")
package app.gyrolet.mpvrx.ui.browser.cards

import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class StackVideoSpecs(
    val sizeText: String,
    val bitrateText: String,
    val bitDepthText: String,
    val resolutionText: String,
    val codecText: String,
    val durationText: String
)

object StackMediaInspector {
    private val specCache = ConcurrentHashMap<String, StackVideoSpecs>()
    private val thumbCache = ConcurrentHashMap<String, ImageBitmap>()

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    suspend fun getSpecs(filePath: String, knownSizeBytes: Long = 0L): StackVideoSpecs = withContext(Dispatchers.IO) {
        specCache[filePath]?.let { return@withContext it }
        val file = File(filePath)
        val sizeBytes = if (knownSizeBytes > 0L) knownSizeBytes else if (file.exists()) file.length() else 0L
        var durationMs = 0L
        var bitrateBps = 0L
        var width = 0
        var height = 0
        var bitDepth = if (Regex("(?i)(10bit|10-bit|hi10p|main10|hdr)").containsMatchIn(file.name)) "10-BIT" else "8-BIT"
        var codec = when {
            Regex("(?i)(hevc|x265|h265)").containsMatchIn(file.name) -> "HEVC"
            Regex("(?i)(av1)").containsMatchIn(file.name) -> "AV1"
            else -> "H.264"
        }

        val ret = MediaMetadataRetriever()
        try {
            if (file.exists()) {
                ret.setDataSource(filePath)
                durationMs = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                bitrateBps = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                width = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val ct = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull() ?: 0
                    if (ct == 6 || ct == 7) bitDepth = "10-BIT"
                }
            }
        } catch (_: Exception) {
        } finally {
            try { ret.release() } catch (_: Exception) {}
        }

        val ext = MediaExtractor()
        try {
            if (file.exists()) {
                ext.setDataSource(filePath)
                for (i in 0 until ext.trackCount) {
                    val fmt = ext.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("video/")) {
                        codec = when {
                            mime.contains("hevc") -> "HEVC"
                            mime.contains("av01") -> "AV1"
                            mime.contains("vp9") -> "VP9"
                            else -> "H.264"
                        }
                        if (fmt.containsKey(MediaFormat.KEY_PROFILE) && codec == "HEVC" && fmt.getInteger(MediaFormat.KEY_PROFILE) == 2) {
                            bitDepth = "10-BIT"
                        }
                        break
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            try { ext.release() } catch (_: Exception) {}
        }

        if (bitrateBps <= 0L && sizeBytes > 0L && durationMs > 0L) {
            bitrateBps = (sizeBytes * 8L * 1000L) / durationMs
        }
        val mbps = bitrateBps / 1_000_000.0
        val bitrateText = if (mbps >= 1.0) String.format(Locale.US, "%.1f Mbps", mbps) else "${bitrateBps / 1000L} kbps"

        val maxDim = maxOf(width, height)
        val resText = when {
            maxDim >= 3800 -> "4K"
            maxDim >= 1900 -> "1080p"
            maxDim >= 1200 -> "720p"
            maxDim > 0 -> "${minOf(width, height)}p"
            else -> "HD"
        }

        val sec = durationMs / 1000L
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        val durText = if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)

        val result = StackVideoSpecs(formatBytes(sizeBytes), bitrateText, bitDepth, resText, codec, durText)
        specCache[filePath] = result
        result
    }

    suspend fun getThumbnail(filePath: String): ImageBitmap? = withContext(Dispatchers.IO) {
        thumbCache[filePath]?.let { return@withContext it }
        val ret = MediaMetadataRetriever()
        try {
            ret.setDataSource(filePath)
            val bmp: Bitmap? = ret.getFrameAtTime(15_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: ret.frameAtTime
            val img = bmp?.asImageBitmap()
            if (img != null) thumbCache[filePath] = img
            img
        } catch (_: Exception) {
            null
        } finally {
            try { ret.release() } catch (_: Exception) {}
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StackFolderCardView(
    folderName: String,
    videoCount: Int,
    totalSizeBytes: Long,
    isRecentlyPlayed: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var fanOut by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val slide by animateFloatAsState(
        targetValue = if (fanOut) 1f else 0f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "folderFanOut"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .combinedClickable(
                onClick = {
                    scope.launch {
                        fanOut = true
                        delay(160)
                        fanOut = false
                        onClick()
                    }
                },
                onLongClick = onLongClick
            )
    ) {
        // Back Card 2 (Tilted + Slide Right Fan-Out)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF16161C),
            border = BorderStroke(1.dp, Color(0xFF2B2B36)),
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .graphicsLayer {
                    rotationZ = -4.2f * (1f - slide)
                    translationX = 14f + 56f * slide
                    translationY = -10f
                    scaleX = 0.94f
                }
        ) {}

        // Back Card 1 (Tilted Opposite + Slide Right Fan-Out)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1D1D26),
            border = BorderStroke(1.dp, Color(0xFF363645)),
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .graphicsLayer {
                    rotationZ = 3.2f * (1f - slide)
                    translationX = 8f + 28f * slide
                    translationY = -5f
                    scaleX = 0.97f
                }
        ) {}

        // Front Active Folder Card
        val borderColor = when {
            isSelected -> Color(0xFF00E5FF)
            fanOut -> Color(0xFFE50914)
            else -> Color(0xFF2F2F3C)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF111116),
            border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp, 72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1B1B24)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Box(
                            Modifier
                                .width(22.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(Color(0xFFFFB300))
                        )
                        Box(
                            Modifier
                                .width(46.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                                .background(Color(0xFFFFCA28)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$videoCount", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = folderName,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRecentlyPlayed) {
                            StackTechBadge("RECENT", Color(0xFF2B1216), Color(0xFFFF5252))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StackTechBadge("$videoCount VIDEOS", Color(0xFF261418), Color(0xFFFF5252))
                        if (totalSizeBytes > 0L) {
                            StackTechBadge(StackMediaInspector.formatBytes(totalSizeBytes), Color(0xFF12232B), Color(0xFF00E5FF))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Tap stack to slide & expand", color = Color.Gray, fontSize = 11.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StackVideoCardView(
    title: String,
    filePath: String,
    sizeBytes: Long,
    isRecentlyPlayed: Boolean,
    isSelected: Boolean,
    progressPercentage: Float?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var specs by remember(filePath) { mutableStateOf<StackVideoSpecs?>(null) }
    var thumb by remember(filePath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(filePath) {
        specs = StackMediaInspector.getSpecs(filePath, sizeBytes)
        thumb = StackMediaInspector.getThumbnail(filePath)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF121218),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color(0xFF00E5FF) else Color(0xFF262632)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(124.dp, 76.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1B1B24)),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) {
                        Image(bitmap = thumb!!, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Canvas(modifier = Modifier.size(28.dp)) {
                            val path = Path().apply {
                                moveTo(size.width * 0.25f, size.height * 0.18f)
                                lineTo(size.width * 0.85f, size.height * 0.50f)
                                lineTo(size.width * 0.25f, size.height * 0.82f)
                                close()
                            }
                            drawPath(path = path, color = Color.White.copy(alpha = 0.7f))
                        }
                    }
                    specs?.let { sp ->
                        Surface(color = Color(0xCC000000), shape = RoundedCornerShape(5.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                            Text(sp.durationText, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                        }
                        Surface(color = Color(0xDDE50914), shape = RoundedCornerShape(5.dp), modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                            Text("${sp.resolutionText} • ${sp.bitDepthText}", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    if (specs != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            StackTechBadge(specs!!.sizeText, Color(0xFF12232B), Color(0xFF00E5FF))
                            StackTechBadge(specs!!.bitrateText, Color(0xFF231E12), Color(0xFFFFD54F))
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            StackTechBadge(specs!!.codecText, Color(0xFF1D1829), Color(0xFFB388FF))
                            StackTechBadge(specs!!.bitDepthText, Color(0xFF15261B), Color(0xFF69F0AE))
                            if (isRecentlyPlayed) {
                                StackTechBadge("PLAYED", Color(0xFF261418), Color(0xFFFF5252))
                            }
                        }
                    } else {
                        Text("Scanning MB & bitrate...", color = Color.Gray, fontSize = 11.sp)
                    }
                }
            }

            if (progressPercentage != null && progressPercentage > 0f) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF22222A))) {
                    Box(Modifier.fillMaxWidth(progressPercentage.coerceIn(0f, 1f)).fillMaxHeight().background(Color(0xFFE50914)))
                }
            }
        }
    }
}

@Composable
private fun StackTechBadge(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(5.dp)) {
        Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}
