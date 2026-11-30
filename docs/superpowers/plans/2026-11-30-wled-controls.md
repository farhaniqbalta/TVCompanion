# WLED Strip Controls Implementation Plan

**Goal:** "WLED strip" card (on/off, brightness) below "Light colour" on iOS Controls.
**Spec:** `docs/superpowers/specs/2026-11-30-wled-controls-design.md`

## Global Constraints
- Wire: `{"v":1,"cmd":"wled.set","on":bool?,"brightness":int 1–100?}`, at least one field.
- Status: additive `wled:{state: on|off|unavailable|not_set_up, brightness?}`; clients hide the card when absent.
- WLED HTTP runs on the connection thread (never main); a failure is cached 3 s so one request waits on an offline strip once.
- WLED turns itself on when sent `bri` while off, so the slider is disabled while off.
- No install on TV or iPhone until the user says.

## Review Focus
- Offline strip: other tiles still answer within 10 s.
- Older TV (no `wled`): iPhone still decodes, card hidden.
- Brightness 0 / 101 / "50": rejected, strip untouched.
- Percent ↔ 0–255 round trip must not drift.
- Off while capture streams: **device test, not covered here**.

## Tasks
1. TV (ambilight module): `StripState(on, brightness)`, `WledStrip.read()/set(on, brightness)`, `Ambilight.strip(context): WledStrip?`; `parseWledState`, `wledBody`. Test: `WledResponseTest`. `./gradlew :features:ambilight:testDebugUnitTest`
2. TV (app): `ControlCommand.Wled`, parse, dispatcher validation + status, `ControlFeatures.wled()/setWled()`; contract doc. Tests: `ControlWireTest`, `ControlDispatcherTest`. `./gradlew :app:testDebugUnitTest`
3. iOS: `ControlRequest.wled`, `ControlStatus.wled?`, `wledTile?`, `Feature.wled`, `WledCard`. Tests: `CompanionTests`. `swift test` + simulator build.
