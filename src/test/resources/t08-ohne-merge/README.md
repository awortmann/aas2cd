# T8: Ohne Merge getrennte Klassen

Testmethode: `noMergeKeepsSeparateClasses` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Gegenprobe zu T7 mit `mergeBySemanticId = false` (CLI: `--no-merge`).

## Eingabe

Wie T7: `milling-machine.json` und `milling-machine-2.json`.

## Erwartung

- Jede Fundstelle erhält eine eigene Klasse: `class Axis {` und `class Axis2 {`.
- Der Namenskonflikt wird durch Nummerierung aufgelöst.
- Das Diagramm ist gültiges CD4Code.
