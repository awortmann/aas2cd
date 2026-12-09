# T25: Translator mehrfach verwenden

Testmethode: `translatorIsReusable` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Früher hielt `AasToCdTranslator` den Zustand eines Laufs in Feldern: Klassen je Pfad, noch zu
übersetzende Operationen, noch aufzulösende Referenzen. Ein zweiter Aufruf von `translate` auf
derselben Instanz hätte die Operationen und Referenzen des ersten Laufs erneut ausgeführt. Seit
dem Umbau lebt dieser Zustand in einem `TranslationContext`, der bei jedem Aufruf neu angelegt
wird. Der Test sichert ab, dass Läufe einander nicht beeinflussen.

## Eingabe

| Datei | Herkunft | Inhalt |
|---|---|---|
| `operations.json` | wie T18 | Operationen, Ergebnisklassen, Listen (viel Zustand in Phase 3 und 4) |
| `milling-machine.json` | wie T6 | Referenzen, Relationen, Operation |

## Ablauf

Mit **einer** Translator-Instanz werden nacheinander übersetzt:

1. `operations.json` als Diagramm `Operations`
2. `milling-machine.json` als Diagramm `Machine`
3. noch einmal `operations.json` als Diagramm `Operations`

## Erwartung

- Lauf 3 liefert exakt denselben Text wie Lauf 1.
- Das Diagramm aus Lauf 2 ist gültiges CD4Code und enthält
  `boolean startProgram(String program);`.
- Das Diagramm aus Lauf 2 enthält nichts aus Lauf 1: weder die Klasse `Control`
  (`>> class Control {`, nicht zu verwechseln mit `Controller`) noch `MeasureResult`.
