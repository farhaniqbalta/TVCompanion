# WLED strip controls on iPhone — design (approved 2026-11-30)

- **Intent:** Ambilight can start/stop screen capture from the iPhone, but the WLED strip itself can't be switched off or dimmed there.
- **Goal:** a "WLED strip" card below "Light colour" on iOS Controls: on/off switch and brightness slider (sent on release).
- **Non-goals:** changing the TV's Ambilight brightness setting or its "on stop" choice; colours, effects, presets.
- **Brightness:** WLED's own master brightness, so it works with capture running or stopped. Wire scale 1–100 percent.
- **Approaches:** (picked) iPhone → TV → WLED, reusing the pairing and the configured address. (rejected) iPhone → WLED directly: second address setup, outside the paired connection.
- **Unavailable:** card disabled when not set up or unreachable; hidden when the TV app is older.
- **Constraints:** additive to controls v1; status must stay inside the 10 s deadline with WLED offline; no TV install unless asked.
- **Verified on the strip 2026-12-01 (owner):** "off" stays dark while capture streams, and brightness applies during capture.
