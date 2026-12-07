# SpaceTravel Link — MOONDROP Space Travel 2 (MD-TWS-046)

Clean-room, **100% Kotlin + Jetpack Compose + Material 3 Expressive** companion app for the **MOONDROP Space Travel 2** true wireless earbuds.

## Key Capabilities
- **Qualcomm GAIA v3 over Bluetooth Classic SPP/RFCOMM** (`00001101-0000-1000-8000-00805F9B34FB`, Vendor `0x001D`).
- **Live Battery Readout (`Feature 0x0D, Cmd 0x01`)**: Left & Right earbud battery polling with expressive spring indicators.
- **ANC / Transparency / Off (`Feature 0x08, Cmd 0x03 / 0x04 / 0x29`)**: Hardware-verified bitmask switching (`0x01` Off, `0x02` ANC, `0x04` Transparency) with read-after-write confirmation.
- **5-Band Parametric EQ (`Feature 0x05, Cmd 0x01–0x06`)**:
  - Interactive 20 Hz–20 kHz logarithmic Compose Canvas curve powered by standard RBJ biquad equations.
  - Exact big-endian 7-byte Bluetrum PEQ band framing (`[freq u16][Q*4096 u16][type u8][gain*60 i16]`) and auto pre-gain (`-(peak + 0.2) dB`).
  - AutoEQ / Squiglink `.txt` filter import & export.
- **Built-in GAIA v3 Lab / Probe Console**: Inspect live TX/RX hex frames and test `DAC_GAIN (0x0F)`, `ONEBRINGTWO (0x14)`, and `VOICE (0x0E)` directly against your earbuds.
- **Demo Mode**: Explore every screen and interactive PEQ curve even without earbuds connected.

## Optional Custom Assets
All graphics render out-of-the-box with built-in clean vector drawables. If you want to substitute your own local photos/graphics, see `app/src/main/res/drawable/README_ASSETS.md`.

## Build
Open in Android Studio (Meerkat / Narwhal or newer) with JDK 17+ and run:
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
