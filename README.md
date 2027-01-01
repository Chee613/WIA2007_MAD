<p align="center">
  <img src="docs/assets/logo-transparent.png" alt="reWatt logo" width="120">
  <br>
  <img src="docs/assets/wordmark-transparent.png" alt="reWatt" width="240">
</p>

<h1 align="center">reWatt — WIA2007 Mobile Application Development</h1>

<p align="center">
  A phone app for Universiti Malaya that spots lights left on in empty rooms, alerts the<br>
  facility worker on Telegram, and keeps rooms safe with an on-device security camera. Phone only, no extra hardware.
</p>

## Project

| | |
| --- | --- |
| **Course** | WIA2007 Mobile Application Development, Group Project 2026/2027 Semester 1 |
| **SDG** | SDG 13 Climate Action |
| **Platform** | Android (Kotlin, Jetpack Compose), Firebase Authentication and Cloud Firestore |

### Team

| No. | Name | Matric No. |
| --- | --- | --- |
| 1 | Norman Lee Weng Hong | 25005870 |
| 2 | Tan Chee Keat | 25006123 |
| 3 | Lim Hong Zhang | 25006100 |
| 4 | Teh Xu Zhe | 25006355 |
| 5 | Jitesh Mogana Raja | 25006745 |
| 6 | Lee Ming Dao | 25006825 |

## Modules

| Module | What it does |
| --- | --- |
| **Login and user roles** | Email sign-up and sign-in, password reset, and two roles: User and Admin. Admins promote or demote users. |
| **Occupancy detection (AI)** | On-device YOLO26n counts people on the live camera view and estimates whether the lights are on. |
| **Energy waste alerts** | When a room stays empty with the lights on, the app alerts the facility worker on Telegram with a photo of the room. |
| **CCTV face recognition (AI)** | The camera watches for people; InsightFace models recognise registered faces and raise the alarm for strangers. |
| **Security events and reports** | Event history with photos, video clips and an event report. |
| **Settings** | Room name, Quick Setup Guide, debug mode (admins), English and Bahasa Melayu. |

All AI runs on the phone. Only the photo in a Telegram alert leaves it.

### Roles

| Role | ENERGY | SECURITY | SETTINGS |
| --- | --- | --- | --- |
| **User** | Yes | Yes (arm, view events) | No |
| **Admin** | Yes | Yes | Yes, including **Users** |

New accounts always start as **User**. The Firestore rules stop anyone from making themselves an admin.

## App preview

<table>
  <tr>
    <th>Energy optimisation</th>
    <th>Security camera</th>
  </tr>
  <tr>
    <td><img src="docs/assets/energy.jpg" alt="Energy tab with occupancy and a live camera view" width="260"></td>
    <td><img src="docs/assets/security.jpg" alt="Security tab with the armed switch and a detection in the camera view" width="260"></td>
  </tr>
</table>

## Firebase setup

The app uses the Firebase project in `app/google-services.json`.

1. In the Firebase console, open **Authentication → Sign-in method** and turn on **Email/Password**.
2. Publish the rules in [`firestore.rules`](firestore.rules):

   ```powershell
   firebase deploy --only firestore:rules
   ```

3. Make the first admin: sign up in the app, then in **Firestore → rewatt_users → (your uid)** set `role` to `admin`.
4. After that, admins promote others from **Settings → Users**.

## Build and run

Requirements: Android Studio with Android SDK Platform 36 and JDK 17. The build targets Android 8.0 and later (`minSdk = 26`).

```powershell
git clone <this-repository-url> WIA2007_MAD_Steps
cd WIA2007_MAD_Steps
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On macOS or Linux, use `sh ./gradlew`. Android Studio creates the ignored `local.properties` file with your SDK path.

## Worker alerts (Telegram)

1. In Telegram, create a bot with **@BotFather** and copy its token.
2. In the app, open **Settings → Worker alerts**, paste the token and tap **Save token**.
3. Share the bot link shown there with every worker; each one opens it and taps **Start** (a staff group with the bot added works too). Sending `/stop` unsubscribes.
4. Tap **Send test alert to everyone** to check. On the ENERGY tab, **Alerts** turns room alerts on or off.

Every alert goes to all subscribers. The app checks the bot for new subscribers every minute and before each alert.

An alert is sent when the camera sees the lights on and nobody in the room for 5 s, followed by a 10 s countdown (short timings for the demo; change `EMPTY_MS` and `COUNTDOWN_MS` in `LightsController`). One alert is sent per empty spell.

## Project structure

```text
app/src/main/java/com/rewatt/app/
├─ MainActivity.kt, ReWattApplication.kt
├─ core/         AppGraph (manual dependency injection), LocaleManager
├─ data/         AuthRepository (Firebase), AppSettings (room name, debug mode)
├─ energy/       LightsController (lights and occupancy monitor), TelegramAlerter
├─ perception/   CameraCaptureService, YOLO, live headcount, light estimation
├─ security/     IntrusionMonitor, face detection and recognition, alarm, evidence
└─ ui/           auth (login, users), sensor (ENERGY / SECURITY / SETTINGS), security, theme
app/src/main/assets/   yolo26n-416.onnx, face/det_500m.onnx, face/w600k_mbf.onnx
firestore.rules        Role rules for rewatt_users
```

## Origin

Most of the code was imported from [tjh3281/rewatt-node](https://github.com/tjh3281/rewatt-node), with the IoT parts removed for this course. See [CREDITS.md](CREDITS.md) for who wrote what, and [STEPS.md](STEPS.md) for how the modules were added.

## Model terms

Bundled pretrained models have their own terms. The InsightFace `buffalo_s` weights are for non-commercial research only. Review the
[InsightFace terms](https://github.com/deepinsight/insightface/tree/master/python-package#license)
and [Ultralytics licensing](https://github.com/ultralytics/ultralytics#license) before redistribution.
