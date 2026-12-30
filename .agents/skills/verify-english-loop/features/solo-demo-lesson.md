# Solo demo lesson

试学内置对话 loads the built-in coffee/directions lesson with English and Chinese caption tracks, offline, from the home screen.

## Sub-features

- `demo-open` opens the built-in lesson from home.
- `demo-chrome` shows playback and caption controls.
- `demo-title` shows the lesson title `日常对话 · 点咖啡与问路`.

## How to get to it (user POV)

- Cold start the app, then choose **试学内置对话**.

## Driving it with verify.mjs

Preconditions:

- `verify.mjs launch` completed.
- `doctor` reports an attached Android device with `study.loop.english` installed.
- App is on the home screen (brand `同频英语`, button `试学内置对话` visible).

- **Open demo.** Choose `试学内置对话`. Run `node .agents/skills/verify-english-loop/bin/verify.mjs drive-solo-demo`. UI dump after the tap contains lesson controls such as `下一句` or `双语`, and optionally the title text.
- **Proof.** Inspect `artifacts/verify-english-loop/solo-demo-lesson/PROOF.txt`, `home.xml`, `lesson.xml`, and `lesson.png` when present. The proof must show the transition from home to lesson chrome.

## Gotchas

- Without a device, the driver writes `SKIPPED.txt` and exits `2` — that is not a pass.
- Network is not required; airplane mode is a stronger solo acceptance check (manual).
- Returning home uses `返回首页`; do not kill the process mid-proof unless cleaning up a stuck session.
