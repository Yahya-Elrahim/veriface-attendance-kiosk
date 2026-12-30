<div align="center">

<img src="docs/images/logo.jpg" alt="VeriFace Kiosk Logo" width="112" style="border-radius: 24px;" />

# VeriFace Kiosk

**Production-grade, offline-first, touchless biometric face recognition attendance kiosk for Android.**

Built with **Kotlin**, **Jetpack Compose**, **Material 3**, **CameraX**, **ML Kit Face Detection**, **Room**, and **WorkManager** — engineered around a clean, backend-agnostic OpenAPI 3.0 REST contract.

<p>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" />
  <img alt="CameraX + ML Kit" src="https://img.shields.io/badge/On--Device_AI-CameraX_%2B_ML_Kit-10B981?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Offline First" src="https://img.shields.io/badge/Offline--First-Room_%2B_WorkManager-C4962C?style=for-the-badge" />
  <img alt="OpenAPI 3.0" src="https://img.shields.io/badge/API_Spec-OpenAPI_3.0-6BA539?style=for-the-badge&logo=openapiinitiative&logoColor=white" />
  <img alt="Bilingual RTL" src="https://img.shields.io/badge/i18n-EN_%7C_AR_(RTL)-15325B?style=for-the-badge" />
  <img alt="PRs Welcome" src="https://img.shields.io/badge/PRs-Welcome-10B981?style=for-the-badge" />
</p>

<p>
  <a href="#quick-start">Quick Start</a> •
  <a href="#ui-experience">UI Showcase</a> •
  <a href="#architecture">Architecture</a> •
  <a href="#backend-api-contract">API Contract</a> •
  <a href="#customization-guide-white-label-in-minutes">White-Label</a> •
  <a href="#faq--troubleshooting">FAQ</a> •
  <a href="#security--privacy">Security</a>
</p>

<p>
  <sub><b>Min SDK:</b> API 24 (Android 7.0+) &nbsp;|&nbsp; <b>Camera:</b> On-Device ML Kit &nbsp;|&nbsp; <b>Sync:</b> Offline-First Room + WorkManager &nbsp;|&nbsp; <b>Languages:</b> English &amp; Arabic (RTL)</sub>
</p>

<br />

<img src="docs/images/hero-banner.jpg" alt="VeriFace Kiosk Hero Banner" width="100%" />

</div>

---

## Why Teams & Developers Fork VeriFace Kiosk

Most open-source attendance demos stop at a fragile camera preview. **VeriFace Kiosk** is built to run all day on a wall-mounted lobby tablet without freezing, dropping punches, or locking you into a single backend stack:

| Capability | What You Get Out of the Box |
| :--- | :--- |
| **Touchless Smart-Auto Flow** | Ambient standby clock wakes automatically when a face enters view, verifies liveness, punches check-in/out, celebrates, and fades back to standby. |
| **On-Device Face Matching** | CameraX + ML Kit face detection, landmark alignment, consensus frame matching, and blink-based anti-spoofing — zero cloud round-trip during recognition. |
| **True Offline-First Sync** | Attendance punches save instantly to local **Room** DB with idempotent `client_uuid` keys and auto-flush via **WorkManager** once connectivity returns. |
| **Zero-Password Device Pairing** | One-time Admin verification generates a dedicated per-branch `X-Device-Key` (`POST /api/v1/device/register`). No admin credentials stay stored on the kiosk. |
| **Backend-Agnostic REST Spec** | Drop in **Spring Boot**, **Node.js**, **FastAPI**, **Django**, or **PHP/MySQL** using the flat-JSON contract in [`docs/openapi-kiosk-v1.yaml`](docs/openapi-kiosk-v1.yaml). |
| **Voice Greetings & Bilingual RTL** | Built-in **English & Arabic (RTL)** UI plus on-device `TextToSpeech` welcome/goodbye greetings with customizable phrases and notification chimes. |
| **Role-Protected Admin Console** | Salted-hash Admin PIN gate, face enrollment gallery, batch sync queue monitor, employee detail views, audit log viewer, and one-tap CSV export. |
| **White-Label Ready** | Clean Material 3 theme tokens (`Deep Royal Navy`, `Champagne Gold`, `Emerald`), dark/light mode, custom brand badge, and configurable deep links. |

---

## UI Experience

<div align="center">
  <img src="docs/images/ui-showcase.jpg" alt="VeriFace Kiosk UI Showcase: Standby, Live Scan, Success Confirmation, Admin Dashboard" width="100%" />
</div>

