package system

import (
	"fmt"
	"os/exec"
	"strings"
)

const ns = "/usr/sbin/networksetup"

// dienste liefert die eingeschalteten Netzwerkdienste (WLAN, Ethernet, iPhone USB …).
func dienste() ([]string, error) {
	b, err := exec.Command(ns, "-listallnetworkservices").Output()
	if err != nil {
		return nil, err
	}
	var out []string
	for i, z := range strings.Split(string(b), "\n") {
		z = strings.TrimSpace(z)
		if i == 0 || z == "" || strings.HasPrefix(z, "*") {
			continue
		}
		out = append(out, z)
	}
	return out, nil
}

func ausfuehren(args ...string) error {
	if b, err := exec.Command(ns, args...).CombinedOutput(); err != nil {
		return fmt.Errorf("networksetup %s: %v %s", args[0], err, strings.TrimSpace(string(b)))
	}
	return nil
}

// zeigtAufUns sagt, ob ein fester Web-Proxy eines Dienstes auf adresse zeigt
// (so hat Bondr bis 3.3 den Systemproxy gesetzt).
func zeigtAufUns(art, dienst, adresse string) bool {
	host, port, _ := strings.Cut(adresse, ":")
	b, _ := exec.Command(ns, art, dienst).Output()
	t := string(b)
	return strings.Contains(t, "Enabled: Yes") && strings.Contains(t, "Server: "+host+"\n") && strings.Contains(t, "Port: "+port+"\n")
}

// festeEintraegeAus schaltet alte feste Proxy-Einträge ab, die auf Bondr zeigen.
func festeEintraegeAus(dienst, adresse string) {
	if zeigtAufUns("-getwebproxy", dienst, adresse) {
		ausfuehren("-setwebproxystate", dienst, "off")
	}
	if zeigtAufUns("-getsecurewebproxy", dienst, adresse) {
		ausfuehren("-setsecurewebproxystate", dienst, "off")
	}
}

// ProxySetzen trägt in allen Netzwerkdiensten die PAC-Datei von bondrd ein. Läuft
// bondrd nicht, gehen die Programme direkt ins Netz statt ins Leere.
func ProxySetzen(adresse string) error {
	if PAC == "" {
		return fmt.Errorf("keine PAC-Adresse")
	}
	l, err := dienste()
	if err != nil {
		return err
	}
	for _, d := range l {
		if err := ausfuehren("-setautoproxyurl", d, PAC); err != nil {
			return err
		}
		ausfuehren("-setautoproxystate", d, "on")
		festeEintraegeAus(d, adresse)
	}
	return nil
}

// ProxyEntfernen nimmt die PAC-Datei und alte feste Einträge von Bondr aus allen
// Diensten. Fremde Proxy-Einstellungen bleiben stehen.
func ProxyEntfernen(adresse string) error {
	l, err := dienste()
	if err != nil {
		return err
	}
	for _, d := range l {
		if PAC != "" {
			b, _ := exec.Command(ns, "-getautoproxyurl", d).Output()
			if t := string(b); strings.Contains(t, "URL: "+PAC+"\n") && strings.Contains(t, "Enabled: Yes") {
				ausfuehren("-setautoproxystate", d, "off")
			}
		}
		festeEintraegeAus(d, adresse)
	}
	return nil
}

// ProxyAktiv sagt, ob ein Netzwerkdienst die PAC-Datei von bondrd eingetragen hat.
// Absichtlich nicht über scutil --proxy: Ist ein VPN verbunden, zeigt das die beim
// Verbinden kopierten Werte des Tunnels, nicht die eigenen Einstellungen.
func ProxyAktiv(adresse string) bool {
	if PAC == "" {
		return false
	}
	l, err := dienste()
	if err != nil {
		return false
	}
	for _, d := range l {
		b, _ := exec.Command(ns, "-getautoproxyurl", d).Output()
		if t := string(b); strings.Contains(t, "URL: "+PAC+"\n") && strings.Contains(t, "Enabled: Yes") {
			return true
		}
	}
	return false
}
