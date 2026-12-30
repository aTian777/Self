---
name: verify-english-loop
description: Drive 同频英语 (EnglishLoop) the way a user does — Android solo practice via adb/uiautomator, and the experimental room over the real WebSocket signaling server. Use when proving UI or room behavior after a change.
---

# Verify 同频英语 / EnglishLoop

Project-local harness for agents. Read this cold, then drive only instances this run started.

## Launch

From the repo root, with JDK 17+ on `PATH` (`JAVA_HOME` usually `F:\Dev\Android\jdk-17.0.21.0.2+1` on this machine) and Android SDK at `ANDROID_HOME`:

```sh
node .agents/skills/verify-english-loop/bin/verify.mjs launch
```

What it does:

1. `./gradlew :app:assembleDebug :server:installDist`
2. Starts `server/build/install/server/bin/server` on a free loopback port (`LOOP_HOST=127.0.0.1`)
3. Waits until `ws://127.0.0.1:<port>/room` accepts a WebSocket
4. If an `adb` device is attached, installs `app/build/outputs/apk/debug/app-debug.apk` and starts `study.loop.english/study.loop.MainActivity`
5. Writes run state to `artifacts/verify-english-loop/run-state.json`

Ready means the signaling socket accepts connections. Solo UI is ready only when doctor reports `apk-installed`.

If Gradle fails during settings evaluation with a `Settings_gradle.<init>` error on Windows, retry with `GRADLE_USER_HOME` pointing to a fresh directory outside linked folders. Keep the generated server log at `artifacts/verify-english-loop/_launch/server.log` for startup failures.

Teardown: `node .agents/skills/verify-english-loop/bin/verify.mjs cleanup` (kills the **pid in run-state only**; keeps evidence under `artifacts/verify-english-loop/`).

Isolation: do not drive a server or Android session you did not launch. Two Android devices can share one server; one device cannot run two app instances. Room server must not be bound to a public interface for verification.

## Doctor

```sh
node .agents/skills/verify-english-loop/bin/verify.mjs doctor
```

Read-only checks: run-state present, server pid alive, APK and server binary on disk, optional adb device + package `study.loop.english`. Exit `0` when the room server side is healthy; missing Android is reported in the JSON but does not fail doctor (solo drives will exit `2` instead).

## Drive

Locate controls by **visible Chinese text** (no Compose `testTag` yet). Stable strings include `试学内置对话`, `下一句`, `上一句`, `单句循环`, `双语` / `英文` / `中文` / `关闭`, `结伴房间 · 实验版`, `创建房间`, `加入房间`. Progress slider uses content description `播放进度`.

Room path (no Android required) — production WebSocket protocol, same as the app:

```sh
node .agents/skills/verify-english-loop/bin/verify.mjs drive-room
```

Solo demo lesson (requires adb device):

```sh
node .agents/skills/verify-english-loop/bin/verify.mjs drive-solo-demo
```

Feature recipes live in `features/`. Prefer those over inventing new paths.

## Evidence

Proof artifacts go under `artifacts/verify-english-loop/<feature>/` and **survive cleanup**.

Standards:

- Exercise the real user path (Compose taps or the app’s `/room` WebSocket). Do not call internal Kotlin setters or test-only hooks.
- Capture the action and the resulting state (`PROOF.txt`, `trace.json`, UI XML dumps, screenshots when Android is present).
- For room: confirm both peers see the same snapshot and that a non-controller command is denied.
- For solo: confirm lesson chrome (`下一句` / `双语`) after tapping `试学内置对话`.
- Mocks only at production boundaries (none required for local solo or local signaling).

## Cleanup

```sh
node .agents/skills/verify-english-loop/bin/verify.mjs cleanup
```

Kills only the server pid recorded at launch. Does not delete `artifacts/verify-english-loop/**` proof files. Does not uninstall the APK (shared device).

## Helpers

| Command | Purpose |
|---------|---------|
| `node .agents/skills/verify-english-loop/bin/verify.mjs launch` | Build, start server, optional install |
| `node .agents/skills/verify-english-loop/bin/verify.mjs doctor` | Health check |
| `node .agents/skills/verify-english-loop/bin/verify.mjs drive-room` | Create/join/play/deny on WS |
| `node .agents/skills/verify-english-loop/bin/verify.mjs drive-solo-demo` | Tap 试学内置对话 on device |
| `node .agents/skills/verify-english-loop/bin/verify.mjs cleanup` | Tear down launched server |
| `node .agents/skills/verify-english-loop/bin/verify.mjs evidence-dir` | Print evidence root |

Also useful during development: `node tools/smoke.mjs` after `:server:installDist` (broader room smoke; not a substitute for the feature map).
