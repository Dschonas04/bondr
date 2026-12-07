package system

import "fmt"

// PAC ist die Adresse der Proxy-Auto-Config, die bondrd selbst ausliefert
// (http://127.0.0.1:<Steuerung>/proxy.pac). main setzt sie beim Start.
//
// Warum PAC statt fester Proxy-Einträge: Steht im System ein fester Proxy und bondrd
// läuft nicht (Absturz, Neustart, harter Abschalt-Befehl, ein VPN hat die Einstellung
// beim Verbinden kopiert), haben Browser kein Internet mehr. Mit PAC passiert das nicht:
// Ist bondrd weg, ist auch die PAC-Datei weg und das System geht direkt ins Netz, und
// eine zwischengespeicherte PAC-Datei nennt hinter dem Proxy immer noch DIRECT.
var PAC string

// PACText liefert die PAC-Datei für den Proxy unter adresse. Hosts im LAN gehen direkt.
// isInNet nur für IP-Adressen, damit für Namen keine DNS-Abfrage entsteht.
func PACText(adresse string) string {
	return fmt.Sprintf(`function FindProxyForURL(url, host) {
  if (isPlainHostName(host) || host == "localhost" || dnsDomainIs(host, ".local") || dnsDomainIs(host, ".fritz.box")) return "DIRECT";
  if (/^\d+\.\d+\.\d+\.\d+$/.test(host) && (isInNet(host, "10.0.0.0", "255.0.0.0") || isInNet(host, "172.16.0.0", "255.240.0.0") ||
      isInNet(host, "192.168.0.0", "255.255.0.0") || isInNet(host, "127.0.0.0", "255.0.0.0") || isInNet(host, "169.254.0.0", "255.255.0.0"))) return "DIRECT";
  if (host.indexOf(":") >= 0) return "DIRECT";
  return "PROXY %s; DIRECT";
}
`, adresse)
}