1. **Ambient Standby Overlay** — Low-distraction executive clock screen that prevents screen glare and keeps reception walls sleek until someone walks up.
2. **Live Biometric Scanner** — Real-time CameraX preview with geometric targeting reticle, optional facial landmark mesh, lighting/pose guidance, and multi-frame consensus verification.
3. **Celebratory Confirmation** — Full-screen animated check-in/check-out overlay displaying employee name, department, timestamp, and spoken greeting before smoothly dissolving back to standby.
4. **Admin & Sync Control Center** — Edge-to-edge Material 3 dashboard with live roster sync, face enrollment gallery, offline queue status, audit logs, and configurable kiosk rules.

---

## Built for Real-World Reception & Entrance Walls

<div align="center">
  <img src="docs/images/reception-kiosk.jpg" alt="VeriFace Kiosk mounted on a modern office reception wall" width="100%" />
</div>

- **Edge-to-Edge Adaptive UI** — Proper `statusBarsPadding()` and `navigationBarsPadding()` across every screen and full-screen dialog, ready for phones, tablets, and wall-mounted displays.
- **No Unattended Deadlocks** — Automatic retry/backoff on flaky lobby Wi-Fi, graceful camera pause/resume when returning from standby, and 48dp+ accessible touch targets throughout.
- **Configurable Anti-Passback & Shift Logic** — Tune confidence threshold, consensus frame count, blink requirement, cooldowns, re-entry rules, and punch direction (`AUTO`, `CHECK_IN`, `CHECK_OUT`) from Settings.

---

## Architecture

<div align="center">
  <img src="docs/images/architecture.jpg" alt="VeriFace Kiosk Edge-to-Cloud Architecture" width="100%" />
</div>

```mermaid
flowchart LR
    subgraph Kiosk["Android Kiosk Tablet (Edge)"]
        CAM["CameraX Feed"] --> ML["ML Kit Detection\n& Liveness Check"]
        ML --> MATCH["On-Device Embedding\nMatcher & Consensus"]
        MATCH --> ROOM[("Room Local DB\n(Roster + Queue)")]
        MATCH --> UI["Compose M3 UI\n+ TTS Greetings"]
        ROOM --> WM["WorkManager\nRetry Sync Worker"]
    end

    WM -->|"HTTPS + X-Device-Key\nIdempotent client_uuid"| API["REST API Server\n(OpenAPI v1)"]
    ADMIN["Admin JWT\n(One-Time Pairing)"] -.->|"POST /api/v1/device/register"| API
    API --> DB[("PostgreSQL / MySQL\nAttendance Ledger")]
    API --> RPT["Daily & Monthly\nJSON / CSV Reports"]
```

### Key Codebase Layout

```text
app/src/main/java/com/lumilac/
├── data/
│   ├── api/                 # RetrofitClient, EmployeeApi, flat-JSON DTOs
│   └── local/               # Room database, DAOs, offline attendance queue
├── ml/                      # LivenessEngine, embedding helpers, face matching
├── ui/
│   ├── components/
│   │   ├── admin/           # Admin PIN & settings dialogs
│   │   ├── common/          # Shared M3 cards, top bars, brand badge, pills
│   │   ├── employee/        # Employee detail cards & full-page sheet
│   │   ├── enrollment/      # Guided face enrollment dialog & controls
│   │   ├── scanner/         # Camera HUD, standby overlay, success celebration
│   │   └── settings/        # Connection, pairing, security, appearance cards
│   ├── screens/             # RolePortal, Scanner, Admin, Gallery, Sync, Audit, Settings
│   ├── theme/               # Material 3 Color, Typography, Shapes, Dark/Light theme
│   └── viewmodel/           # FaceRecognitionViewModel (state, pairing, sync, matching)
├── util/                    # AppLocalization (EN/AR), KioskVoiceGreetingManager
├── worker/                  # KioskSyncWorker (background WorkManager sync)
└── MainActivity.kt          # Edge-to-edge host, deep links, theme/locale wiring

docs/
├── images/                  # README visual assets
└── openapi-kiosk-v1.yaml    # Complete backend-agnostic REST API specification
```

---

## Backend API Contract

Connect **any backend** by implementing the 7 flat-JSON endpoints documented in **[`docs/openapi-kiosk-v1.yaml`](docs/openapi-kiosk-v1.yaml)**:

