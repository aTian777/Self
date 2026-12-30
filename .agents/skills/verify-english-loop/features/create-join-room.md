# Create and join room

Experimental rotating room: one peer creates, another joins by 6-digit code, only the controller may change playback, and both see the same snapshot.

## Sub-features

- `room-create` allocates a 6-digit code with the creator as controller.
- `room-join` adds a second member with the same snapshot.
- `room-control-deny` rejects a non-controller `seek`.
- `room-play` lets the controller start playback.

## How to get to it (user POV)

- In the app: home → **结伴房间 · 实验版** → **创建房间** / **加入房间** (needs two devices pointing at the same `ws://…/room`).
- For automated proof without two devices: the same wire protocol the app uses, via `drive-room`.

## Driving it with verify.mjs

Preconditions:

- `verify.mjs launch` completed; `doctor` shows a live server pid and endpoint.
- No reliance on Android for this feature’s automated path.

- **Create + join + play + deny.** Run `node .agents/skills/verify-english-loop/bin/verify.mjs drive-room`.
- **Proof.** Read `artifacts/verify-english-loop/create-join-room/PROOF.txt` and `trace.json`. Require: matching member count 2, controller = creator, guest seek error matching `/控制权/`, host `play` yields `playing: true`.

## Gotchas

- Emulator default URL is `ws://10.0.2.2:8787/room`; this harness uses loopback with a dynamic port from launch state — do not hard-code 8787 when using `verify.mjs`.
- Full 500 ms A/V sync acceptance still needs two physical screens; this feature proves control authority and snapshot agreement, not frame skew.
- Never expose the verification server on `0.0.0.0` to untrusted networks.
