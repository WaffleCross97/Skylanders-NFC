# Skylander GitHub Dumper (`Skylanders-NFC`)

An Android application written in Kotlin that reads raw MIFARE Classic 1K NFC tags (Skylanders figures), derives sector keys per UID, saves a 1,024-byte `.dump` locally, and uploads it directly to GitHub (`wafflecross97/Skylanders-NFC`) via the GitHub Contents REST API—paired with a companion `index.html` page hosted on GitHub Pages.

---

## Features

- **Native Android NFC (`MifareClassic`):** Uses Android's `NfcAdapter.ReaderCallback` to connect to NFC-A / MIFARE Classic 1K tags on a background thread.
- **Per-Sector Key A Derivation:** Authenticates Sector `00` with `4B0B20107CCB` and computes Sectors `01`–`15` Key A values from the tag's 4-byte UID using the `tnp3xxx` CRC-48 algorithm.
- **Local & Cloud `.dump` Storage:** Assembles a 1,024-byte binary `.dump` file locally and pushes Base64-encoded dumps to `dumps/<UID>_<timestamp>.dump` in your GitHub repository.
- **GitHub Pages Web Page (`index.html`):** Hosts the web view at `https://wafflecross97.github.io/Skylanders-NFC/` alongside the Android project files.
- **Repo Helper Scripts:** Includes `upload repo.bat` and `update repo.bat` for quick local Git commits, pushes, and pulls on Windows.

---

## Requirements

- **Android Device:** Phone with NFC hardware that supports `MifareClassic` (typically NXP-based NFC controllers).
- **Android Studio / Gradle:** Android Studio (Kotlin DSL `.kts` Gradle setup) to build the APK.
- **GitHub Personal Access Token (PAT):**
  - Fine-grained PAT scoped to `wafflecross97/Skylanders-NFC`
  - **Repository permissions:** `Contents` set to **Read and write**

---

## Project Structure

```text
Skylanders-NFC/
├── app/
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/waffle/skylanders/MainActivity.kt
│       └── res/xml/tech_filter.xml
├── build.gradle.kts
├── index.html
├── settings.gradle.kts
├── update repo.bat
├── upload repo.bat
└── README.md

