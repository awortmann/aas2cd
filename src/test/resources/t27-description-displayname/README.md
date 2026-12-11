# T27: description und displayName

Testmethode: `descriptionAndDisplayName` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft, dass die eigene Dokumentation der Elemente übernommen wird:

- `description` wird Kommentar über Klasse, Attribut oder Methode, vor der IEC-61360-Definition.
- Gleicht die Definition der description (bis auf Groß-/Kleinschreibung und Schlusspunkt),
  erscheint der Text nur einmal. Sonst erscheint die Definition darunter, mit `Definition:`
  markiert.
- `displayName` wird Stereotyp: `displayName` in der bevorzugten Sprache (Englisch, dann Deutsch,
  sonst die erste), jede weitere Sprache als `displayName_<sprache>`.
- Bei zusammengeführten Elementen gilt die Dokumentation des ersten Vorkommens.
- `--no-documentation` schaltet alles ab.

## Eingabe

| Datei | Herkunft | Inhalt |
|---|---|---|
| `description-displayname.json` | selbst erstellt | siehe unten |
| `nameplate-4-0-example.json` | IDTA 02006-4-0 (Beispielinstanz), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates) | Elemente mit description und displayName, **ohne** Concept Descriptions |

`description-displayname.json`, Submodel *Machine* mit description de/en und displayName en/de:

| Element | Angaben |
|---|---|
| `SerialNumber` | description en; displayName de, en, en-US (Englisch steht nicht an erster Stelle) |
| `Power` | description `nominal power`, Concept Description mit Definition `Nominal power.` |
| `Torque` | description `Torque used for roughing.`, Definition `Maximum torque of the spindle.` |
| `Bezeichnung` | nur displayName de |
| SML `Tools` | zwei Collections mit gleicher semanticId und unterschiedlichen descriptions, ebenso ihre Property `Name` |

## Erwartung

| Fall | erwartete CD4Code-Zeilen |
|---|---|
| Klasse: description (en vor de), displayNames | `// Machine: A machine tool.` / `<<submodel, displayName="Machine", displayName_de="Maschine">> class Machine {` |
| Attribut: Englisch bevorzugt, weitere Sprachen mit Suffix | `// Serial number assigned by the manufacturer.` / `<<displayName="serial number", displayName_de="Seriennummer", displayName_en_us="serial no.">> Optional<String> serialNumber;` |
| description gleich Definition | nur `// nominal power`; `Nominal power.` kommt nicht vor |
| description und andere Definition | `// Torque used for roughing.` / `// Definition: Maximum torque of the spindle.` |
| nur deutscher displayName | `<<displayName="Bezeichnung">> Optional<String> bezeichnung;` |
| erstes Vorkommen gewinnt | `// Tool: First tool description.` und `// Name of the first tool.`; `Second tool` kommt nicht vor |
| IDTA-Instanz ohne Concept Descriptions | `// designation of the entity, company or organization responsible for the manufacturing of the product` / `<<semanticId="0112//2///61360_7#CBA031#001", displayName="manufacturer name">> MultiLanguageText manufacturerName;` |

Mit `documentation = false` (CLI: `--no-documentation`) enthält das Diagramm weder
`displayName` noch `//`-Kommentare.

Alle Diagramme sind gültiges CD4Code.

Die Properties dieses Testfalls haben keine Werte und keinen Kardinalitäts-Qualifier; in einem
Instanz-Submodel ohne Template werden sie deshalb `Optional<…>` (siehe T38).
