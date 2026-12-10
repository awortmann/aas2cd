# T32: Objektdiagramm auf der Kommandozeile

Testmethode: `objectDiagramCommandLine` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft das Standardverhalten: Enthält die Eingabe Instanzwerte, schreibt die Kommandozeile das
Objektdiagramm neben das Klassendiagramm. Dazu die Optionen `--od` und `--no-od`.

## Eingabe

| Datei | Inhalt |
|---|---|
| `milling-machine.json` | Instanzmodell mit Werten (wie T6) |
| `nameplate-4-0-template.json` | Template ohne Instanzwerte (wie T30) |

## Ablauf und Erwartung

Ausgaben unter `target/t32-objektdiagramm-cli/`; alle Aufrufe enden mit Exit-Code 0.

| Aufruf | Erwartung |
|---|---|
| `-o Machine.cd milling-machine.json` | `Machine.od` (enthält `objectdiagram MillingMachineInstances {`) und `MillingMachine.cdsym` entstehen; stderr: `Wrote …/Machine.od (6 objects, 7 links)` |
| `--no-od -o NoOd.cd milling-machine.json` | kein `NoOd.od` |
| `-o NoOd.cd --no-validate --od custom/instances.od --no-od milling-machine.json` | `--no-od` gewinnt: kein Objektdiagramm |
| `--od custom/instances.od milling-machine.json` | `custom/instances.od` und `custom/MillingMachine.cdsym` entstehen (Klassendiagramm auf stdout) |
| `milling-machine.json` (alles auf stdout) | Hinweis `the input contains instance values; use -o or --od <file> to write the object diagram` |
| `-o Template.cd --od Template.od nameplate-4-0-template.json` | kein `Template.od`; Hinweis `no instance values, no object diagram written` |

Die Symboldatei ist nach dem Klassendiagramm benannt (hier `MillingMachine`, aus dem Namen der
ersten Eingabedatei), nicht nach der Ausgabedatei, weil das Objektdiagramm sie per
`import MillingMachine.*;` einbindet.
