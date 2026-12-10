# Skylanders NFC Key & UID Scanner

A single-file web application (`skylanders_nfc_scanner.html`) for scanning Skylanders NFC figures on Android Chrome, deriving all 16 MIFARE Classic 1K Sector Key A values using the `tnp3xxx.py` algorithm, and inspecting, editing, and exporting **1,024-byte `.dump`** files (as well as `.keys`, `.mct`, and `.eml` formats).

---

## Features

* **Exact `tnp3xxx.py` Key A Derivation (`BigInt`):**
  * Uses the fixed Sector `00` Key A (`4B0B20107CCB`).
  * Computes Sectors `01`–`15` via 48-bit MSB CRC (`pseudo_crc48`) with little-endian 64-bit packing (`DataView.setBigUint64`).
* **Web NFC (`NDEFReader`) Scanning & Iframe Detection:**
  * Automatically detects whether the app is running inside an embedded `<iframe>` and offers **Open in Top-Level Tab** and **Download Standalone HTML** helpers.
  * Captures `event.serialNumber` (4-byte UID) and displays any NDEF records found on the tag.
* **Manual 4-Byte UID Entry & Validation:**
  * Accepts 8 hex characters (`0-9`, `A-F`) and automatically strips colons, spaces, or dashes (e.g., `4A:1B:2C:3D` $\rightarrow$ `4A1B2C3D`).
  * Includes quick **Sample UID** presets for testing.
* **1,024-Byte `.dump` Builder, Parser, Hex Editor & Exporter:**
  * **Build Template `.dump`:** Generates a 1,024-byte (64-block) MIFARE Classic 1K image with the UID, Block 0 BCC checksum (`uid[0] ^ uid[1] ^ uid[2] ^ uid[3]`), standard access bits, and all 16 derived Key A values placed in the sector trailers.
  * **Load or Paste Existing Dumps:** Imports raw 1,024-byte binary `.dump` / `.bin` files, MIFARE Classic Tool (`.mct`) text dumps with `+Sector:` headers, 64-line `.eml` hex files, or pasted hex streams.
  * **Metadata & Inline Hex Editor:** Identifies Toy Type IDs and Variant IDs from Block 1, checks all 16 trailer Key A bytes against the UID's derived keys, lets you apply a Toy Type preset or click any of the 64 blocks to edit its 16 hex bytes inline, and exports `<UID>_<character>.dump`, `.mct`, and `.eml` files.
* **MIFARE Classic Tool (MCT) Key Exports:**
  * Copy individual sector keys, copy all 16 keys at once, download `<UID>_skylanders.keys`, or generate a blank `<UID>_skylanders.eml` template matching `tnp3xxx.py -eml`.

---

## Browser & NFC Requirements

* **Top-Level Context Required:** Chrome's Web NFC API (`NDEFReader`) requires a **top-level browser tab** over **HTTPS** (or `localhost`). It cannot scan hardware NFC tags inside an embedded `<iframe>` (such as an inline app preview or a Google Sites embed).
* **Browser Sandbox Note:** Web NFC in mobile browsers reads tag serial numbers (`serialNumber`) and NDEF records, whereas raw MIFARE Classic Crypto1 sector authentication/reading is handled natively by tools like **MIFARE Classic Tool (MCT)** on Android using the exported `.keys` file—or you can build/edit/export 1,024-byte `.dump` files directly in the app.

---

## Quick Start & Hosting

1. **Open or Host `skylanders_nfc_scanner.html`:**
   * Upload `skylanders_nfc_scanner.html` to a top-level HTTPS host (such as **GitHub Pages**, **Netlify**, or **Vercel**), or use the **Download Standalone HTML** button in the app.
2. **Scan on Android Chrome:**
   * Open the top-level HTTPS URL in **Chrome for Android** with NFC enabled.
   * Tap **Tap Skylanders Figure (Web NFC)** and hold the figure against your phone's NFC antenna.
3. **Generate Keys & `.dump` Files:**
   * Review the 16 derived Key A values and download `.keys` or `.eml`.
   * Use **Build Template .dump** or **Load .dump / .mct / .eml** in Step 2 to inspect blocks, edit bytes, and export a 1,024-byte `.dump` file.

---

## Attribution & License

* Key A derivation algorithm ported from public-domain `tnp3xxx.py` (originally written by Vitorio Miliano and updated to Python 3 by Adrian 'vifino' Pistol under **CC0 1.0 Universal**).