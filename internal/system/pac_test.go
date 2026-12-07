package system

import (
	"os"
	"strings"
	"testing"
)

func TestPACText(t *testing.T) {
	p := PACText("127.0.0.1:1080")
	if !strings.Contains(p, `"PROXY 127.0.0.1:1080; DIRECT"`) {
		t.Fatal("ohne DIRECT als Ausweg")
	}
	if f := os.Getenv("PAC_AUSGABE"); f != "" {
		os.WriteFile(f, []byte(p), 0o644)
	}
}
