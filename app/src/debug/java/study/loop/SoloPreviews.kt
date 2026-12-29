package study.loop

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import study.loop.solo.SoloScreen
import study.loop.solo.SoloUiState

@Preview(name = "Solo library", widthDp = 390, heightDp = 844)
@Composable
private fun SoloLibraryPreview() {
    SoloScreen(SoloUiState(), video = {}, onAction = {})
}

@Preview(name = "Solo lesson", widthDp = 390, heightDp = 940)
@Composable
private fun SoloLessonPreview() {
    SoloScreen(
        SoloUiState(title = "日常对话 · 点咖啡与问路", ready = true, positionMs = 11_000, durationMs = 120_000,
            english = "Could I get a small latte, please?", chinese = "请给我一杯小杯拿铁。",
            canLoop = true, canPrevious = true, canNext = true, captionCount = 12),
        video = { Text("ORDERING COFFEE", color = Color.White) },
        onAction = {}
    )
}
