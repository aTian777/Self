# Sentence controls

Users step between caption cues, loop one sentence, and change playback speed.

## Sub-features

- `sentence-next` / `sentence-prev` jump to cue boundaries.
- `sentence-loop` toggles 单句循环.
- `sentence-rate` opens 倍速 and picks 0.75× or 1.5×.

## How to get to it (user POV)

- Open a lesson with captions, then use **上一句**, **下一句**, **单句循环**, or **倍速 …**.

## Driving it with verify.mjs

Preconditions:

- Solo demo lesson is open.
- Android device attached.

- **Next / previous.** Tap `下一句`, dump UI, then tap `上一句`. Progress (`播放进度` state description) should move to cue starts, not arbitrary midpoints.
- **Loop.** Tap `单句循环` so it becomes selected; allow playback through the cue end and confirm return to that cue’s start.
- **Rate.** Open the 倍速 control, choose `0.75` and later `1.5`, confirm the button label updates.
- **Proof.** Store ordered dumps under `artifacts/verify-english-loop/sentence-controls/` with a `PROOF.txt` listing observed progress strings before/after each action.

## Gotchas

- Loop proof needs wall-clock wait through a cue; do not shorten by seeking via hidden APIs.
- Speed menu items may include `· 当前` on the active rate.
