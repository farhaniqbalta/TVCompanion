# TVCompanion

<img src="brand/banner.svg" width="320" alt="TVCompanion logo" />

**Turn a Google TV into a calm, local-first hub for the room, controlled from your iPhone.**

[![Android TV](https://github.com/farhaniqbalta/TVCompanion/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/farhaniqbalta/TVCompanion/actions/workflows/android.yml)
[![iPhone and iPad](https://github.com/farhaniqbalta/TVCompanion/actions/workflows/ios.yml/badge.svg?branch=main)](https://github.com/farhaniqbalta/TVCompanion/actions/workflows/ios.yml)

TVCompanion is an Android TV app with an iPhone and iPad companion. The TV receives AirPlay, turns music into visuals, matches an LED strip to the picture, controls the room's smart light and shows quiet notifications. The iPhone is its remote and control panel. It has no cloud service, accounts or analytics of its own: devices talk to each other over your home network.

**Kotlin** · **C++ / JNI** · **OpenGL ES (GLSL)** · **SwiftUI** · **AIDL** · **Mutual TLS**

<img src="docs/images/tv-home.png" alt="TVCompanion home screen on the TV: Your light, Quiet updates, AirPlay and Ambilight cards" />

## What it does

| | On the TV | From the iPhone |
|---|---|---|
| **Smart light** | Power, brightness and colour presets for a Bardi (Tuya) bulb over the local network. Every change is confirmed by reading the lamp back. | On/off and colour presets in the Controls tab |
| **Ambilight** | Screen capture drives a WLED LED strip around the TV in real time, with Cinema, Responsive and Soft styles | Start and stop, pick a style, and set the strip's power and brightness |
| **AirPlay** | A receiver inside the app for Mac extended desktop, iPhone mirroring and music, built on [UxPlay](https://github.com/FDH2/UxPlay) | Background listening on/off |
| **Ambient** | Music visualizers that react to the beat and colour the room: Aurora, Strings, Slow Dusk, Chromatic Flow, Edge Orbit, Bounce and Mirror Bars | Open or close with a chosen look |
| **Notifications** | Small, dismissible overlays over whatever is playing, with source filters and privacy modes | Send normal or urgent messages, or switch the receiver on/off |
| **Remote** | | Google TV Remote v2: D-pad, media keys, voice and keyboard |

<table>
<tr>
<td><img src="docs/ambient-lighting/images/strip-setup.png" alt="Ambilight strip setup: a 129-LED strip mapped around the screen (40 top, 23 right, 41 bottom, 25 left), first LED bottom left, running clockwise" /></td>
<td><img src="docs/images/ambient-bounce.png" alt="Bounce Ambient look: a glowing ball on black; magenta and violet light where it hits the edges" /></td>
</tr>
</table>

*Bounce, right, is built for Ambilight: each time the ball hits an edge, that part of the LED strip lights up in the room.*

<p align="center"><img src="docs/images/ios-controls.png" width="300" alt="iPhone Controls tab: TV connected; tiles for Light (on, blue), Ambilight, Ambient, AirPlay (playing) and Notifications (listening); light colour swatches" /></p>

*The iPhone Controls tab: each tile shows only the state the TV confirmed, and the light tile takes on the lamp's colour.*

## Engineering highlights

- **Media kept in its own process.** AirPlay networking, decoding and rendering run in a private `:airplay` process. The main app controls it through a small AIDL interface, and no media frames cross that boundary.
- **Secure control from the phone.** The Controls tab uses mutual TLS, a server key held in AndroidKeyStore, keys pinned on both sides and pairing by code ([contract](contracts/controls-v1.md)). Commands set an explicit state instead of toggling, and the app shows only what the TV confirms.
- **Features fail alone.** Each one has its own entry point, so a lamp that doesn't answer never blocks AirPlay or Ambilight.
- **Beat tracking in C++.** The visualizers follow the tempo of the music, not just loud moments. Tests cover off-beat bass, missing kicks, silence and noise.
- **Visuals that adapt.** If a look can't hold 30 fps, it drops to 540p by itself. The looks also avoid flashes and limit brightness swings, with photosensitive viewers in mind.
- **Quiet when idle.** The TV app doesn't poll devices or hold wake locks in the background.

## Two problems worth reading about

**Why does YouTube stutter while Ambilight runs?** With screen capture on, 1080p video fell from 30 to about 11 fps on the test TV. Changing the capture size and format made no difference. A Perfetto trace showed why: for each captured frame, one call in the TV maker's graphics code takes about 75 ms, almost all of it CPU time. It most likely converts the picture into a form the GPU can read. An ordinary app can't change that, so the capture code stayed as it was and the limit is documented. [Read the investigation](docs/research/ambilight-capture-bottleneck.md).

**Where was the CPU going?** Debug builds compiled the native code without optimization, and the TV runs a debug build every day. Turning on `-O2` cut the AirPlay receiver thread from about 34% to 3% of one core, and music analysis from about 19% to 5%. [See the measurements](docs/VERIFICATION.md#native--o2-in-debug-builds-2026-11-23-pr-19).

## Architecture

```mermaid
flowchart LR
  subgraph iPhone["iPhone / iPad (SwiftUI)"]
    Remote["Remote tab"]
    Send["Send message"]
    Controls["Controls tab"]
  end
  subgraph TV["Google TV — single APK"]
    subgraph Main["main process"]
      Gateway["ControlService<br/>mutual TLS :7380"]
      Notify["Notification receiver<br/>HTTP :8766"]
      Light["LightController → Tuya LAN"]
      Amb["Ambilight capture<br/>and strip control → WLED"]
    end
    subgraph AirPlayProc[":airplay process"]
      Receiver["AirPlay receiver<br/>UxPlay + MediaCodec"]
      Ambient["Ambient visualizer<br/>GLSL"]
    end
  end
  Remote -- "Google TV Remote v2 (TLS)" --> TV
  Send -- "notification v1" --> Notify
  Controls -- "controls v1" --> Gateway
  Gateway --> Light
  Gateway --> Amb
  Gateway --> Notify
  Gateway -- "AIDL, control only" --> Receiver
  Receiver --> Ambient
```

The Android code is split into `core` (domain, design system, Ambilight engine), `features` (screens and services), `integrations` (Tuya, AirPlay runtime, native receiver) and `ipc`. The iOS app keeps its wire formats and state logic in a tested Swift package (`TVCompanionKit`). See [architecture](docs/ARCHITECTURE.md) and [decisions](docs/DECISIONS.md).

## Security model

| Channel | Protection | Notes |
|---|---|---|
| iPhone Controls → TV | Mutual TLS; both keys pinned at pairing | 6-digit pairing code, up to 4 devices, at most 2 connections, 10 s deadline per request |
| iPhone Remote → TV | Google TV Remote v2 TLS, pinned | The TV's own remote service |
| Notifications → TV | **Plaintext HTTP + PIN**, LAN only | An accepted, documented risk that keeps iOS Shortcuts automations working; notifications are display-only. The planned move to App Intents over the secure channel is in [decision 22](docs/DECISIONS.md#notification-transport--2026-11-22). |

Known open items, such as the connection-slot exhaustion limit, are tracked in [verification](docs/VERIFICATION.md).

## Measured performance

Measured in November 2026 on the test TV (4 cores, 1.4 GB RAM):

| Measure | Result |
|---|---|
| Visualizers, with AirPlay music playing | All seven hold 30 fps; two of them do it at 540p |
| GPU time per frame | 9–15 ms, depending on the look |
| Idle in the background | About 1% CPU and 78 MB of memory |
| Ambilight capture | About 19% of one core |

Occasional single frames take longer while Ambilight is capturing. Details are in the [performance audit](docs/VERIFICATION.md#ambient-performance-audit--2026-11-22) and the [Mirror Bars results](docs/VERIFICATION.md#ambient-beat-tracking-and-mirror-bars-2026-11-23-pr-18).

## Repository layout

| Path | What's inside |
|---|---|
| [`android/`](android/) | The Android TV app (Kotlin, single APK, `:airplay` process, native receiver via NDK) |
| [`ios/`](ios/) | The iPhone/iPad companion (SwiftUI) and its Swift packages |
| [`contracts/`](contracts/) | Wire contracts: [notifications v1](contracts/notifications-v1.md) and [Quick Controls v1](contracts/controls-v1.md) |
| [`docs/`](docs/) | Architecture, decisions, design notes, verification records and history |

## Getting started

Requirements: JDK 17, Android SDK 34, NDK 27.2.12479018 and CMake 3.22.1 for the TV app; Xcode 16+ (iOS 17+) for the companion. No device credentials or signing secrets are needed to build or run the tests.

```sh
# Android TV app
python3 scripts/prepare-airplay-native.py        # fetches and verifies pinned native dependencies
cd android && ./gradlew test :app:assembleDebug  # APK: android/app/build/outputs/apk/debug/app-debug.apk

# iPhone/iPad app
swift test --package-path ios/TVCompanionKit
xcodebuild -project ios/TVCompanion.xcodeproj -scheme TVCompanion -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

Then follow [Android setup](docs/ANDROID_SETUP.md) to install the app, provision the light, set up notifications and pair the iPhone. The [iOS guide](ios/README.md) covers pairing the remote.

## Status and limits

This is a personal project, not a store release. It is tested on one home setup: a Skyworth Google TV on Android 14, an iPhone 12 Pro Max, an 11-inch iPad Pro, a Bardi RGBWW bulb and a WLED strip.

- The native receiver is built only for that TV's 32-bit ARM processor.
- On that TV, Ambilight slows YouTube at 720p and above. At 480p it stays at 30 fps.
- Copy-protected video isn't supported over AirPlay.

## How it was built

TVCompanion is developed with AI coding assistants (Claude Code and Codex); their commits carry co-author trailers. The maintainer owns the product direction, the design and security decisions, and acceptance: every feature here was tested on the real TV and devices, and several AI proposals were rejected or reworked along the way (see [verification](docs/VERIFICATION.md) and [decisions](docs/DECISIONS.md)). Phase-by-phase detail is in the [project history](docs/PROJECT_HISTORY.md).

## Built with

The AirPlay protocol work comes from [UxPlay](https://github.com/FDH2/UxPlay) (GPLv3) and the projects it builds on. TVCompanion adds a small set of [patches](android/integrations/uxplay-native/patches), Android decoding and audio output, the separate process, the visualizers and the interface. It also uses [libplist](https://github.com/libimobiledevice/libplist), [OpenSSL](https://github.com/openssl/openssl) and Apple's [ALAC decoder](https://github.com/macosforge/alac). The build script downloads pinned versions and checks each one.

## Documentation

[Architecture](docs/ARCHITECTURE.md) · [Decisions](docs/DECISIONS.md) · [Design](docs/DESIGN.md) · [Verification](docs/VERIFICATION.md) · [Android setup](docs/ANDROID_SETUP.md) · [iOS](ios/README.md) · [Contributing](CONTRIBUTING.md) · [Provenance](docs/PROVENANCE.md) · [Licence assessment](docs/LICENSE_COMPLIANCE.md)

## License

No license has been chosen for TVCompanion's own code yet, so being public doesn't make it open source. Reused components keep their own licenses, including UxPlay's GPLv3. See [source provenance](docs/PROVENANCE.md) and the [licence assessment](docs/LICENSE_COMPLIANCE.md).
