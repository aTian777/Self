# 同频英语 verification map

Maintained source for verifying user-facing behavior of EnglishLoop. Read this index before driving, then follow the matching feature file.

## Baseline preconditions

- Run `node .agents/skills/verify-english-loop/bin/verify.mjs launch` from the repo root.
- Run `doctor` and require a healthy room server. For solo features, also require `android-device` and `apk-installed`.
- Never drive a signaling server or Android session that this run did not start.
- Evidence root: `artifacts/verify-english-loop/` (kept across cleanup).

## Driving conventions

- Prefer visible Chinese labels over coordinates.
- Solo: `adb` + `uiautomator` dump / tap via `drive-solo-demo` or the same pattern.
- Room: WebSocket JSON actions identical to `shared` `Request` (`create`, `join`, `play`, `seek`, …) via `drive-room`.
- Start from cold home (`title == null`) unless a feature says otherwise.

## Proof and skip reporting

- Capture action + resulting state, not only a final screenshot.
- Room proof includes `trace.json` and a denied non-controller command.
- Solo proof includes UI XML before/after and a screenshot when the device allows `screencap`.
- If Android is missing, record `SKIPPED.txt` with the unmet precondition — do not claim solo verified through the room path.

## Features

- [Solo demo lesson](./solo-demo-lesson.md) — 试学内置对话 entry and lesson chrome.
- [Caption modes](./caption-modes.md) — 双语 / 英文 / 中文 / 关闭.
- [Sentence controls](./sentence-controls.md) — 上一句 / 下一句 / 单句循环 / 倍速.
- [Create and join room](./create-join-room.md) — experimental rotating room over signaling.
- [Local video + SRT](./local-video-srt.md) — file picker path (device + manual files).
