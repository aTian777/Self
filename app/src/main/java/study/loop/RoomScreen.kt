package study.loop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URI
import java.net.URISyntaxException
import kotlinx.coroutines.delay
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
private val CardShape = RoundedCornerShape(24.dp)
private val OptionShape = RoundedCornerShape(14.dp)
private val LoopColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = DarkTeal,
    secondary = Muted,
    onSecondary = Color.White,
    secondaryContainer = Sand,
    onSecondaryContainer = Ink,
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
fun RoomScreen(
    state: UiState,
    video: @Composable () -> Unit,
    connect: (name: String, code: String, endpoint: String, rotate: Boolean) -> Unit,
    leave: () -> Unit,
    control: (String, Long) -> Unit,
    openSolo: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var endpointOverride by rememberSaveable { mutableStateOf<String?>(null) }
    var joining by rememberSaveable { mutableStateOf(false) }
    var rotating by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val room = state.room

    MaterialTheme(colorScheme = LoopColors) {
        Surface(Modifier.fillMaxSize(), color = Paper, contentColor = Ink) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                key(room?.code) {
                    Column(
                        modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        BrandMark()
                        if (openSolo != null) TextButton(onClick = openSolo) { Text("返回单人练习") }
                        if (room == null) {
                            LobbyHero()
                            LobbyForm(
                                name = name,
                                onName = { name = it },
                                code = code,
                                onCode = { code = it.filter { digit -> digit in '0'..'9' }.take(6) },
                                joining = joining,
                                onJoining = { joining = it },
                                rotating = rotating,
                                onRotating = { rotating = it },
                                endpoint = endpointOverride ?: state.endpoint,
                                onEndpoint = { endpointOverride = it },
                                advanced = advanced,
                                onAdvanced = { advanced = it },
                                state = state,
                                connect = connect,
                            )
                            Text(
                                "用应用自带的短片练习，不用上传视频。房间码只发给你想邀请的人。每间最多 5 人。",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        } else {
                            ActiveRoom(state, room, video, leave, control)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandMark() {
    Row(
        modifier = Modifier.padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Canvas(Modifier.size(34.dp).clip(CircleShape).background(Teal)) {
            listOf(0.24f, 0.48f, 0.34f).forEachIndexed { index, height ->
                val x = size.width * (0.30f + 0.20f * index)
                drawLine(
                    color = Sand,
                    start = Offset(x, size.height * (1f - height) / 2f),
                    end = Offset(x, size.height * (1f + height) / 2f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Text("同频英语", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Loop", style = MaterialTheme.typography.labelLarge, color = Teal, letterSpacing = 1.sp)
    }
}

@Composable
private fun LobbyHero() {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = DarkTeal, contentColor = Color.White) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.91f, size.height * 0.78f)
                val unit = size.minDimension
                drawCircle(Color(0xFF1B4C41), unit * 0.45f, center)
                drawCircle(Color(0xFF23584B), unit * 0.32f, center)
                drawCircle(Color(0xFF306858), unit * 0.19f, center)
            }
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("双场景 · 短片共看", color = Sand, style = MaterialTheme.typography.labelMedium)
                Text(
                    "一起看，一起练。",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text("叫上朋友，用咖啡店和街头对话练听力。", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun LobbyForm(
    name: String,
    onName: (String) -> Unit,
    code: String,
    onCode: (String) -> Unit,
    joining: Boolean,
    onJoining: (Boolean) -> Unit,
    rotating: Boolean,
    onRotating: (Boolean) -> Unit,
    endpoint: String,
    onEndpoint: (String) -> Unit,
    advanced: Boolean,
    onAdvanced: (Boolean) -> Unit,
    state: UiState,
    connect: (String, String, String, Boolean) -> Unit,
) {
    val focus = LocalFocusManager.current
    val enabled = !state.connecting
    val validEndpoint = isWsEndpoint(endpoint.trim())
    val done = KeyboardActions(onDone = { focus.clearFocus() })

    Panel {
        Row(
            Modifier.fillMaxWidth().clip(OptionShape).background(Paper)
                .selectableGroup().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModeTab("创建房间", !joining, enabled, { onJoining(false) }, Modifier.weight(1f))
            ModeTab("加入房间", joining, enabled, { onJoining(true) }, Modifier.weight(1f))
        }
        OutlinedTextField(
            value = name,
            onValueChange = onName,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = OptionShape,
            label = { Text("昵称") },
            keyboardOptions = KeyboardOptions(imeAction = if (joining) ImeAction.Next else ImeAction.Done),
            keyboardActions = done,
        )
        if (joining) {
            OutlinedTextField(
                value = code,
                onValueChange = onCode,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = true,
                shape = OptionShape,
                label = { Text("6 位房间码") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = done,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                SectionTitle("谁来控制播放？")
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("房主控制", "由房主选片和控制进度", !rotating, enabled, { onRotating(false) })
                    Choice("轮流控制", "当前控制者可以交棒", rotating, enabled, { onRotating(true) })
                }
            }
        }
        val status = state.status.ifBlank { if (state.connecting) "正在连接服务器…" else "" }
        if (status.isNotBlank()) StatusNote(status)
        Button(
            onClick = {
                focus.clearFocus()
                connect(name.trim(), if (joining) code else "", endpoint.trim(), !joining && rotating)
            },
            enabled = enabled && name.isNotBlank() && validEndpoint && (!joining || code.length == 6),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = OptionShape,
        ) {
            Text(
                when {
                    state.connecting -> "正在连接…"
                    joining -> "加入房间"
                    else -> "创建房间"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
        TextButton(
            onClick = { onAdvanced(!advanced) },
            enabled = enabled,
            modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp)
                .semantics { stateDescription = if (advanced) "已展开" else "已折叠" },
        ) { Text(if (advanced) "收起连接设置" else "连接设置") }
        if (advanced) {
            OutlinedTextField(
                value = endpoint,
                onValueChange = onEndpoint,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = true,
                isError = !validEndpoint,
                shape = OptionShape,
                label = { Text("服务器地址") },
                supportingText = { Text(if (validEndpoint) "和朋友使用同一个服务器地址。" else "请输入 ws:// 或 wss:// 开头的服务器地址。") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = done,
            )
        } else if (!validEndpoint) {
            StatusNote("服务器地址无效，请打开连接设置修改。")
        }
    }
}

@Composable
private fun ModeTab(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier.heightIn(min = 48.dp).clip(OptionShape)
            .background(if (selected) Mint else Color.Transparent)
            .selectable(selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected && enabled) DarkTeal else Muted,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ActiveRoom(
    state: UiState,
    room: Snapshot,
    video: @Composable () -> Unit,
    leave: () -> Unit,
    control: (String, Long) -> Unit,
) {
    val isController = state.selfId.isNotEmpty() && state.selfId == room.controllerId
    val canControl = isController && state.connected && state.ready
    val controller = room.members.find { it.id == room.controllerId }
    val connectionLabel = when {
        state.connected -> "已连接"
        state.connecting -> "重新连接中"
        else -> "连接已断开"
    }
    val playbackHint = when {
        !state.connected -> "连接恢复前，播放操作不可用。"
        !state.ready -> "短片准备好后即可同步播放。"
        isController -> "你正在控制播放。"
        controller != null -> "跟随 ${controller.name} 的播放进度。"
        else -> "等待分配播放控制权。"
    }
    RoomIdentity(room, connectionLabel, leave)
    if (state.status.isNotBlank() && state.status != connectionLabel) StatusNote(state.status)

    Panel {
        SectionTitle("同步播放")
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(OptionShape).background(Color(0xFF142723)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) { video() }
        }
        Text(playbackHint, style = MaterialTheme.typography.bodySmall, color = Muted)
        Timeline(room, state.positionMs, canControl, control)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { control(if (room.playing) "pause" else "play", 0L) },
                enabled = canControl,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = OptionShape,
            ) { Text(if (room.playing) "暂停" else "播放") }
            if (room.rotating && room.members.size > 1) {
                OutlinedButton(
                    onClick = { control("pass", 0L) },
                    enabled = canControl,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = OptionShape,
                ) { Text("交棒") }
            }
        }
        HorizontalDivider(color = Line)
        SectionTitle("练习片段")
        if (canControl) {
            Text("切换片段会暂停，并跳到新片段的开头。", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Choice("点一杯咖啡", "00:00 至 01:00", room.startMs == 0L, canControl, { control("clip", 0L) })
            Choice("问路", "01:00 至 02:00", room.startMs == 60_000L, canControl, { control("clip", 1L) })
        }
    }

    Panel {
        SectionTitle("房间成员 · ${room.members.size} / 5")
        Text(if (room.rotating) "轮流控制" else "房主控制", style = MaterialTheme.typography.bodySmall, color = Muted)
        room.members.forEachIndexed { index, member ->
            if (index > 0) HorizontalDivider(color = Line)
            MemberLine(member, member.id == state.selfId, member.id == room.controllerId)
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RoomIdentity(room: Snapshot, connectionLabel: String, leave: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(room.code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_800L)
            copied = false
        }
    }
    Panel {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SectionTitle("房间码")
                Text(
                    room.code,
                    style = MaterialTheme.typography.headlineMedium,
                    color = DarkTeal,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(
                onClick = leave,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("退出房间") }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                connectionLabel,
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(room.code))
                    copied = true
                },
                modifier = Modifier.heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
            ) { Text(if (copied) "已复制" else "复制房间码") }
        }
    }
}

@Composable
private fun Timeline(room: Snapshot, positionMs: Long, canControl: Boolean, control: (String, Long) -> Unit) {
    val start = room.startMs
    val end = room.endMs.coerceAtLeast(start)
    val canSeek = canControl && start < end
    var scrubMs by remember(room.code, start, end, canSeek) { mutableStateOf<Long?>(null) }
    val shownMs = scrubMs ?: positionMs
    val time = clock(shownMs)
    val bounds = "${clock(start)} 至 ${clock(end)}"

    Slider(
        value = shownMs.coerceIn(start, end).toFloat(),
        onValueChange = { scrubMs = it.roundToLong().coerceIn(start, end) },
        onValueChangeFinished = {
            val requested = scrubMs
            scrubMs = null
            if (canSeek && requested != null) control("seek", requested)
        },
        enabled = canSeek,
        valueRange = start.toFloat()..end.toFloat(),
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = "播放进度"
            stateDescription = "$time，片段 $bounds"
        },
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(time, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, color = DarkTeal)
        Text(
            "片段 $bounds",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
}

@Composable
private fun MemberLine(member: Member, self: Boolean, controller: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (controller) Mint else Sand),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(14.dp)) {
                if (controller) {
                    drawLine(Teal, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 2.dp.toPx(), StrokeCap.Round)
                    drawLine(Teal, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 2.dp.toPx(), StrokeCap.Round)
                } else {
                    drawCircle(Muted, size.minDimension * 0.23f)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(member.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (controller || self) {
                Text(
                    when {
                        controller && self -> "你 · 当前控制者"
                        controller -> "当前控制者"
                        else -> "你"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Teal,
                )
            }
        }
    }
}

@Composable
private fun Choice(title: String, subtitle: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(OptionShape)
            .background(if (selected) Mint else Paper)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(Modifier.size(18.dp)) {
            val ring = if (selected) Teal else Muted
            drawCircle(ring, radius = size.minDimension * 0.43f, style = Stroke(1.5.dp.toPx()))
            if (selected) drawCircle(Teal, radius = size.minDimension * 0.21f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (selected) DarkTeal else Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = CardWhite, contentColor = Ink) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            content = content,
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun StatusNote(message: String) {
    Text(
        message,
        Modifier.fillMaxWidth().clip(OptionShape).background(Sand)
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 12.dp, vertical = 9.dp),
        style = MaterialTheme.typography.bodySmall,
        color = Ink,
    )
}

private fun isWsEndpoint(value: String): Boolean = try {
    val address = URI(value)
    val scheme = address.scheme.orEmpty()
    (scheme.equals("ws", ignoreCase = true) || scheme.equals("wss", ignoreCase = true)) &&
        !address.host.isNullOrBlank() && address.fragment == null &&
        (address.port == -1 || address.port in 1..65_535)
} catch (_: URISyntaxException) {
    false
}

private fun clock(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1_000L
    return "${(seconds / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
}
