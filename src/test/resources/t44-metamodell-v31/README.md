# T44: Metamodell V3.1

Testmethode: `metamodelV31` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft, dass aas2cd die neuen Konstrukte des Metamodells V3.1 liest und übersetzt, und zwar in
JSON, in XML mit dem Namespace `https://admin-shell.io/aas/3/1` und in AASX gleich. Seit dem
Umstieg auf Eclipse AAS4J 3.0.2 brechen XML und AASX bei V3.1-Konstrukten nicht mehr ab
(AAS4J 1.0.5 meldete z. B. `No enum constant … AssetKind.ROLE`).

## Eingabe

Alle Dateien erzeugt [`erzeuge_dateien.py`](erzeuge_dateien.py) (Aufruf in diesem Ordner:
`python3 erzeuge_dateien.py`).

| Datei | Inhalt |
|---|---|
| `robot-v31.json` | Verwaltungsschale `Robot-Arm` mit `assetKind` `Role`; Instanz-Submodel `Robot-Data` |
| `robot-v31.xml` | dasselbe als XML mit Namespace `…/aas/3/1` |
| `robot-v31.aasx` | dasselbe als AASX-Paket mit diesem XML-Teil |
| `nameplate-3-0-3-ns31.xml` | das Digital Nameplate aus T11 (V3.0), nur mit dem Namespace `…/aas/3/1` |

Das Submodel `Robot-Data` enthält:

| Element | V3.1-Konstrukt |
|---|---|
| Property `Serial-No` | idShort mit Bindestrich |
| Entity `Gripper` | ohne `entityType` |
| Entity `Base` | ohne `entityType`, mit `globalAssetId` |
| File `Manual` | ohne `contentType` |
| Liste `Axes` von Collections | ohne `orderRelevant`; Elemente `Axis1`, `Axis2` mit idShort, ein drittes ohne |
| Liste `Tools` von Collections | `orderRelevant = false` |
| RelationshipElement `Mounted` | ohne `first` und `second` |

## Erwartung

Klassendiagramm (gültiges CD4Code):

- `<<aas, assetKind="Role">> class RobotArm`
- `<<entity>> class Gripper { double force; }`: ohne Stereotyp `entityType` und ohne `globalAssetId`
- `<<entity>> class Base { String globalAssetId; double height; }`
- `<<file>> String manual;` ohne `contentType`
- `composition RobotData -> (axes) Axis [1..*] {ordered};`: ohne Angabe gilt `orderRelevant = true`
- `composition RobotData -> (tools) Tool [1..*];`
- Kommentar `relationship Mounted: (empty) -> (empty) (first and second not stated)` und Hinweis
  `RobotData.Mounted: relationship without first and second (optional since metamodel V3.1), kept as comment`

Objektdiagramm (gültiges OD4Development):

- Listenelemente mit idShort heißen danach: `axis1:Axis`, `axis2:Axis`; das Element ohne idShort heißt
  wie bisher nach dem Listennamen: `axis:Axis`.
- `base:Base { globalAssetId = "urn:t44:asset:base"; … }`

XML und AASX ergeben dasselbe Klassendiagramm (Normalform) und dasselbe Objektdiagramm (bis auf
den Kopfkommentar mit dem Dateinamen) wie JSON. `nameplate-3-0-3-ns31.xml` ergibt dasselbe
Diagramm wie `nameplate-3-0-3.xml` aus T11.
