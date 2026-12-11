# T19: IEC 61360, Einheit, Datentyp, Definition

Testmethode: `iec61360` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft, wie die IEC-61360-Angaben aus Concept Descriptions (DataSpecificationIec61360) in das
Diagramm übernommen werden:

- Kurze, maschinenlesbare Angaben werden Stereotype am Attribut: `unit`, `unitId`, `dataType`
  und `valueFormat`.
- Die Definition wird ein Kommentar über dem Attribut oder der Klasse. Bevorzugt wird Englisch,
  dann Deutsch, sonst die erste Sprache. Lange Definitionen werden nach etwa 100 Zeichen umbrochen.
- Eine Data Specification, die direkt im Element eingebettet ist, hat Vorrang vor der Concept
  Description.
- Mit der Option `--no-documentation` (früher `--no-concept-descriptions`) entfallen alle
  diese Angaben.

## Eingabe

`iec61360.json` (selbst erstellt) mit dem Submodel *Tool* und vier Concept Descriptions:

| Element | Concept Description | eingebettete Data Specification |
|---|---|---|
| Submodel `Tool` | Definition nur deutsch | – |
| Property `ShankDiameter` (`xs:double`) | alle Felder: Unit `mm`, UnitId (ECLASS-IRDI), DataType `REAL_MEASURE`, ValueFormat `NR2..3.3`, Definition deutsch und englisch (englisch über 100 Zeichen) | – |
| Property `Weight` (`xs:double`) | keine (keine semanticId) | Unit `kg`, DataType `REAL_MEASURE` |
| Property `Length` (`xs:double`) | Unit `m`, englische Definition | Unit `mm` |
| Property `Material` (`xs:string`) | DataType `STRING` | – |

## Erwartung

| Fall | erwartete CD4Code-Zeilen |
|---|---|
| alle Felder, englische Definition umbrochen | `// Diameter of the cylindrical tool shank … used to` / `// select a matching collet …` / `<<semanticId="urn:example:cd:ShankDiameter", unit="mm", unitId="0173-1#05-AAA480#002", dataType="REAL_MEASURE", valueFormat="NR2..3.3", preferredName="shank diameter">> double shankDiameter;` |
| nur eingebettete Data Specification | `<<unit="kg", dataType="REAL_MEASURE", preferredName="Weight">> double weight;` |
| eingebettet überschreibt Concept Description | `// Overall length of the tool.` / `<<semanticId="urn:example:cd:Length", unit="mm", dataType="REAL_MEASURE", preferredName="Length">> double length;` |
| deutsche Definition an der Klasse | `// Tool: Werkzeug einer Werkzeugmaschine.` |

Mit `documentation = false` (CLI: `--no-documentation`):

- Es bleibt nur `<<semanticId="urn:example:cd:ShankDiameter">> double shankDiameter;`.
- Das Diagramm enthält weder `unit=` noch Definitionen.

Beide Diagramme sind gültiges CD4Code.
