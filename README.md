# Kinder-Start (KidsLauncher)

Minimaler, kinderfreundlicher Android-Launcher für einen **Amazon Echo Show 8 (2. Generation)** mit **LineageOS 18.1 (Android 11)**.

Der Launcher zeigt im Querformat ausschließlich Uhrzeit, Datum, eine tageszeitabhängige Begrüßung und fünf große App-Kacheln. Die Zurück-Taste ist im Launcher deaktiviert; über eine versteckte Geste lässt sich jederzeit zum Standard-Launcher wechseln.

## Erlaubte Apps

| App | Paketname |
|---|---|
| KiKA | `de.kika.kikaplayer` |
| Findroid | `dev.jdtech.jellyfin` |
| Open Photo Frame | `io.github.micw.openphotoframe` |
| tigertones | `com.tigermedia.TigerAudio` |
| Storii | `com.likhithpraveenk.storii` |

Nicht installierte Apps werden automatisch leicht ausgegraut dargestellt und zeigen beim Antippen eine kurze Meldung.

## Versteckte Geste (Eltern-Zugriff)

- **5× schnell innerhalb von 3 Sekunden** in die **unsichtbare obere rechte Ecke** direkt unterhalb der Statusleiste (`104dp × 96dp`) tippen.
- Der Launcher gibt haptisches Feedback, zeigt eine kurze Meldung und öffnet den LineageOS-Standard-Launcher (`com.android.launcher3/.uioverrides.QuickstepLauncher`).
- `io.github.micw.openphotoframe` (das ebenfalls als `HOME`-Aktivität registriert ist) und `com.android.settings` werden beim Fallback gezielt übersprungen.

Ein Druck auf die **Home-Taste** kehrt danach wieder zu **Kinder-Start** zurück.

### Standard-Launcher dauerhaft zurücksetzen

- **Am Gerät:** *Einstellungen → Apps → Standard-Apps → Start-App → Trebuchet* auswählen.
- **Per ADB:**
  ```powershell
  adb shell cmd package set-home-activity com.android.launcher3/.uioverrides.QuickstepLauncher
  ```

## Zielgerät & Layout

- Gerät: Amazon Echo Show 8 (2. Generation, `athena`)
- System: LineageOS 18.1 (Android 11, API 30)
- Display: `1280×800`, Override-Density `248 dpi`, getestet mit `font_scale = 1.3`
- Orientierung: Querformat (`landscape`)
- Paketname: `de.kids.launcher` (`minSdkVersion 29`, `targetSdkVersion 30`)

## Projektstruktur

```text
.
├── build.ps1                                       # Build-, Align- & Sign-Skript (ohne Gradle)
├── app/src/main/
│   ├── AndroidManifest.xml                         # HOME/LAUNCHER-Intent & Android-11-<queries>
│   ├── java/de/kids/launcher/
│   │   └── MainActivity.java                       # App-Liste, UI-Karten, versteckte Geste & App-Start
│   └── res/
│       ├── drawable/
│       │   ├── bg_launcher.xml                     # Hintergrundverlauf & dezente Akzente
│       │   └── ic_launcher.xml                     # Vektor-App-Icon
│       ├── layout/
│       │   └── activity_main.xml                   # Header, 2-Reihen-Raster & unsichtbarer Hotspot
│       └── values/
│           ├── strings.xml                         # Deutsche Texte
│           └── styles.xml                          # Material-Light-Theme ohne ActionBar
└── build/
    ├── KidsLauncher.apk                            # Fertige, signierte APK
    └── debug.keystore                              # Lokaler Signierschlüssel (wird wiederverwendet)
```

## Build

Der Build läuft ohne Gradle direkt über PowerShell und die Android-SDK-Tools.

### Voraussetzungen

- Windows PowerShell
- Android SDK in `%LOCALAPPDATA%\Android\Sdk` mit:
  - `build-tools\35.0.0` (`aapt2`, `d8`, `zipalign`, `apksigner`)
  - `platforms\android-35\android.jar`
- JDK 11+ (das Skript nutzt bevorzugt Android Studios JBR unter `C:\Program Files\Android\Android Studio\jbr\bin`, sonst `javac` aus `PATH`)

### APK erstellen

```powershell
.\build.ps1
```

Die fertige, signierte APK landet unter `build\KidsLauncher.apk`. Ein vorhandener `build\debug.keystore` bleibt bei erneuten Builds erhalten, sodass Updates ohne Signaturkonflikt installiert werden können.

## Installation & Einrichtung via ADB

1. Gerät per USB verbinden und prüfen:
   ```powershell
   adb devices
   ```
2. APK installieren:
   ```powershell
   adb install -r .\build\KidsLauncher.apk
   ```
3. Als Standard-Launcher setzen:
   ```powershell
   adb shell cmd package set-home-activity de.kids.launcher/.MainActivity
   ```
4. Launcher starten:
   ```powershell
   adb shell am start -n de.kids.launcher/.MainActivity
   ```

### Deinstallation

Zuerst den Standard-Launcher zurücksetzen, danach die App entfernen:

```powershell
adb shell cmd package set-home-activity com.android.launcher3/.uioverrides.QuickstepLauncher
adb uninstall de.kids.launcher
```

## Anpassungen

- **Apps ändern:** Die Liste `ALLOWED_APPS` in `app/src/main/java/de/kids/launcher/MainActivity.java` anpassen **und** die jeweiligen Paketnamen in `app/src/main/AndroidManifest.xml` unter `<queries>` ergänzen (erforderlich für Package Visibility ab Android 11). Hinweis: Die Aufteilung in `buildAppCards()` ist aktuell auf 5 Karten ausgelegt (3 oben, 2 zentriert unten).
- **Versteckte Geste anpassen:** `REQUIRED_SECRET_TAPS` und `SECRET_TAP_WINDOW_MS` in `MainActivity.java` sowie Größe und Position von `hiddenSwitchHotspot` in `app/src/main/res/layout/activity_main.xml`.
- **Begrüßung & Texte:** `updateGreeting()` in `MainActivity.java` und `app/src/main/res/values/strings.xml`.
- **Farben & Hintergrund:** `ALLOWED_APPS` in `MainActivity.java`, `app/src/main/res/drawable/bg_launcher.xml` und `app/src/main/res/values/styles.xml`.

## Hinweis zur Einschränkung

Ein normaler User-Launcher kann Systemfunktionen wie die Benachrichtigungsleiste (Herunterziehen von oben) oder die App-Übersicht (Recents) unter Android 11 nicht vollständig sperren. Für eine strikte Gerätesperrung wäre ein Device-Owner-/Kiosk-Modus erforderlich.