| Method | Endpoint | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/device/register` | Admin JWT (one-time) | Register or rotate a kiosk device and return a plaintext `X-Device-Key` once. |
| `POST` | `/api/v1/device/auth` | `X-Device-Key` | Verify pairing, retrieve branch metadata, default shift, and server time. |
| `GET` | `/api/v1/employees/sync` | `X-Device-Key` | Delta sync active employees and float face embeddings (`?updatedAfter=...`). |
| `POST` | `/api/v1/employees/enroll` | `X-Device-Key` | Save or update a face embedding captured directly on the kiosk tablet. |
| `POST` | `/api/v1/attendance/sync` | `X-Device-Key` | Idempotent batch upload of offline attendance events keyed by `client_uuid`. |
| `GET` | `/api/v1/reports/daily` | Admin JWT | Daily attendance report in JSON or UTF-8 BOM CSV format. |
| `GET` | `/api/v1/reports/monthly` | Admin JWT | Monthly summary report in JSON or UTF-8 BOM CSV format. |

<details>
<summary><b>View sample JSON payload for <code>POST /api/v1/attendance/sync</code> (click to expand)</b></summary>

<br />

**Request** (`X-Device-Key: <device-key>`):
```json
{
  "events": [
    {
      "client_uuid": "9f1c2e6b-4d1a-4b88-9a21-6c8b7f0a1234",
      "employee_id": 42,
      "employee_code": "EMP-042",
      "type": "CHECK_IN",
      "captured_at": "2026-12-30T08:02:14Z",
      "device_code": "KIOSK-ENTRANCE-01",
      "confidence": 91.4,
      "liveness_verified": true
    }
  ]
}
```

**Response** (`200 OK`):
```json
{
  "server_time": "2026-12-30T08:02:15Z",
  "total_received": 1,
  "synced_count": 1,
  "duplicate_count": 0,
  "rejected_count": 0,
  "results": [
    {
      "client_uuid": "9f1c2e6b-4d1a-4b88-9a21-6c8b7f0a1234",
      "status": "SYNCED",
      "employee_id": 42,
      "employee_code": "EMP-042",
      "type": "CHECK_IN",
      "late_minutes": 2,
      "overtime_minutes": 0,
      "synced_at": "2026-12-30T08:02:15Z"
    }
  ]
}
```
> Duplicate `client_uuid` retries safely return `DUPLICATE_IGNORED`, making flaky lobby Wi-Fi completely harmless.

</details>

---

## Quick Start

### 1. Prerequisites
- **Android Studio** (latest stable, Ladybug / Meerkat / newer)
- **JDK 17+** (Gradle toolchain configured via Foojay resolver)
- **Android Device or Tablet** with a front-facing camera (API 24+ minimum)
- **Your API Server** implementing [`docs/openapi-kiosk-v1.yaml`](docs/openapi-kiosk-v1.yaml)

> **Note on Android SDK 37:** This project targets `compileSdk = 37` and `targetSdk = 37`. Open **Android Studio → Settings → Languages & Frameworks → Android SDK** to install the matching SDK platform, or adjust `compileSdk`/`targetSdk` in `app/build.gradle.kts` if building strictly against an older local SDK.

### 2. Clone & Build

```bash
git clone https://github.com/<your-username>/veriface-attendance-kiosk.git
cd veriface-attendance-kiosk

# Run unit tests (Robolectric)
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

### 3. Pair a Kiosk Tablet (No Manual Key Pasting)
1. Launch **VeriFace Kiosk** on your Android device or tablet.
2. Open **Security Admin → Settings → Connection**.
3. Enter your deployed **Server Base URL** (e.g., `https://api.yourcompany.com/`) and a unique **Device Code** (e.g., `KIOSK-ENTRANCE-01`).
4. Sign in **once** with an Admin / Branch Manager account to automatically generate and bind the kiosk's `X-Device-Key`.
5. Admin credentials are immediately discarded after pairing — the tablet only keeps its scoped device key.

### 4. Deep Links

Launch directly into any kiosk screen from an MDM launcher or shortcut:

```text
veriface://attendance/scan      # Live biometric scanner
veriface://attendance/sync      # Offline batch sync queue
veriface://attendance/enroll    # Face enrollment flow
veriface://attendance/settings  # Kiosk configuration
veriface://attendance/admin     # Admin portal
```

Replace `kiosk.example.com` in `app/src/main/AndroidManifest.xml` with your own domain if you also want HTTPS App Links.

---

## Customization Guide (White-Label in Minutes)

