# Local video + SRT

Users open an H.264/AAC MP4 from the system picker and import UTF-8 English and Chinese SRT files; progress resumes for the same URI after close (external SRT must be re-selected today).

## Sub-features

- `local-open` picks a device video via **打开本地视频**.
- `local-srt` imports **导入英文 SRT** and **导入中文 SRT**.
- `local-resume` reopens the same file and continues near the saved position.

## How to get to it (user POV)

- Home → **打开本地视频** → system file picker → import SRTs from the lesson screen.

## Driving it with verify.mjs

Preconditions:

- Android device with at least one H.264/AAC MP4 and matching UTF-8 `.srt` files pushed to shared storage.
- `verify.mjs launch` installed the APK.

- **Open video.** Tap `打开本地视频`, then complete the system picker (agent must interact with the picker UI for the pushed file). Confirm lesson chrome appears.
- **Import SRT.** Tap `导入英文 SRT` / `导入中文 SRT` and select files. Status live region should acknowledge load.
- **Resume.** Pause, tap `返回首页`, reopen the same file, confirm progress near the saved position; re-select SRTs if tracks are empty.
- **Proof.** Keep picker dumps and a `PROOF.txt` under `artifacts/verify-english-loop/local-video-srt/`.

## Gotchas

- System pickers differ by OEM; there is no in-app sample file path. If the picker cannot be completed, record the unmet precondition in Gotchas for this run — do not fake success via Media3 setters.
- App does not upload local video.
