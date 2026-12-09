# T14: Formaterkennung und Fehlermeldungen

Testmethode: `formatDetection` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft zweierlei:

- Das Format wird bei unbekannter Dateiendung am Inhalt erkannt: `PK` (ZIP) bedeutet AASX,
  `<` bedeutet XML, `{` bedeutet JSON.
- Defekte Eingaben führen zu einer verständlichen `IOException`, die Datei und Format nennt.
  Rohe Parser-Ausnahmen dürfen nicht durchschlagen.

## Eingabe

| Datei | Inhalt | Erwartung |
|---|---|---|
| `milling-machine-json.dat` | JSON (Fräsmaschine, wie T6) | erkannt als JSON, enthält `class Axis {` |
| `nameplate-xml.dat` | XML (Nameplate, wie T11) | erkannt als XML, enthält `class Marking {` |
| `hsebom-aasx.dat` | AASX (HSEBoM, wie T12) | erkannt als AASX, enthält `class Node {` |
| `kein-aas.txt` | Klartext | `IOException`: `kein-aas.txt: unknown format …` |
| `abgebrochen.xml` | abgeschnittenes AAS-XML | `IOException`: `abgebrochen.xml: cannot read XML: …` |
| `kaputt.aasx` | beginnt mit `PK`, ist aber kein gültiges ZIP | `IOException`: `kaputt.aasx: cannot read AASX: …` |

Die Endung hat Vorrang vor dem Inhalt. Die `.dat`-Dateien prüfen deshalb gezielt die Erkennung
am Inhalt.
