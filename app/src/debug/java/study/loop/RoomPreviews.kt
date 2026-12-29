package study.loop

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Learning room lobby", widthDp = 390, heightDp = 844)
@Composable
private fun LobbyPreview() {
    RoomScreen(UiState(), video = {}, connect = { _, _, _, _ -> }, leave = {}, control = { _, _ -> })
}

@Preview(name = "Learning room", widthDp = 390, heightDp = 844)
@Composable
private fun LearningRoomPreview() {
    val members = listOf(Member("a", "Mina"), Member("b", "Lin"))
    RoomScreen(
        UiState(room = Snapshot("328615", members, "a", true, 3, false, 0, 17500, 0),
            selfId = "a", connected = true, positionMs = 17500, ready = true),
        video = { Text("Could I get a small latte, please?", color = Color.White) },
        connect = { _, _, _, _ -> }, leave = {}, control = { _, _ -> }
    )
}
