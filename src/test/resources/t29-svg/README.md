# T29: SVG-Ausgabe

Testmethode: `svg` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft den `SvgRenderer` und die Option `--svg`. aas2cd rendert die PlantUML-Fassung mit der
PlantUML-Bibliothek (MIT-Ausgabe) und der eingebauten Layout-Engine Smetana, also ohne
Graphviz. AWT läuft dabei im Headless-Modus, damit das Rendern auch ohne grafische Sitzung nicht
blockiert (unter macOS hing es sonst beim Verbindungsaufbau zum Fensterserver).

## Eingabe

`milling-machine.json`: wie T6 (Fräsmaschine mit Operation, Relation, Liste).

## Ablauf und Erwartung

**1. `SvgRenderer.render`** auf die kompakte PlantUML-Fassung des Diagramms `Machine`:

- Das Ergebnis ist ein SVG-Dokument: Es beginnt mit `<svg` oder `<?xml` und enthält `</svg>`.
- Es enthält die Texte `Axis` und `startProgram(program : String) : boolean`.

**2. Kommandozeile** mit
`-o target/t29-svg/machine.cd --svg target/t29-svg/machine.svg --plantuml-detail milling-machine.json`:

- Exit-Code 0
- `machine.svg` ist ein vollständiges SVG und enthält die Legende `Translation notes:`, weil
  die ausführliche Stufe gewählt ist.
- stderr meldet `Wrote target/t29-svg/machine.svg (SVG)`.

Das Layout selbst (Positionen, Linienführung) wird nicht geprüft.
