# เขียนครับ สำหรับ Android (KhianKrub for Android)

แอปพลิเคชันแก้ไขและอ่านเอกสาร `.docx` / `.odt` / `.doc` / `.rtf` / `.txt` / `.md` สำหรับ **Android 11 ขึ้นไป** (`minSdk = 30`, `targetSdk = 35`, เวอร์ชันปัจจุบัน `0.21.1-android.16`) พัฒนาจากเอนจิน [chanonss/kruboffice-desktop](https://github.com/chanonss/kruboffice-desktop) (`sources/khiankrub` v0.21.1) ด้วยสถาปัตยกรรม **Native Kotlin + Jetpack Compose + Rust Engine ผ่าน UniFFI**

## ความสามารถเด่น
- **เรนเดอร์เอกสารแม่นยำและลื่นไหล:** ใช้เอนจินจัดหน้าภาษาไทย + Vello CPU renderer แบบ layout-diff strip patch และ triple-buffered swapchain
- **พิมพ์ไทยและคีย์บอร์ดสมบูรณ์:** ซิงก์ `BaseInputConnection` กับ Gboard / คีย์บอร์ดไทย และรองรับโหมด **คีย์บอร์ดภายนอก (`Ctrl+C/X/V/A/Z/Y/S/F`)** + **โหมดอ่านอย่างเดียว**
- **รองรับทั้งทัชสกรีนและเมาส์บนแท็บเล็ต:** ลากจุดคลุมดำข้ามหน้าด้วยนิ้ว, ซูมสองนิ้วแบบรักษาสัดส่วน, **คลิกซ้ายลากคลุมดำด้วยเมาส์** (ข้ามบรรทัด/ข้ามหน้า, ดับเบิลคลิกเลือกคำ, `Shift+คลิก`) และ **คลิกขวาเปิดเมนู ตัด/คัดลอก/วาง**
- **จัดการรูปภาพในเอกสาร:** แตะเลือกรูป, ลากมุม/ขอบเพื่อย่อ-ขยายพร้อมพรีวิวขนาด, ลากย้ายรูปอิสระ, หมุน 90° และปรับการจัดวางข้อความ (Inline / Square / Tight / Top & Bottom / Behind / In Front of Text)
- **บันทึก `.docx` และส่งออก `.pdf` พร้อมอัปเดต `MediaStore`:** แสดงขนาดไฟล์จริงทันทีในตัวเลือกไฟล์ของระบบและแอปอื่น (เช่น Gemini) รวมถึงรองรับเปิดเอกสารเข้ารหัสและกู้คืนร่างอัตโนมัติ

## ดาวน์โหลดและติดตั้ง APK (GitHub Releases / `dist/`)

ไฟล์ APK ที่คอมไพล์และลงลายเซ็นพร้อมติดตั้งแล้วเผยแพร่อยู่ในหน้า **Releases** (และสร้างลงโฟลเดอร์ `dist/` เมื่อบิวต์เอง):

- **`KhianKrub-0.21.1-v16-arm64-v8a.apk`** (หรือ `KhianKrub-0.21.1-android11-arm64-v8a.apk`) — แนะนำสำหรับมือถือ/แท็บเล็ต Android 11+ ทั่วไป (64-bit ARM)
- **`KhianKrub-0.21.1-android11-universal.apk`** — รวมทุกสถาปัตยกรรม (`arm64-v8a`, `armeabi-v7a`, `x86_64`) ใช้ได้กับทุกเครื่อง
- **`KhianKrub-0.21.1-android11-armeabi-v7a.apk`** — สำหรับเครื่อง ARM 32-bit
- **`KhianKrub-0.21.1-android11-x86_64.apk`** — สำหรับ emulator หรือแท็บเล็ต x86_64

> **หมายเหตุการลงนาม APK:** `release` build ในชุดนี้ลงนามด้วย debug keystore มาตรฐานของ Android SDK เพื่อให้ติดตั้งทดสอบบนเครื่องจริงได้ทันที หากต้องการเผยแพร่ขึ้น Google Play Store หรืออัปเดตระยะยาว กรุณาตั้งค่า `signingConfigs` ด้วย release keystore ของคุณเองใน `android/app/build.gradle.kts`
> **หมายเหตุสำหรับ GitHub:** ไฟล์ `.apk` และโฟลเดอร์ build ถูกตั้งค่าไว้ใน `.gitignore` แล้ว ให้อัปโหลดซอร์สโค้ดขึ้น Git Repository และอัปโหลดไฟล์ `.apk` พร้อม `SHA256SUMS.txt` ขึ้นแท็บ **GitHub Releases** (รองรับไฟล์ละสูงสุด 2 GB)

## ฟอนต์ที่ติดตั้งมาพร้อมแอป (`android/app/src/main/assets/fonts/`)

- **TH Sarabun New (v1.35)** — ฟอนต์มาตรฐานเอกสารราชการไทย (`Regular`, `Bold`, `Italic`, `BoldItalic`) ตั้งเป็นฟอนต์เริ่มต้นของเอกสารใหม่ (16 pt, กระจายแบบไทย / `thaiDistribute`)
- **ฟอนต์ไทยฟรีจาก Google Fonts (SIL OFL 1.1):**
  - `Sarabun`
  - `Prompt`
  - `Kanit`
  - `IBM Plex Sans Thai`
  - `Noto Sans Thai` และ `Noto Serif Thai`
- **ฟอนต์เอกสารสากลเทียบเท่าชุดสำนักงาน (SIL OFL 1.1):**
  - `Carlito` (เทียบเท่า Calibri), `Caladea` (เทียบเท่า Cambria), `Arimo` (เทียบเท่า Arial), `Tinos` (เทียบเท่า Times New Roman), `Cousine` (เทียบเท่า Courier New)
- **นำเข้าฟอนต์เพิ่มเองได้** ผ่านเมนูฟอนต์ในตัวแอป (`.ttf` / `.otf` / `.ttc`) และอ่านฟอนต์ระบบของ Android (`/system/fonts`, `/product/fonts`, `/system_ext/fonts`)

## โครงสร้างโปรเจกต์

- `engine/` — Rust workspace (`wordcraft-*` + bridge crate ใหม่ `crates/khiankrub-ffi` ด้วย `uniffi = "0.33"`)
- `android/` — โปรเจกต์ Android (Kotlin + Jetpack Compose + JNI libraries ใน `app/src/main/jniLibs/`)
- `licenses/` — เอกสารสัญญาอนุญาตทั้งหมดของแอปและฟอนต์ (`LICENSE`, `NOTICE`, `licenses/fonts/*`)
- `dist/` — ไฟล์ APK ที่ build พร้อมใช้งานและ `SHA256SUMS.txt`
- `build-apk.sh` — สคริปต์สำหรับคอมไพล์และทดสอบใหม่ทั้งโปรเจกต์

## สัญญาอนุญาต (Licensing)

- โค้ด Android (Kotlin / Jetpack Compose) และ Rust UniFFI bridge (`engine/crates/khiankrub-ffi`) ใช้สัญญาอนุญาต **Apache License 2.0** ([LICENSE](LICENSE), [NOTICE](NOTICE))
- เอนจินเอกสารต้นน้ำ (`engine/crates/*`) จาก KhianKrub / kruboffice-desktop / WordCraft ใช้สัญญาอนุญาต **`MIT OR Apache-2.0`**
- ฟอนต์จาก Google Fonts ใช้สัญญาอนุญาต **SIL Open Font License 1.1** (`licenses/fonts/OFL-*.txt`, `licenses/fonts/LICENSE-Arimo.txt`, `licenses/fonts/LICENSE-Cousine.txt`)
- ฟอนต์ **TH Sarabun New v1.35** (SIPA / อ.ศุภกิจ เฉลิมลาภ) เผยแพร่เป็นไฟล์ข้อมูลฟอนต์แยกอิสระโดยไม่แก้ไขดัดแปลงภายใต้ **GPL-2.0-or-later with Embedded Document-Font Exception** (`licenses/fonts/LICENSE-THSarabunNew.txt`, `licenses/fonts/GPL-2.0.txt`)

## วิธีคอมไพล์ซ้ำด้วยตนเอง

```bash
./build-apk.sh
```

ต้องติดตั้ง Rust (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`), `cargo-ndk`, JDK 17 และ Android SDK/NDK API 30+ (ค่าเริ่มต้นในสคริปต์อ้างอิง `$HOME/toolchains/jdk-17` และ `$HOME/toolchains/android-sdk`)
