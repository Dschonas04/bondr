// Paket system stellt den Windows-Proxy und den Autostart ein.
package system

import (
	"errors"

	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/registry"
)

const (
	internetEinstellungen         = `Software\Microsoft\Windows\CurrentVersion\Internet Settings`
	ausnahmen                     = "<local>;localhost;127.*;10.*;172.16.*;172.17.*;172.18.*;172.19.*;172.2*;172.30.*;172.31.*;192.168.*;*.local;*.fritz.box"
	internetOptionSettingsChanged = 39
	internetOptionRefresh         = 37
)

var wininet = windows.NewLazySystemDLL("wininet.dll")

// ProxySetzen trägt die PAC-Datei von bondrd als automatische Konfiguration ein
// (Browser, Store, die meisten Launcher). Läuft bondrd nicht, gehen sie direkt ins Netz
// statt ins Leere. Einen alten festen Eintrag von Bondr schaltet es dabei ab.
func ProxySetzen(adresse string) error {
	if PAC == "" {
		return errors.New("keine PAC-Adresse")
	}
	k, _, err := registry.CreateKey(registry.CURRENT_USER, internetEinstellungen, registry.SET_VALUE|registry.QUERY_VALUE)
	if err != nil {
		return err
	}
	defer k.Close()
	if err := k.SetStringValue("AutoConfigURL", PAC); err != nil {
		return err
	}
	festenEintragAus(k, adresse)
	benachrichtigen()
	return nil
}

// festenEintragAus schaltet den festen Proxy ab, wenn er auf Bondr zeigt (so hat
// Bondr bis 3.3 den Windows-Proxy gesetzt).
func festenEintragAus(k registry.Key, adresse string) {
	if v, _, _ := k.GetStringValue("ProxyServer"); v == adresse {
		k.SetDWordValue("ProxyEnable", 0)
	}
}

// ProxyEntfernen nimmt die PAC-Datei und einen alten festen Eintrag von Bondr heraus.
// Einen fremden Proxy lässt es stehen.
func ProxyEntfernen(adresse string) error {
	k, err := registry.OpenKey(registry.CURRENT_USER, internetEinstellungen, registry.SET_VALUE|registry.QUERY_VALUE)
	if err != nil {
		return err
	}
	defer k.Close()
	if v, _, _ := k.GetStringValue("AutoConfigURL"); v != "" && v == PAC {
		k.DeleteValue("AutoConfigURL")
	}
	festenEintragAus(k, adresse)
	benachrichtigen()
	return nil
}

// ProxyAktiv sagt, ob Windows gerade die PAC-Datei von bondrd verwendet.
func ProxyAktiv(adresse string) bool {
	k, err := registry.OpenKey(registry.CURRENT_USER, internetEinstellungen, registry.QUERY_VALUE)
	if err != nil {
		return false
	}
	defer k.Close()
	v, _, _ := k.GetStringValue("AutoConfigURL")
	return PAC != "" && v == PAC
}

func benachrichtigen() {
	f := wininet.NewProc("InternetSetOptionW")
	if f.Find() != nil {
		return
	}
	f.Call(0, internetOptionSettingsChanged, 0, 0)
	f.Call(0, internetOptionRefresh, 0, 0)
}
