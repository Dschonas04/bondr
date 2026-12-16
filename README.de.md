<p align="center"><img src="docs/logo.svg" width="76" alt=""></p>
<h1 align="center">Bondr</h1>
<p align="center">Alle Internetzugänge eines Rechners gleichzeitig.</p>
<p align="center"><a href="README.md">English</a> · Deutsch</p>

| | Windows 10/11 | macOS 14+ | Linux | Android 11+ |
|---|---|---|---|---|
| Lastverteiler mit Gewicht, Reserve und Gesundheitsprüfung | ja | ja | ja | ja |
| Programme, die den Systemproxy beachten | ja | ja | GNOME, KDE | alle Apps (VPN) |
| Programme ohne Proxy, etwa Steam | ja | nein | nein | ja |
| Downloads über mehrere Wege zugleich | ja | ja | ja | ja |
| Datenverbrauch je Weg (Monat, gesamt) | ja | ja | ja | ja |
| Hotspot: Handy als WLAN- oder USB-Zugang für andere Geräte | | | | ja |

Bondr nutzt alle Internetzugänge eines Rechners gleichzeitig, wie ein Lastverteiler: Kabel, WLAN, Handy per USB oder ein zweiter Router. Für Windows 10/11, macOS 14+ (Apple Silicon wie M4 und Intel) und Linux (x86_64 und ARM64).

<p align="center"><img src="docs/bilder/windows.png" width="720" alt="Bondr unter Windows: Wege mit Empfang, Senden, Rolle und Gewicht, Verteilung, Windows-Proxy, Steam ohne Proxy und Downloads über mehrere Wege"></p>

## Wie ein nginx-Upstream

Jeder Weg hat ein **Gewicht** (1 bis 10) und eine **Rolle**:

| Rolle | Bedeutung | nginx |
|---|---|---|
| Haupt | bekommt Verbindungen nach Gewicht | `server … weight=n` |
| Reserve | nur, wenn kein Hauptweg geht | `backup` |
| Aus | nie | `down` |

Vorgabe: Kabel Gewicht 10, WLAN 7, Handy (USB-Tethering) 3, alle als Hauptweg. Die eigene Verbindung zum Router wird also bevorzugt, das Handy läuft mit.

**Strategien** für neue Verbindungen:

- **Wenigste Verbindungen** (Vorgabe): an den Weg mit den wenigsten offenen Verbindungen im Verhältnis zum Gewicht (`least_conn`).
- **Gewichtet reihum**: reihum, jeder Weg so oft wie sein Gewicht (nginx-Standard, „smooth weighted round robin“).
- **Nur bei Ausfall**: alles über den stärksten Hauptweg, die anderen springen nur bei Ausfall ein.

Alle 15 Sekunden prüft Bondr jeden Weg mit einer Probeverbindung (`health_check`); ein Weg, der nicht durchkommt, bekommt keine neuen Verbindungen, bis er wieder geht.

## Was verteilt wird

**Programme über den Systemproxy.** Bondr ist ein lokaler Proxy (SOCKS5 und HTTP auf `127.0.0.1:1080`). Mit „Windows-Proxy“ bzw. „Systemproxy“ benutzen ihn Browser und alle Programme, die den Systemproxy beachten. Eine einzelne Verbindung läuft immer über einen Weg; viele gleichzeitige verteilen sich. Adressen im LAN gehen direkt. Solange der Proxy an ist, startet Bondr bei der Anmeldung mit, sonst hätte der Browser nach einem Neustart kein Internet.

