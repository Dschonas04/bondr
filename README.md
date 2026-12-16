<p align="center"><img src="docs/logo.svg" width="76" alt=""></p>
<h1 align="center">Bondr</h1>
<p align="center">Use every internet connection of a computer at the same time.</p>
<p align="center">English · <a href="README.de.md">Deutsch</a></p>

<p align="center">
<a href="https://github.com/Dschonas04/bondr/releases"><img src="https://img.shields.io/github/v/release/Dschonas04/bondr?style=flat-square" alt="Release"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue?style=flat-square" alt="License: MIT"></a>
<img src="https://img.shields.io/badge/platforms-Windows%20%7C%20macOS%20%7C%20Linux%20%7C%20Android-555?style=flat-square" alt="Platforms">
</p>

| | Windows 10/11 | macOS 14+ | Linux | Android 11+ |
|---|---|---|---|---|
| Load balancer with weights, backup and health checks | yes | yes | yes | yes |
| Programs that use the system proxy | yes | yes | GNOME, KDE | all apps (VPN) |
| Programs without proxy support, e.g. Steam | yes | no | no | yes |
| Downloads over several connections at once | yes | yes | yes | yes |
| Data usage per connection (month, total) | yes | yes | yes | yes |
| Hotspot: phone as Wi-Fi or USB uplink for other devices | | | | yes |

Bondr uses all internet connections of a computer at once, like a load balancer: cable,
Wi-Fi, a phone over USB or a second router. For Windows 10/11, macOS 14+ (Apple Silicon such
as M4, and Intel), Linux (x86_64 and ARM64) and Android 11+.

The apps are in German. Labels below are given as they appear on screen.

<p align="center"><img src="docs/bilder/windows.png" width="720" alt="Bondr on Windows: connections with download, upload, role and weight, distribution, Windows proxy, Steam without proxy and downloads over several connections"></p>

## Like an nginx upstream

Every connection has a **weight** (1 to 10) and a **role**:

| Role | Meaning | nginx |
|---|---|---|
| Haupt (main) | gets connections by weight | `server … weight=n` |
| Reserve (backup) | only when no main connection works | `backup` |
| Aus (off) | never | `down` |

Defaults: cable weight 10, Wi-Fi 7, phone (USB tethering) 3, all as main. Your own line to the
router is preferred, the phone helps out.

**Strategies** for new connections:

- **Least connections** (default): to the path with the fewest open connections relative to
  its weight (`least_conn`).
