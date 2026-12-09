# T7: Gleiche semanticId über Dateien ergibt eine Klasse

Testmethode: `equalSemanticIdsAcrossFilesYieldOneClass` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft das Zusammenführen über Dateigrenzen. So lassen sich mehrere Instanzen zu einem
gemeinsamen Typmodell verdichten.

## Eingabe

| Datei | Inhalt |
|---|---|
| `milling-machine.json` | Fräsmaschine mit den Achsen X und Y (wie T6) |
| `milling-machine-2.json` | zweite Maschine mit Spindelachse S: Name, Position und zusätzlich `MaxSpeed` |

Alle Achsen tragen die semanticId `urn:example:semantics:Axis`. Beide Dateien werden in
**ein** Diagramm übersetzt.

## Erwartung

- `class Axis {` kommt genau einmal vor.
- `Optional<Double> maxSpeed;`, weil `MaxSpeed` nur in einer der drei Achsen vorkommt.
- `String name;` bleibt Pflicht, weil `Name` in allen Achsen vorkommt.
