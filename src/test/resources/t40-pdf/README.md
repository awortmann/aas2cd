# T40: PDF-Ausgabe

Testmethode: `pdf` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft `--pdf <file>` und `--od-pdf <file>` über die Kommandozeile, analog zu T29 (SVG):
Klassen- und Objektdiagramm als PDF, kompakt und mit `--plantuml-detail`. Die Einzelheiten
(Sicherheitsprofil, Hinweise zu Seitengröße und Zeichen) prüft U18.

## Eingabe

`milling-machine.json`: dasselbe Instanzmodell wie in T29.

## Erwartung

| Fall | erwartet |
|---|---|
| kompakt und ausführlich, je Klassen- und Objektdiagramm | Datei beginnt mit `%PDF-`; Meldungen `Wrote … (PDF)` und `Wrote … (object diagram as PDF)` |
| Text statt Pfaden | das Klassendiagramm enthält `(MillingMachine)` und `(Axis)`, das Objektdiagramm `(millingMachine : MillingMachine)` als PDF-Text |
| deterministisch | ein zweiter Lauf ergibt dieselben Bytes, kompakt wie ausführlich |
| Detailstufe | kompaktes und ausführliches PDF unterscheiden sich |
| `--no-od` | unterdrückt `--od-pdf`: keine Datei |
