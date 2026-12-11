# T39: valueId in Ergebnisklassen von Operationen

Testmethode: `operationValueIds` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Nur Templates geben eine `valueId` als Stereotyp an. Operationen werden erst übersetzt, wenn alle
Submodelle fertig sind. Früher hing der Stereotyp an den Attributen ihrer Ergebnisklassen deshalb
davon ab, ob das zuletzt übersetzte Submodel ein Template war. Jetzt zählt das Submodel der
Operation selbst.

## Eingabe

- `template-first.json`: Template *Tooling* mit der Operation *Inspect* (Ausgaben *Material* mit
  valueId `0173-1#07-STEEL#001` und *Ok*), danach die Instanz *Status*.
- `instance-first.json`: Instanz *Station* mit der Operation *Probe* (Ausgabe *Material* mit
  valueId `0173-1#07-ALU#001` und *Ok*), danach das Template *Limits*.

## Erwartung

| Eingabe | erwartet |
|---|---|
| `template-first.json` | `class InspectResult { <<valueId="0173-1#07-STEEL#001">> String material; boolean ok; }` (früher ohne Stereotyp) |
| `instance-first.json` | `class ProbeResult { String material; boolean ok; }`, nirgends `valueId` (früher mit Stereotyp) |

Beide Klassendiagramme sind gültig.
