# Device Reader 📱

A lightweight Android security auditor and integrity checker built with **Kotlin** and **Jetpack Compose**. 

### 📸 Preview
<img src="https://raw.githubusercontent.com/soklimkhy/device_reader_android12/main/qwee.png" alt="App Screenshot" width="300">

---

### 🛡️ Key Audits
* **Emulator Detection:** Scans for x86 architecture, fake GPU renderers (Goldfish/SwiftShader), and specific build tags.
* **Root & Integrity:** Checks for `su` binaries, SELinux status, bootloader state, and **Zygisk/Magisk** memory maps.
* **Identity & Network:** Collects IP/MAC addresses, SIM operator info, and hardware identifiers (IMEI/Serial).
* **Security Risk:** Monitors for active VPNs, ADB debugging, and Developer Options.

### 📊 Scoring Logic
The app assigns a **Risk Score** to provide a final verdict:
- **0:** ✅ Safe
- **1-3:** ⚠️ Suspicious
- **4+:** ❌ High Risk (Likely Emulator/Rooted)

### 🛠️ Tech Stack
- **UI:** Jetpack Compose (Material 3)
- **Language:** Kotlin
- **Target:** Android 12+ (API 31+)

---

### 🚀 Quick Start
1. Clone the repo: `git clone https://github.com/soklimkhy/device_reader_android12.git`
2. Open in **Android Studio**.
3. Build and Run on a physical device or emulator.

*Disclaimer: For educational and security auditing purposes only.*

### 🚀 Setup and Installation
1. Clone the repository:
   ```bash
   git clone [https://github.com/soklimkhy/device_reader_android12.git](https://github.com/soklimkhy/device_reader_android12.git)
