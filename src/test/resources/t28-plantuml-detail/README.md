# T28: Ausführliche PlantUML-Ausgabe

Testmethode: `plantUmlDetailed` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Detailstufe `PlantUmlPrinter.Detail.DETAILED` (CLI: `--plantuml-detail`) und grenzt
sie gegen die kompakte Standardausgabe ab.

## Eingabe

| Datei | Herkunft | liefert |
|---|---|---|
| `iec61360.json` | wie T19 | Einheiten, IEC-Datentypen, Definition an der Klasse `Tool` |
| `enums.json` | wie T20 | Enums mit Originalwerten |
| `milling-machine.json` | wie T6 | Entity mit `entityType`, `valueType`-Stereotyp, Übersetzungshinweis zur Shell `Spindle` |

Alle drei Dateien werden zum Diagramm `Demo` übersetzt.

## Erwartung

**Ausführlich:**

| Fall | erwartete PlantUML-Zeilen |
|---|---|
| Einheit in eckigen, weitere Werte in geschweiften Klammern | `shankDiameter : double [mm] {dataType=REAL_MEASURE} {valueFormat=NR2..3.3} {preferredName=shank diameter}` |
| Werttyp-Stereotyp am Attribut | `cycleTime : String {valueType=xs:duration}` |
| kurzer Klassen-Stereotyp mit Wert | `class Controller <<entity>> <<entityType: SelfManagedEntity>> {` |
| Dokumentation als Notiz | `note top of Tool` / `Werkzeug einer Werkzeugmaschine.` / `end note` |
| Originalwerte der Enum-Konstanten | `VERY_HIGH (Very high)` |
| Notiz am Enum ohne die Zuordnungskommentare | `note top of Priority` mit nur `values of Priority (IEC 61360 value list)`; `VERY_HIGH = ` kommt nicht vor |
| Übersetzungshinweise als Legende | `legend bottom left` / `Translation notes:` / `- Shell Spindle: referenced submodel urn:example:sm:missing is not part of the input` |
| keine Bezeichner | `semanticId` und `unitId` kommen nicht vor |

**Kompakt:**

- `PlantUmlPrinter.print(model)` liefert dasselbe wie `Detail.COMPACT`.
- Es erscheinen `shankDiameter : double` ohne Zusätze und `class Controller <<entity>> {`.
- Es gibt keine Notizen und keine Legende.
