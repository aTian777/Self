# Caption modes

While a lesson is open, the user switches subtitle display among 双语, 英文, 中文, and 关闭 without changing audio or playback position.

## Sub-features

- `caption-bilingual` shows English and Chinese.
- `caption-en` / `caption-zh` show a single track.
- `caption-off` hides captions.

## How to get to it (user POV)

- Open any lesson (试学内置对话 or a local video with SRT), then choose the chips **双语**, **英文**, **中文**, or **关闭**.

## Driving it with verify.mjs

Preconditions:

- Solo demo lesson is open (see `solo-demo-lesson.md`).
- Android device attached; `uiautomator` dump shows the four chips.

- **Switch modes.** Dump UI, tap each of `双语`, `英文`, `中文`, `关闭` in turn via `adb shell input tap` on the bounds for that `text=`. After each tap, dump again and confirm the selected chip state changes while `播放进度` content description remains present.
- **Proof.** Save dumps as `artifacts/verify-english-loop/caption-modes/<mode>.xml`. Note that audio continuity is confirmed by ear or by unchanged progress text across a short wait — do not use internal player APIs.

## Gotchas

- Chips are `FilterChip`s; selected state is visual. Prefer reading the dump’s `selected=true` when present.
- Switching captions must not seek; if progress jumps, fail the proof.