- **Weighted round robin**: in turn, each path as often as its weight (nginx default, "smooth
  weighted round robin").
- **Failover only**: everything over the strongest main path, the others only step in when it
  fails.

Every 15 seconds Bondr checks each path with a probe connection (`health_check`); a path that
fails gets no new connections until it works again.

## What gets distributed

**Programs using the system proxy.** Bondr is a local proxy (SOCKS5 and HTTP on
`127.0.0.1:1080`). With "Windows-Proxy" or "Systemproxy" turned on, browsers and every program
that respects the system proxy use it. A single connection always runs over one path; many
parallel ones spread out. LAN addresses go direct. While the proxy is on, Bondr starts at
login, otherwise the browser would have no internet after a reboot.

**Programs without proxy support (Windows only).** Steam and some other launchers download
past the Windows proxy. With "Auch Programme ohne Proxy verteilen" Bondr intercepts the
connections of the listed programs (default `steam.exe`) with
[WinDivert](https://github.com/basil00/WinDivert) and passes them through its own proxy, so
their many parallel downloads spread over all main paths too. This needs admin rights: the
first time, Windows asks once, Bondr creates the scheduled task "Bondr Umleitung" and from then
on starts the redirector without asking. It stops as soon as redirection is off or Bondr
quits. IPv4 only, internet destinations only.

**Downloads.** A file is fetched in parts over all main paths at once, with as many
connections per path as its weight allows; idle connections take over the back half of the
largest open part. Here the bandwidth adds up even for a single file.

Truly bonding a single connection needs a server on the other end (MPTCP, Speedify); Bondr
does not do that.

## Install

- **Windows:** `Bondr-<version>-Setup.exe` from the releases. Installs for the current user
  (no admin rights) into `%LOCALAPPDATA%\Programs\Bondr`, with a Start menu entry and uninstall
  via "Apps".
- **macOS:** open `Bondr-<version>-mac.dmg` and drag Bondr into Applications. Bondr lives in
  the menu bar. The app is only ad-hoc signed: on first launch right-click, "Open".
- **Android:** install `Bondr-<version>-android.apk` (Android 11 or newer, ARM64). On first
  start Android asks once whether Bondr may set up a VPN. Bondr keeps Wi-Fi and mobile data
  open at the same time and spreads the traffic of all apps through an on-device VPN; nothing
  goes through third-party servers. IPv6-only mobile networks (e.g. with 464XLAT) are
  supported. It can also be switched on and off from Quick Settings.
- **Linux:** Debian/Ubuntu `sudo apt install ./bondr_<version>_amd64.deb`, Fedora/openSUSE
  `sudo dnf install ./bondr-<version>-1.x86_64.rpm`. Otherwise unpack
  `Bondr-<version>-linux-<arch>.tar.gz` and run `./installieren.sh` (per user, no root; needs
  Python 3 with PyGObject, GTK 4 and libadwaita 1.2+). Closing the window keeps Bondr running,
  "Beenden" (quit) is in the menu. The system proxy is set in GNOME (also Cinnamon, Budgie) and
  KDE; Firefox and Chrome follow it.

## Hotspot (Android)

The **Hotspot** tab turns the phone into an uplink for other devices (up to 3.5 this was the
separate app Spotr):

- Wi-Fi hotspot via switch, the "Hotspot" Quick Settings tile or adb
- Modes **Manuell** (manual), **Immer an** (always on, with a watchdog) or **Zeitplan**
  (schedule per weekday, also across midnight)
- **Zuhause aus** (off at home): within a radius of home the hotspot stays off (location from
  cell towers and Wi-Fi, stays on the device)
- **USB tethering** via switch or automatically as soon as a computer is plugged in
- mobile data today and this month, log of all switching

Android lets apps with "Modify system settings" do this; the TetheringManager methods are not
public and are called via reflection. Tested on a Galaxy S21 (Android 15, One UI 7). Over USB
the S21 only does RNDIS: Windows and Linux yes, macOS no. The hotspot serves other devices,
Bondr's load balancing only applies to apps on the phone itself.

Permissions once via adb, or tap them in the app:

```bash
P=io.github.dschonas04.bondr
adb shell appops set $P WRITE_SETTINGS allow
adb shell appops set $P SCHEDULE_EXACT_ALARM allow
adb shell appops set $P GET_USAGE_STATS allow
adb shell dumpsys deviceidle whitelist +$P
```

Control via adb (the receiver requires DUMP, which only the system and the adb shell have):

```bash
Z="adb shell am broadcast -f 0x20 -n io.github.dschonas04.bondr/.hotspot.HotspotSteuerung"
$Z                              # state: result=1 on, 0 off
$Z --ez an true                 # switch on, false switches off
$Z --es betrieb immer           # manuell | immer | zeitplan
$Z --ez zuhause_hier true       # current location is home
$Z --es zuhause_ort 51.1,13.7   # set home as latitude,longitude
$Z --ei radius 200              # radius in metres
$Z --ez zuhause false           # turn off "Zuhause aus"
$Z --ez usb true                # USB tethering on
$Z --ez usb_auto true           # USB automatically when plugged in
```

## How it is built

| Part | Folder | Language |
|---|---|---|
| Core `bondrd`: load balancer, proxy, downloader, control API on 127.0.0.1:47801 | `cmd/`, `internal/` | Go |
| Windows app with tray icon, installer | `windows/` | C# (WinForms, .NET Framework 4.8), NSIS |
| Mac menu bar app | `mac/` | Swift (SwiftUI) |
| Linux app, .deb/.rpm packages | `linux/` | Python (GTK 4, libadwaita), nfpm |
| Android app with VPN tunnel and hotspot | `android/`, `internal/tunnel` | Kotlin (Compose), Go with the gVisor network stack |

The apps start the core and control it; the control API needs a key from a file only the user
can read. Every outgoing connection is bound to its adapter (`IP_UNICAST_IF` on Windows,
`IP_BOUND_IF` on macOS, `SO_BINDTODEVICE` on Linux, without root from kernel 5.7, and
`Network.bindSocket` of the app on Android).

Settings: `%APPDATA%\Bondr\einstellungen.json`,
`~/Library/Application Support/Bondr/einstellungen.json` or `~/.config/Bondr/einstellungen.json`.

## Building

```
go test ./...
# Windows (on Windows, no Visual Studio needed):
go build -ldflags "-H windowsgui" -o windows/dist/bondrd.exe ./cmd/bondrd
windows\bauen.cmd
makensis windows/installer.nsi
# macOS (with Xcode):
GOOS=darwin GOARCH=arm64 go build -o mac/kern/bondrd-arm64 ./cmd/bondrd
GOOS=darwin GOARCH=amd64 go build -o mac/kern/bondrd-amd64 ./cmd/bondrd
mac/bauen.sh <version>      # e.g. 3.1.0
# Android (Go core as libbondrd.so, APK in the container or with ANDROID_HOME):
android/bauen.sh release
# Linux:
go build -o linux/bondrd ./cmd/bondrd && linux/bondr.py
```

Every push is checked and built, releases are created for every `v*` tag. Changes are listed
in the [CHANGELOG](CHANGELOG.md) (German).

## License

MIT. The Windows installer contains WinDivert 2.2.2 (LGPL 3 or GPL 2, `WinDivert-LIZENZ.txt`).
