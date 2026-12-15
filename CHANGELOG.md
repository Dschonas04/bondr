# Änderungen

## 3.6.0

- Android: Spotr ist jetzt Teil von Bondr. Neuer Reiter „Hotspot“ mit WLAN-Hotspot, USB-Tethering, Betrieb manuell, immer an oder nach Zeitplan, „Zuhause aus“, Kachel und Protokoll. Steuerung per adb über `.hotspot.HotspotSteuerung`, neu mit `zuhause_ort`, `radius`, `waechter` und `fenster` zum Übernehmen von Einstellungen.
- Android: unten zwei Reiter, „Bündeln“ und „Hotspot“. Thema und Zeilen kommen aus dem gemeinsamen Baukasten (Dschonas04/baukasten).
- Android: braucht jetzt Android 11 (vorher 10), weil der Hotspot den TetheringManager aus Android 11 nutzt.

## 3.5.0

- Neue Oberfläche auf allen Plattformen: eine durchgehende Fläche statt Gruppenrahmen und Karten, kleine Abschnittsüberschriften, feine Trennlinien, Ecken mit 4 px.
- Windows: Die letzte Listenspalte passt sich an, wenn eine Bildlaufleiste erscheint.
- Abhängigkeiten aktualisiert, Go 1.27.5.

## 3.4.1

- Windows: Die App zeigt die richtige Version (setzt der Release-Bau aus dem Tag, stand fest auf 3.1.0).
- Windows: Deinstallieren trägt auch die PAC-Datei aus.

## 3.4.0

- Systemproxy über eine PAC-Datei, die bondrd selbst ausliefert (`http://127.0.0.1:47801/proxy.pac`), statt fester Proxy-Einträge. Läuft bondrd nicht (Absturz, harter Neustart, ein VPN hat die Einstellung beim Verbinden kopiert), gehen Browser direkt ins Netz statt ins Leere; die PAC-Datei nennt hinter dem Proxy immer DIRECT. Gilt für macOS und Windows.
- Beim Start räumt bondrd Reste auf, wenn der Systemproxy aus sein soll. Alte feste Einträge von Bondr werden beim Ein- und Ausschalten abgeschaltet.
- macOS: Ob der Systemproxy an ist, liest Bondr aus den Netzwerkdiensten statt aus `scutil --proxy` (zeigt bei verbundenem VPN die Werte des Tunnels).

## 3.3.1

- Android: Der Kern prüft, dass am App-Socket wirklich die eigene App antwortet (gleicher Benutzer), bevor er Sockets oder den Tunnel austauscht.

## 3.3.0

- Bondr für Android: WLAN und Mobilfunk gleichzeitig, alle Apps über ein VPN auf dem Gerät (gVisor-Netzwerkstapel im Go-Kern), TCP und UDP (DNS, QUIC), IPv4 und IPv6, Mobilfunk mit 464XLAT. App mit Live-Durchsatz je Netz, Rollen, Gewicht, Strategie und Schnelleinstellung.
- Datenverbrauch je Weg für den laufenden Monat und insgesamt, über Neustarts hinweg gespeichert (`verbrauch.json`, `/stand` und `POST /verbrauch/zuruecksetzen`).
- Steuerung: `POST /wege`, damit eine App dem Kern die Netze meldet.

## 3.2.0

- Bondr für Linux: GTK-4-App mit Kern, Pakete .deb und .rpm (x86_64, ARM64) und Archiv mit Installationsskript. Bindung per SO_BINDTODEVICE, Systemproxy in GNOME und KDE, Namen der Verbindungen aus NetworkManager.
- Scheitert das Speichern einer Einstellung, sagt Bondr das und behält den alten Wert.

## 3.1.0

- Programme ohne Proxy (Steam) unter Windows per WinDivert über alle Wege.
- Systemproxy nur beim eigenen Proxy-Port, Explorer nur mit geprüftem Pfad.

## 3.0.0

- Lastverteiler mit Gewicht, Reserve, Strategien und Gesundheitsprüfung.
- Kern in Go, Windows-App mit Installer, Mac-App.
