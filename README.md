<p align="center">
  <img src="docs/assets/logo-transparent.png" alt="reWatt logo" width="120">
  <br>
  <img src="docs/assets/wordmark-transparent.png" alt="reWatt" width="240">
</p>

<h1 align="center">reWatt — WIA2007 Mobile Application Development</h1>

<p align="center">
  An old Android phone becomes a room sensor for Universiti Malaya:<br>
  it counts people, checks whether the lights are on, and works as a security camera.
</p>

## Project

| | |
| --- | --- |
| **Course** | WIA2007 Mobile Application Development, Group Project 2026/2027 Semester 1 |
| **SDG** | SDG 13 Climate Action |
| **Platform** | Android (Kotlin, Jetpack Compose) |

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
| **Energy optimisation** | Takes a room photo every 10 minutes, counts people with an on-device YOLO26n model and estimates whether the lights are on. |
| **CCTV security camera** | While armed, records an event, checks faces against registered members on the phone, and raises a siren, flashing light and alert for an unrecognised face. |
| **Settings** | MQTT connection, Quick Setup Guide, security permissions, registered faces and alarm test. |

The fire alarm module from the original reWatt v2 has been removed, because it
needed the SGP41 gas sensor on the IoT module.

## App preview

<table>
  <tr>
    <th>Energy optimisation</th>
    <th>Security camera</th>
  </tr>
  <tr>
    <td><img src="docs/assets/energy.jpg" alt="Energy tab with temperature, humidity, occupancy and a live camera view" width="260"></td>
    <td><img src="docs/assets/security.jpg" alt="Security tab with the armed switch and a detection in the camera view" width="260"></td>
  </tr>
</table>

The app has three tabs: **ENERGY**, **SECURITY** and **SETTINGS**, in English and Bahasa Melayu.

## Hardware notes

Some features use the optional reWatt USB sensor module (ESP32-C6 with an LD2412
radar and an SHT31 temperature and humidity sensor):

| Feature | Phone only | Needs the USB module |
| --- | --- | --- |
| People count and lights-on estimate (every 10 minutes) | Yes | |
| Live camera view | Yes | |
| Face registration and alarm test | Yes | |
| Temperature and humidity | | Yes |
| CCTV event start (radar motion) | | Yes |

The module firmware is not part of this repository.

## Build and run

Requirements: Android Studio with Android SDK Platform 36 and JDK 17. The build
targets Android 8.0 and later (`minSdk = 26`).

```powershell
git clone https://github.com/Chee613/WIA2007_MAD.git
cd WIA2007_MAD
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On macOS or Linux, use `sh ./gradlew` instead of `.\gradlew.bat`. Android Studio
creates the ignored `local.properties` file with your SDK path.

The Quick Setup Guide opens on first launch and can be reopened from
**Settings → Quick Setup Guide**.

## Project structure

```text
app/src/main/java/com/rewatt/app/
├─ MainActivity.kt, ReWattApplication.kt
├─ core/         AppGraph (manual dependency injection), LocaleManager
├─ usb/          UsbSentinelService: reads the sensor module over USB serial
├─ telemetry/    UsbDataParser, radar readings, freshness
├─ energy/       EnergyMonitor, appliance and occupancy state
├─ security/     IntrusionMonitor, face recognition, registered faces, alarm, evidence
├─ perception/   CameraCaptureService, YOLO, live preview, light estimation
├─ data/         Telemetry and MQTT repositories, local database
└─ ui/           SensorScreen (ENERGY / SECURITY / SETTINGS), setup guide, theme
app/src/main/assets/   yolo26n-1920.tflite, face/det_500m.onnx, face/w600k_mbf.onnx
```

## MQTT topics

| Topic | Published data |
| --- | --- |
| `rewatt/sensors/<room>/telemetry` | Readings, headcount, lights estimate, battery; optional photo. |
| `rewatt/sensors/<room>/intrusion` | Intrusion details, match scores and a photo. |
| `rewatt/sensors/<room>/security/event` | End-of-event summary. |

## Origin

Based on reWatt v2, built for the Sime Darby Property University Hackathon 2026
([Chee613/reWatt, `rewatt_v2` branch](https://github.com/Chee613/reWatt/tree/rewatt_v2)).

## Model terms

Bundled pretrained models have their own terms. The InsightFace `buffalo_s`
weights are for non-commercial research only. Review the
[InsightFace terms](https://github.com/deepinsight/insightface/tree/master/python-package#license)
and [Ultralytics licensing](https://github.com/ultralytics/ultralytics#license)
before redistribution.
