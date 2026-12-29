package study.loop

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import study.loop.solo.SoloAction
import study.loop.solo.SoloModel
import study.loop.solo.SoloScreen

@androidx.annotation.OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {
    private val room by viewModels<RoomModel>()
    private val solo by viewModels<SoloModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var inRoomMode by rememberSaveable { mutableStateOf(false) }
            val state by solo.ui.collectAsState()
            val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) solo.openVideo(uri)
            }
            val pickEnglish = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) solo.openSubtitles(uri, isEnglish = true)
            }
            val pickChinese = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) solo.openSubtitles(uri, isEnglish = false)
            }
            val exitRoom = { room.leave(); inRoomMode = false }
            BackHandler(inRoomMode || state.title != null) {
                if (inRoomMode) exitRoom() else solo.close()
            }
            if (inRoomMode) {
                RoomPreviewMode(room, exitRoom)
            } else {
                SoloScreen(state, video = {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            PlayerView(context).apply {
                                useController = false
                                subtitleView?.visibility = View.GONE
                                player = solo.player
                            }
                        },
                        update = { it.keepScreenOn = state.playing },
                        onRelease = { it.player = null }
                    )
                }) { action ->
                    when (action) {
                        SoloAction.OpenVideo -> pickVideo.launch(arrayOf("video/*"))
                        SoloAction.OpenDemo -> solo.openDemo()
                        SoloAction.OpenRoom -> { solo.background(); inRoomMode = true }
                        SoloAction.CloseVideo -> solo.close()
                        SoloAction.OpenEnglish -> pickEnglish.launch(arrayOf("*/*"))
                        SoloAction.OpenChinese -> pickChinese.launch(arrayOf("*/*"))
                        else -> solo.control(action)
                    }
                }
            }
        }
    }

    override fun onStart() { super.onStart(); room.foreground(true) }
    override fun onStop() { solo.background(); room.foreground(false); super.onStop() }
}

@Composable
private fun RoomPreviewMode(room: RoomModel, openSolo: () -> Unit) {
    val state by room.ui.collectAsState()
    RoomScreen(state, video = {
        var view by remember { mutableStateOf<VideoView?>(null) }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                VideoView(context).apply {
                    view = this
                    setOnPreparedListener { room.attach(this, it) }
                    setOnErrorListener { _, _, _ -> room.videoError(this); true }
                    setVideoURI(Uri.parse("android.resource://${context.packageName}/${R.raw.daily_english}"))
                }
            }
        )
        DisposableEffect(view) {
            val video = view
            onDispose {
                if (video != null) {
                    room.detach(video)
                    video.stopPlayback()
                }
            }
        }
    }, connect = room::join, leave = room::leave, control = room::control, openSolo = openSolo)
}
