# U17: SvgRenderer

Testklasse: [`SvgRendererTest`](../../java/de/wortmann/aas2cd/SvgRendererTest.java), geprüfte Klasse:
[`SvgRenderer`](../../../main/java/de/wortmann/aas2cd/SvgRenderer.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die PlantUML-Texte stehen im Test. `SvgRenderer` ist öffentlich,
damit andere Programme (etwa die Web-App) PlantUML genauso aufrufen wie die Kommandozeile.

## Zweck

PlantUML kann über Präprozessor-Befehle Dateien, URLs und Umgebungsvariablen lesen. Ohne
gesetztes Profil gilt `LEGACY`, das `!include` lokaler Dateien erlaubt. `SvgRenderer` setzt
deshalb das Profil `SANDBOX`, damit PlantUML-Text aus fremder Quelle nichts nachladen kann.

## Fälle

| Fall | geprüft |
|---|---|
| SVG | ein Klassendiagramm wird gerendert; beide Klassen stehen im SVG |
| Sicherheitsprofil | nach dem Rendern läuft PlantUML mit `SANDBOX` |
| `!include` | eine lokale Datei mit `class SecretFromFile` wird nicht eingebunden |
| `%getenv` | weder eine Systemeigenschaft noch `HOME` erscheinen im SVG |

Ohne `SANDBOX` schlagen die Fälle `!include` und `%getenv` fehl: Mit den Profilen `LEGACY` und
`INSECURE` bindet PlantUML die Datei ein bzw. liest die Umgebung (bei der Einführung nachgeprüft).