**Programme ohne Proxy (nur Windows).** Steam und manche andere Launcher laden am Windows-Proxy vorbei. Mit „Auch Programme ohne Proxy verteilen“ fängt Bondr die Verbindungen der eingetragenen Programme (Vorgabe `steam.exe`) mit [WinDivert](https://github.com/basil00/WinDivert) ab und gibt sie über den eigenen Proxy weiter, so verteilen sich auch deren viele gleichzeitige Downloads auf alle Hauptwege. Das braucht Adminrechte: beim ersten Einschalten fragt Windows einmal, Bondr legt dabei die geplante Aufgabe „Bondr Umleitung“ an und startet den Umleiter danach ohne Rückfrage. Er endet, sobald die Umleitung aus ist oder Bondr beendet wird. Nur IPv4, nur Ziele im Internet.

**Downloads.** Eine Datei kommt in Abschnitten gleichzeitig über die Hauptwege, je Weg so viele Verbindungen, wie das Gewicht hergibt; freie Verbindungen übernehmen die hintere Hälfte des größten offenen Abschnitts. Hier addiert sich die Bandbreite auch für eine einzelne Datei.

Echtes Bündeln einer einzelnen Verbindung braucht einen Server auf der anderen Seite (MPTCP, Speedify); das macht Bondr nicht.

## Installieren

- **Windows:** `Bondr-<Fassung>-Setup.exe` aus den Releases. Installiert für den angemeldeten Benutzer (ohne Adminrechte) nach `%LOCALAPPDATA%\Programs\Bondr`, mit Startmenü-Eintrag und Deinstallation über „Apps“.
- **macOS:** `Bondr-<Fassung>-mac.dmg` öffnen und Bondr in „Programme“ ziehen. Bondr sitzt in der Menüleiste. Die App ist nur ad-hoc signiert: beim ersten Start Rechtsklick, „Öffnen“.
- **Android:** `Bondr-<Fassung>-android.apk` installieren (Android 11 oder neuer, ARM64). Beim ersten Start fragt Android einmal, ob Bondr ein VPN einrichten darf. Bondr hält WLAN und Mobilfunk gleichzeitig offen und verteilt den Verkehr aller Apps über ein VPN auf dem Gerät, es geht nichts über fremde Server. Mobilfunk nur mit IPv6 (etwa Telekom mit 464XLAT) wird unterstützt. Ein- und Ausschalten geht auch über die Schnelleinstellungen.
- **Linux:** Debian/Ubuntu `sudo apt install ./bondr_<Fassung>_amd64.deb`, Fedora/openSUSE `sudo dnf install ./bondr-<Fassung>-1.x86_64.rpm`. Sonst `Bondr-<Fassung>-linux-<arch>.tar.gz` entpacken und `./installieren.sh` (für den Benutzer, ohne root; braucht Python 3 mit PyGObject, GTK 4 und libadwaita 1.2+). Das Fenster schließen lässt Bondr weiterlaufen, „Beenden“ steht im Menü. Der Systemproxy wird in GNOME (auch Cinnamon, Budgie) und KDE gesetzt; Firefox und Chrome folgen ihm.

## Hotspot (Android)

Der Reiter **Hotspot** macht das Handy zum Zugang für andere Geräte (bis 3.5 die eigene App Spotr):

- WLAN-Hotspot per Schalter, per Kachel „Hotspot“ in den Schnelleinstellungen oder per adb
- Betrieb **Manuell**, **Immer an** mit Wächter oder **Zeitplan** je Wochentag, auch über Mitternacht
- **Zuhause aus**: im Umkreis der Wohnung bleibt der Hotspot aus (Standort aus Funkzellen und WLAN, bleibt auf dem Gerät)
- **USB-Tethering** per Schalter oder von selbst, sobald ein Rechner am Kabel hängt
- mobile Daten heute und im Monat, Protokoll der Schaltvorgänge

Android erlaubt das Schalten Apps mit „Systemeinstellungen ändern“; die Methoden des TetheringManager sind nicht öffentlich und werden per Reflection aufgerufen. Getestet auf einem Galaxy S21 (Android 15, One UI 7). Das S21 kann über USB nur RNDIS: Windows und Linux ja, macOS nein. Der Hotspot betrifft andere Geräte, die Lastverteilung von Bondr gilt nur für die Apps auf dem Handy selbst.

Rechte einmalig per adb, alternativ in der App antippen:

```bash
P=io.github.dschonas04.bondr
adb shell appops set $P WRITE_SETTINGS allow
adb shell appops set $P SCHEDULE_EXACT_ALARM allow
adb shell appops set $P GET_USAGE_STATS allow
adb shell dumpsys deviceidle whitelist +$P
```

Steuern per adb (der Empfänger verlangt DUMP, das nur System und adb-Shell haben):

```bash
Z="adb shell am broadcast -f 0x20 -n io.github.dschonas04.bondr/.hotspot.HotspotSteuerung"
$Z                              # Zustand: result=1 an, 0 aus
$Z --ez an true                 # einschalten, false schaltet aus
$Z --es betrieb immer           # manuell | immer | zeitplan
$Z --ez zuhause_hier true       # jetziger Ort ist Zuhause
$Z --es zuhause_ort 51.1,13.7   # Zuhause als Breite,Länge setzen
$Z --ei radius 200              # Umkreis in Metern
$Z --ez zuhause false           # "Zuhause aus" abschalten
$Z --ez usb true                # USB-Tethering an
$Z --ez usb_auto true           # USB von selbst beim Einstecken
```

## Aufbau

| Teil | Ordner | Sprache |
|---|---|---|
| Kern `bondrd`: Lastverteiler, Proxy, Downloader, Steuerung auf 127.0.0.1:47801 | `cmd/`, `internal/` | Go |
| Windows-App mit Infobereich, Installer | `windows/` | C# (WinForms, .NET Framework 4.8), NSIS |
| Mac-App in der Menüleiste | `mac/` | Swift (SwiftUI) |
| Linux-App, Pakete .deb/.rpm | `linux/` | Python (GTK 4, libadwaita), nfpm |
| Android-App mit VPN-Tunnel und Hotspot | `android/`, `internal/tunnel` | Kotlin (Compose), Go mit gVisor-Netzwerkstapel |

Die Apps starten den Kern und steuern ihn; die Steuerung verlangt einen Schlüssel aus einer nur für den Benutzer lesbaren Datei. Jede ausgehende Verbindung wird an ihren Adapter gebunden (`IP_UNICAST_IF` unter Windows, `IP_BOUND_IF` unter macOS, `SO_BINDTODEVICE` unter Linux, ab Kernel 5.7 ohne root, unter Android über `Network.bindSocket` der App).

Einstellungen: `%APPDATA%\Bondr\einstellungen.json`, `~/Library/Application Support/Bondr/einstellungen.json` bzw. `~/.config/Bondr/einstellungen.json`.

## Bauen

```
go test ./...
# Windows (auf Windows, ohne Visual Studio):
go build -ldflags "-H windowsgui" -o windows/dist/bondrd.exe ./cmd/bondrd
windows\bauen.cmd
makensis windows/installer.nsi
# macOS (mit Xcode):
GOOS=darwin GOARCH=arm64 go build -o mac/kern/bondrd-arm64 ./cmd/bondrd
GOOS=darwin GOARCH=amd64 go build -o mac/kern/bondrd-amd64 ./cmd/bondrd
mac/bauen.sh <Fassung>      # z. B. 3.1.0
# Android (Go-Kern als libbondrd.so, APK im Container oder mit ANDROID_HOME):
android/bauen.sh release
# Linux:
go build -o linux/bondrd ./cmd/bondrd && linux/bondr.py
```

Jeder Push wird geprüft und gebaut, Releases entstehen bei jedem Tag `v*`. Was sich ändert, steht im [CHANGELOG](CHANGELOG.md).

## Lizenz

MIT. Der Windows-Installer enthält WinDivert 2.2.2 (LGPL 3 oder GPL 2, `WinDivert-LIZENZ.txt`).
