package study.loop.solo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToLong

private val Paper = Color(0xFFFAF7EF)
private val CardWhite = Color(0xFFFFFDF8)
private val Ink = Color(0xFF172D29)
private val Muted = Color(0xFF4C625C)
private val Teal = Color(0xFF085E53)
private val Mint = Color(0xFFD9EEE5)
private val DarkTeal = Color(0xFF123C35)
private val Sand = Color(0xFFF7E3BB)
private val Line = Color(0xFFD9DFD4)
private val CardShape = RoundedCornerShape(22.dp)
private val SoloColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = DarkTeal,
    secondaryContainer = Mint,
    onSecondaryContainer = DarkTeal,
    background = Paper,
    onBackground = Ink,
    surface = CardWhite,
    onSurface = Ink,
    surfaceVariant = Mint,
    onSurfaceVariant = Muted,
    outline = Color(0xFF707D75),
    outlineVariant = Line,
)

@Composable
fun SoloScreen(
    state: SoloUiState,
    video: @Composable () -> Unit,
    onAction: (SoloAction) -> Unit,
) {
    val title = state.title
    MaterialTheme(colorScheme = SoloColors) {
        Surface(Modifier.fillMaxSize(), color = Paper, contentColor = Ink) {
            Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.TopCenter,
            ) {
                key(title != null) {
                    Column(
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SoloBrand(title != null, onAction)
                        if (title == null) {
                            StudyLibrary(onAction)
                            SoloStatus(state.status)
                            RoomAccess(onAction)
                        } else {
                            Text(
                                title,
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                    .clip(CardShape).background(Color.Black),
                                contentAlignment = Alignment.Center,
                            ) {
                                video()
                            }
                            CaptionPanel(state, onAction)
                            PlaybackPanel(state, onAction)
                            SoloStatus(state.status)
                            SubtitleImports(onAction)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoloBrand(inLesson: Boolean, onAction: (SoloAction) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Canvas(Modifier.size(32.dp).background(Teal, CircleShape)) {
                val bars = listOf(0.24f, 0.48f, 0.34f)
                bars.forEachIndexed { index, height ->
                    val x = size.width * (0.30f + 0.20f * index)
                    drawLine(
                        Sand,
                        Offset(x, size.height * (1 - height) / 2),
                        Offset(x, size.height * (1 + height) / 2),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Text("同频英语", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (inLesson) {
            TextButton(onClick = { onAction(SoloAction.CloseVideo) }) { Text("返回首页") }
        } else {
            Text("Loop", color = Teal, style = MaterialTheme.typography.labelLarge, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun StudyLibrary(onAction: (SoloAction) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = DarkTeal, contentColor = Color.White) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.94f, size.height * 0.88f)
                val unit = size.minDimension
                for (ring in 1..4) {
                    drawCircle(Mint.copy(alpha = 0.17f), unit * ring * 0.13f, center, style = Stroke(1.dp.toPx()))
                }
                drawCircle(Sand, 3.dp.toPx(), Offset(center.x - unit * 0.26f, center.y))
            }
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("单人练习", color = Sand, style = MaterialTheme.typography.labelLarge)
                Text(
                    "把一句话听清楚",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text("看字幕，听原声，遇到难句就多听一遍。", color = Mint, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = CardWhite, border = BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("开始练习", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text("还没有打开视频。选一段自己的视频，或用内置对话先练一遍。", color = Muted)
            Button(
                onClick = { onAction(SoloAction.OpenVideo) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("打开本地视频") }
            OutlinedButton(
                onClick = { onAction(SoloAction.OpenDemo) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("试学内置对话") }
        }
    }
}

@Composable
private fun RoomAccess(onAction: (SoloAction) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = Mint, contentColor = DarkTeal) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("想和朋友一起看？", modifier = Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { onAction(SoloAction.OpenRoom) }) { Text("结伴房间 · 实验版") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptionPanel(state: SoloUiState, onAction: (SoloAction) -> Unit) {
    val english = state.english?.takeIf { it.isNotBlank() && (state.mode == CaptionMode.BILINGUAL || state.mode == CaptionMode.ENGLISH) }
    val chinese = state.chinese?.takeIf { it.isNotBlank() && (state.mode == CaptionMode.BILINGUAL || state.mode == CaptionMode.CHINESE) }
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = Mint, contentColor = DarkTeal) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("当前字幕", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
            Column(Modifier.heightIn(min = 56.dp), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                if (english != null) {
                    Text(english, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
                if (chinese != null) {
                    Text(chinese, style = if (english == null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
                }
                if (english == null && chinese == null) {
                    Text(
                        when {
                            state.mode == CaptionMode.OFF -> "字幕已关闭"
                            state.captionCount == 0 -> "还没有字幕，可在下方导入 SRT。"
                            state.mode == CaptionMode.ENGLISH -> "此处暂无英文字幕"
                            state.mode == CaptionMode.CHINESE -> "此处暂无中文字幕"
                            else -> "此处暂无字幕"
                        },
                        color = Muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { onAction(SoloAction.SetMode(mode)) },
                        label = {
                            Text(
                                when (mode) {
                                    CaptionMode.BILINGUAL -> "双语"
                                    CaptionMode.ENGLISH -> "英文"
                                    CaptionMode.CHINESE -> "中文"
                                    CaptionMode.OFF -> "关闭"
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybackPanel(state: SoloUiState, onAction: (SoloAction) -> Unit) {
    var scrubFraction by remember(state.title, state.durationMs, state.ready) { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val position = state.positionMs.coerceIn(0L, duration)
    val fraction = scrubFraction ?: if (duration > 0L) (position.toDouble() / duration).toFloat() else 0f
    val displayPosition = scrubFraction?.let { (it * duration.toDouble()).roundToLong() } ?: position
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = CardWhite, border = BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("播放", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${clock(displayPosition)} / ${if (duration > 0) clock(duration) else "--:--"}",
                    color = Muted,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }
            Slider(
                value = fraction,
                onValueChange = { scrubFraction = it },
                onValueChangeFinished = {
                    scrubFraction?.let { onAction(SoloAction.Seek((it * duration.toDouble()).roundToLong())) }
                    scrubFraction = null
                },
                enabled = state.ready && duration > 0,
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = "播放进度"
                    stateDescription = clock(displayPosition)
                },
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = { onAction(SoloAction.TogglePlaying) }, enabled = state.ready) {
                    Text(if (state.playing) "暂停" else "播放")
                }
                SpeedMenu(state.speed, onAction)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.Center) {
                TextButton(onClick = { onAction(SoloAction.Previous) }, enabled = state.canPrevious) { Text("上一句") }
                FilterChip(
                    selected = state.looping,
                    onClick = { onAction(SoloAction.ToggleLoop) },
                    enabled = state.ready && (state.canLoop || state.looping),
                    label = { Text("单句循环") },
                )
                TextButton(onClick = { onAction(SoloAction.Next) }, enabled = state.canNext) { Text("下一句") }
            }
        }
    }
}

@Composable
private fun SpeedMenu(speed: Float, onAction: (SoloAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text("倍速 ${speedText(speed)}") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { option ->
                val current = option == speed
                DropdownMenuItem(
                    text = { Text(if (current) "${speedText(option)} · 当前" else speedText(option)) },
                    onClick = {
                        expanded = false
                        if (!current) onAction(SoloAction.SetSpeed(option))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtitleImports(onAction: (SoloAction) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = CardWhite, border = BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("字幕文件", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text("可分别导入与视频对应的英文和中文 SRT 文件。", color = Muted, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onAction(SoloAction.OpenEnglish) }) { Text("导入英文 SRT") }
                OutlinedButton(onClick = { onAction(SoloAction.OpenChinese) }) { Text("导入中文 SRT") }
            }
        }
    }
}

@Composable
private fun SoloStatus(status: String) {
    if (status.isBlank()) return
    Surface(Modifier.fillMaxWidth(), color = Sand, contentColor = Ink, shape = RoundedCornerShape(12.dp)) {
        Text(
            status,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun speedText(speed: Float): String = "${speed.toString().removeSuffix(".0")}×"

private fun clock(milliseconds: Long): String {
    val seconds = milliseconds / 1000L
    val hours = seconds / 3600L
    val minutes = (seconds / 60L % 60L).toString().padStart(2, '0')
    val remainder = (seconds % 60L).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$remainder" else "$minutes:$remainder"
}
