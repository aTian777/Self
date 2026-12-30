---
name: verify-room-control
description: Formally check EnglishLoop room control invariants (controller membership, position clamp) for server Room.kt with TLA+/TLC. Use when changing Room join/leave/control/finishIfDue/suspendController, Snapshot.positionAt, or CLIP_MS/CAPACITY semantics.
---

# Verify room control (formal)

## Property (plain words)

**Promise:** In any interleaving of `Room` actions the model allows, the controller is either empty or exactly one current member, and the playback position stays inside the active clip window.

**Harm if broken:** A departed member keeps control, or peers seek/play outside the clip — the room desyncs and the wrong person can drive the lesson.

## Tool and why

TLA+ with TLC (`formal/tla2tools.jar`, TLC from the tlaplus 1.8.0 release). `Room` is a small discrete state machine (`join` / `leave` / `control.*` / `finishIfDue` / `suspendController`); the risk is bad orderings, not numeric noise. Kotlin unit tests cover linear paths only.

Read every TLC counterexample with the pstack **`$pstack:statechart`** skill (shortest path in plain words). Do not copy `$pstack:statechart` flags into this skill — they change across releases.

## Coverage record

| Model / check | Code under test | Symbols |
|---------------|-----------------|---------|
| `formal/room/Room.tla` | `server/src/main/kotlin/study/loop/Room.kt` | `join`, `leave`, `nextId`, `update`, `finishIfDue`, `suspendController`, `control` |
| Position helper | `shared/.../Protocol.kt` `Snapshot.positionAt` | `playing`, `anchorMs`, `anchorTime`, `startMs`, `endMs` |
| Constants (scaled) | `Protocol.kt` `CLIP_MS`, `CAPACITY` | Model uses `CLIP_MS=5`, `\|Ids\|=3` as a stand-in |

**Sync commit:** update after you confirm the model still matches the Kotlin at that commit (run `node formal/room/check.mjs` and re-read `Room.kt`).

Last confirmed sync: `05de580057edce9a24cab9f17d48f3389351fec7` (`Build solo English video study MVP`).

## Bounds and assumptions

- Models pure `Room` only (assumes `Lobby` serializes calls). No WebSocket loss, no `LiveRoom` rejoin grace.
- At most 3 members (`Ids = {"a","b","c"}`); wall-clock `now ≤ 8`; `version ≤ 20`.
- `CLIP_MS=5` stands for production `60_000` — control flow is checked, not real millisecond drift.
- Seek values are a small boundary set; clip index ∈ {0,1}.
- Passes of the model are not a proof of the Android client or `Server.kt` tick/broadcast layer.

## How to run

Needs JDK 17+ (`JAVA_HOME`). From repo root:

```sh
# once: download pinned tools if missing
# https://github.com/tlaplus/tlaplus/releases/download/v1.8.0/tla2tools.jar → formal/tla2tools.jar

node formal/room/check.mjs
```

- `Room` must print `PASS`.
- `RoomBroken` must print `FAIL as expected` (planted `leave` bug that leaves `controllerId` dangling).

Single modes: `node formal/room/check.mjs room` or `node formal/room/check.mjs broken`.

Logs: `formal/room/Room.tlc.out`, `formal/room/RoomBroken.tlc.out`.

## Tell a real bug from a modeling error

- Counterexample steps should name actions that exist in `Room.kt` (`Join`, `Leave`, `ControlPlay`, `FinishIfDue`, …).
- If TLC fails after a Kotlin change you intended, update the model to match the new code, then re-run; only then move the sync commit.
- If TLC fails and the Kotlin still matches the model, treat it as a product bug: report the path in code words; **do not weaken `Inv`** and do not change product code unless the user asks.
- `RoomBroken` must keep failing. If it starts passing, the checker or invariant is wrong — fix the skill/model, not the planted bug.

## After intentional Room changes

1. Diff `Room.kt` / `Snapshot.positionAt` against the model comments.
2. Adjust `formal/room/Room.tla` so steps stay 1:1 with Kotlin.
3. `node formal/room/check.mjs`
4. Pipe violations through `$pstack:statechart`.
5. Advance the sync commit in this file only after the check matches the new code.
