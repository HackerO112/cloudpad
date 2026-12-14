# CloudPad — Bluetooth HID Game Controller

CloudPad turns an Android phone (Android 9–16 / API 28–36) into a true wireless **Bluetooth HID Gamepad** (`BluetoothHidDevice` + `SUBCLASS2_GAMEPAD`) for cloud gaming on Windows PC, Android TV, Linux/Steam, macOS/iPad, or a second phone—with zero root required.

## Highlights
- **4 Authentic Hardware Controller Layouts**: Switch live between **Xbox Series Wireless** (asymmetric sticks, faceted 8-way dish D-pad, glossy ABXY spheres with acrylic rims, View/Xbox Guide/Menu/Share), **PlayStation DualSense** (two-tone shell, segmented 4-way D-pad, `△ ○ □ ×` geometric buttons, clickable Touchpad with micro-dot grid & cyan lightbars), **Nintendo Switch Pro** (`ZL`/`L`/`R`/`ZR`, Neon Blue/Red grips, classic cross D-pad, Nintendo `X/Y/A/B`, `-`/`Home`/`+`/`Capture`), and **Arcade 6-Button Classic** (`X, Y, L1` / `A, B, R1` staggered plunger deck & cabinet corner fasteners).
- **Customizable Drag-and-Drop Screen Layouts + 1-Tap Auto-Adjust**: Reposition any of the 11 controller zones (`LT`, `LB`, `RB`, `RT`, Left Stick, Right Stick, D-Pad, Face Cluster, `L3`, `R3`, Center Utility) anywhere inside the safe deck, scale individual controls (`0.75x–1.35x`), or apply automatic responsive screen presets (**Auto**, **Claw**, **Compact**, **Large**) persisted across sessions.
- **1-Tap Target Platform Profiles & Direct Host Scan/Pair**: Scan nearby hosts in-app with one-tap `createBond()` -> automatic HID gamepad connection (avoiding Android Settings A2DP/HFP `"Cannot connect"` failures), 12s watchdog timeout recovery, and instant mapping presets for **Windows PC**, **Linux / Cloud Web** (W3C 1:1 sequential buttons, triggers & D-Pad), **Steam (evdev)**, **Android / TV**, and **macOS / iPad**.
- **Standard 14-Byte HID Gamepad Report + Optional Gyro Aim**:
  - Left & Right 16-bit signed analog sticks (`X`, `Y`, `Z`, `Rz`) + optional `TYPE_GYROSCOPE` motion aiming
  - 8-bit analog triggers (`Brake` / `Accelerator` for `LT`/`RT`, `L2`/`R2`, `ZL`/`ZR`) plus digital trigger/D-Pad W3C parity
  - 8-way D-pad Hat Switch + 18 digital buttons (`L3`/`R3`, View/Create/-, Menu/Options/+, Guide/PS/Home, Share/Capture/Touchpad, plus Switch A/B & X/Y label-match option)
- **Zero Idle CPU & Target Optimization**: Event-driven HID dispatch on a dedicated single-thread executor (`0%` background polling when idle), R8 minification & resource shrinking, and ART baseline profile tuned for Android 16 / 3GB RAM / Unisoc T603 devices.

## Build & Verify
```bash
# Optional for signed release builds: create gitignored keystore.properties
# storeFile=keystore/your-release.jks
# storePassword=...
# keyAlias=...
# keyPassword=...
./gradlew testDebugUnitTest lint assembleDebug assembleRelease
```