| What to Customize | Where to Edit |
| :--- | :--- |
| **App Name & Launcher Label** | `app/src/main/res/values/strings.xml` and `settings.gradle.kts` |
| **Application ID** | `applicationId` inside `app/build.gradle.kts` |
| **Brand Logo & Adaptive Icon** | Replace `app/src/main/res/drawable/img_brand_logo.jpg` and adjust `ic_launcher_background.xml` |
| **Color Palette (Navy / Gold / Emerald)** | `app/src/main/java/com/lumilac/ui/theme/Color.kt` and `Theme.kt` |
| **Default API Base URL** | `DEFAULT_BASE_URL` in `app/src/main/java/com/lumilac/data/api/RetrofitClient.kt` |
| **Deep Link Scheme & Host** | `app/src/main/AndroidManifest.xml` + `handleIncomingDeepLink()` in `FaceRecognitionViewModel.kt` |
| **UI Strings (EN / AR)** | `app/src/main/java/com/lumilac/util/AppLocalization.kt` |
| **Voice Greeting Phrases** | `app/src/main/java/com/lumilac/util/KioskVoiceGreetingManager.kt` (or live in Settings UI) |

---

## Security & Privacy

- **Zero Stored Admin Passwords** — Admin credentials are only used transiently for one-time device registration; long-lived sync uses a scoped `X-Device-Key` that can be rotated or revoked per tablet.
- **Redacted Network Logging** — `OkHttp` logging explicitly redacts `Authorization`, `X-Device-Key`, and `Cookie` headers.
- **Salted Admin PIN** — Local Admin console access verifies against a salted hash rather than storing a plaintext PIN.
- **On-Device Processing** — Face detection, liveness checks, and embedding comparisons happen locally on the tablet so live camera video never streams to a third-party server.
- **Spoof Resistance** — Optional blink verification and multi-frame consensus matching defend against static photo spoofing.
- **No Secrets in Git** — Never commit `.env`, keystores, JWTs, or live API keys. Use the provided `.env.example` template with `chmod 600 .env` on your server.

---

## FAQ & Troubleshooting

<details>
<summary><b>What happens when the lobby Wi-Fi goes down?</b></summary>
<br />
Employees can still scan and check in/out normally. All face matching runs locally on the tablet, every event is queued in the local <b>Room</b> database with a unique <code>client_uuid</code>, and <b>WorkManager</b> automatically syncs the backlog once connectivity returns.
</details>

<details>
<summary><b>Can I connect this to Node.js, FastAPI, Django, or Laravel instead of Spring Boot?</b></summary>
<br />
Yes. The Android app depends exclusively on the flat-JSON REST contract in <a href="docs/openapi-kiosk-v1.yaml"><code>docs/openapi-kiosk-v1.yaml</code></a>. As long as your server implements those 7 endpoints, the kiosk works without changing a single line of Kotlin.
</details>

<details>
<summary><b>What if Android Studio says <code>platforms;android-37.0</code> is missing?</b></summary>
<br />
Install Android API 37 via <b>Android Studio → Settings → Languages &amp; Frameworks → Android SDK</b>, or update <code>compileSdk</code> and <code>targetSdk</code> in <code>app/build.gradle.kts</code> to match your local SDK.
</details>

<details>
<summary><b>Arabic voice greetings sound English on my tablet — why?</b></summary>
<br />
If the device does not have the Arabic TTS voice pack installed, <code>KioskVoiceGreetingManager</code> gracefully falls back to English instead of failing silently. Install Arabic voice data in <b>Android Settings → Accessibility → Text-to-speech output</b> to enable native Arabic speech.
</details>

<details>
<summary><b>How do I change the Admin PIN or move a tablet to a new branch?</b></summary>
<br />
Open <b>Security Admin → Settings</b> to update the salted Admin PIN hash, change the server URL, or re-pair the device with a new branch key using one-time Admin verification.
</details>

---

## Roadmap

- [ ] Optional NFC / QR badge fallback alongside face verification
- [ ] Kiosk lock-task (Android Enterprise MDM) quick-setup guide
- [ ] Multi-branch selector & live device heartbeat diagnostics
- [ ] Docker Compose starter backend implementing `docs/openapi-kiosk-v1.yaml`
- [ ] Additional language packs (French, Spanish, Turkish)

---

## Contributing

Contributions, forks, and ideas are welcome!

1. **Fork** the repository
2. Create a feature branch (`git checkout -b feat/amazing-feature`)
3. Commit your changes (`git commit -m "feat: add amazing feature"`)
4. Run unit tests (`./gradlew :app:testDebugUnitTest`)
5. Open a **Pull Request**

---

## License

Choose the open-source license that fits your fork (for example, **MIT License** or **Apache 2.0**) and add a `LICENSE` file to the root of your repository before publishing.

<div align="center">
  <br />
  <strong>If VeriFace Kiosk helps your team or sparks a build, consider giving the repo a star and forking it for your next deployment!</strong>
</div>
