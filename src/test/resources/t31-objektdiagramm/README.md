# T31: Objektdiagramm der Instanzwerte

Testmethode: `objectDiagram` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft den `ObjectDiagramBuilder`, den `OdPrinter`, die eigene Konformitätsprüfung
(`OdConformance`) und die MontiCore-Validierung (`OdValidator`). Jedes erzeugte Objektdiagramm
muss MontiCore als gültiges OD4Development akzeptieren. Dazu wird die Symboldatei des
Klassendiagramms unter `target/t31-objektdiagramm/<Name>/<Name>.cdsym` gespeichert.

## Eingabe

| Datei | Herkunft | prüft |
|---|---|---|
| `milling-machine.json` | wie T6 | Objekte, Zahlen, Boolean, Range, MultiLanguageText, Kompositionen, Referenz und Relation als Link, Shell |
| `service-instance.json` | selbst erstellt | Werte je Attributtyp: Enums (Werteliste und FormChoices), Boolean `1`, ungültige Zahl, Exponent, unbekannter Enum-Wert, Anführungszeichen, Liste, Blob, Range |
| `nameplate-4-0-template.json` | IDTA 02006-4-0, wie T30 | Typ aus dem Template |
| `nameplate-4-0-instance-variant.json` | wie T30 | Instanz mit Abweichungen und umbenanntem Element |

## Erwartung

**Fräsmaschine** (Diagramm `Machine`):

| Fall | erwartete Zeilen im Objektdiagramm |
|---|---|
| Kopf | `package instances;`, `import Machine.*;`, `objectdiagram MachineInstances {` |
| Objekt mit Zahlen und Range | `axis:Axis { name = "X"; position = 12.5; travelMin = 0; travelMax = 600; };` |
| zweites Listenelement, Boolean | `axis2:Axis { name = "Y"; position = 3.0; homed = true; …` |
| MultiLanguageProperty als anonymes Objekt | `state = :MultiLanguageText { texts = ["en" -> "running", "de" -> "läuft"]; };` |
| Entity, externe Referenz | `globalAssetId = "urn:example:asset:twincat-ipc";`, `manual = "https://example.org/manual.pdf";` |
| Kompositionen der Listenelemente | `composition axes -> (axes) axis;`, `composition axes -> (axes) axis2;` |
| Shell | `link millingMachine -> (axes) axes;` |
| Referenz und Relation | `link operation -> (activeAxis) axis;`, `link axes -> (controlledBy) controller;` |
| Blob ohne Inhalt | kein Hinweis zu `configuration`: Das Attribut ist optional, weil der Blob in der Instanz ohne Template keinen Wert und keinen Kardinalitäts-Qualifier hat (siehe T38) |

**Service-Instanz:**

| Fall | erwartete Zeile bzw. Hinweis |
|---|---|
| Enum aus Werteliste | `priority = Priority.VERY_HIGH;` |
| Enum aus FormChoices | `mode = Mode.MANUAL;` |
| Boolean `1` | `enabled = true;` |
| Exponent | `weight = 25;` (aus `2.5e1`) |
| Anführungszeichen | `note = "Say \\"hello\\"";` |
| Liste von Properties | `tags = ["urgent", "remote"];` |
| Blob | `attachment = ...;` |
| Range | `windowMin = 8;`, `windowMax = 17;` |
| ungültige Zahl | Hinweis `serviceRequest.quantity: value "abc" does not fit type int; kept as string` |
| unbekannter Enum-Wert | Hinweis `serviceRequest.code: value "unknown" does not fit type Code; kept as string` |

**Nameplate-Variante:**

- `countryOfOrigin = "DE";` stammt aus dem umbenannten Element `Origin` (über die semanticId).
- `ratedVoltage` kommt nicht vor; Hinweis `nameplate.ratedVoltage: class Nameplate has no such
  attribute; value omitted`.
- Hinweise `nameplate.serialNumber: a multi-language value does not fit type String; value
  omitted`, `nameplate.hardwareVersion: more than one value; only the first is kept` und
  `nameplate: mandatory attribute manufacturerName has no value`.
- Nur die Shell der Instanz wird ein Objekt; die Shell der Template-Datei verweist auf dieselbe
  Submodel-Id, ist aber kein Instanzwert.

**Weitere Fälle:**

- Das Template allein ergibt kein Objektdiagramm.
- Negativtest: MontiCore lehnt ein Objektdiagramm mit unbekanntem Typ ab.
