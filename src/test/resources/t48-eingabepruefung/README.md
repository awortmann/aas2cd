# T48: Prüfung der AAS-Eingabe

Testmethode: `inputCheck` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

aas2cd prüft jede Eingabedatei gegen das AAS-Metamodell und meldet Probleme mit Zeile und Spalte
(`InputChecker`). Der Test sichert ab, dass jede Regel greift, dass JSON, XML und AASX dieselben
Befunde liefern, dass die Positionen stimmen und dass die Kommandozeile die Befunde ausgibt,
trotzdem übersetzt und mit `--strict` abbricht.

## Eingabe

Alle Dateien erzeugt [`erzeuge_dateien.py`](erzeuge_dateien.py) (Aufruf in diesem Ordner:
`python3 erzeuge_dateien.py`).

| Datei | Inhalt |
|---|---|
| `fehler.json` | Submodel `Machine data` mit absichtlichen Fehlern, dazu ein zweites Submodel `Copy` mit derselben id |
| `fehler.xml` | dieselben Fehler als XML, ohne die drei, die AAS4J beim Lesen von XML nicht durchlässt oder verwirft (unbekannter `valueType`, unbekannter `modelType`, leere Liste) |
| `fehler.aasx` | AASX-Paket mit dem XML-Teil von `fehler.xml` |
| `syntax.json` | JSON mit fehlendem Komma (Zeile 3) |
| `syntax.xml` | XML mit falsch geschlossenem Element (Zeile 5) |

Die Fehler in `fehler.json`:

| Element | Fehler | Regel |
|---|---|---|
| Submodel `Machine data` | Leerzeichen im idShort | `AASd-002` |
| `Speed` (zweimal) | idShort doppelt; erster Wert `abc` bei `xs:int` | `AASd-022`, `value-type` |
| `Count` | `300` bei `xs:byte` | `value-type` (Wertebereich) |
| `Produced` | `2023-02-30` bei `xs:date` | `value-type` (kein solcher Tag) |
| `Mode` | Qualifier `SMT/Cardinality` = `Many` | `cardinality` (Warnung) |
| `Travel` | Range mit `min` 500 > `max` 10 | `range-order` |
| `Limits` | Liste von Properties mit einer Range als zweitem Element | `AASd-108` |
| `Drive` | ReferenceElement mit den Schlüsseln `Submodel` → `SubmodelElementList Limits` → `Property Speed`; nach einer Liste muss der Index des Elements stehen | `AASd-128` |
| `Torque` | `valueType` = `xs:dbl` | `schema` (nur JSON) |
| `Typo` | `modelType` = `Proprety` | `schema` (nur JSON) |
| `Spare` | Collection mit `"value": []` | `empty-list` (Warnung, nur JSON) |
| `Fax` | MultiLanguageProperty mit leerem deutschen Text | `empty-text` (Warnung, nur JSON) |
| Submodel `Copy` | id `urn:t48:sm` schon vergeben | `unique-id` |

## Erwartung

- `fehler.json`: genau die vierzehn Befunde der Tabelle, sortiert nach Position; zum Beispiel
  `Machine data/Speed (value)` an `fehler.json:13:11` und
  `error: fehler.json:56:11: Machine data/Travel (min): min 500 is greater than max 10 [range-order]`.
  `empty-list` und `empty-text` sind Warnungen; die Meldung zu `Fax` nennt die Sprache:
  `empty text for language "de"; the metamodel requires at least one character or no entry for
  this language`.
- `fehler.xml`: dieselben zehn Befunde ohne die vier nur in JSON; `Speed (value)` in Zeile 9,
  `Limits[1] (modelType)` in Zeile 16, `Drive (value.keys.value)` in Zeile 17, `Copy (id)` in
  Zeile 22. Die Meldung zu `Drive` lautet `key 3 follows a SubmodelElementList and has the value
  "Speed"; it must be the index of the list item (a non-negative integer)`.
- `fehler.aasx`: dieselben zehn Befunde ohne Zeile; der JSON-Pointer bleibt, z. B.
  `/submodels/0/submodelElements/0/value`.
- `syntax.json` und `syntax.xml`: `AasLoader` wirft eine `IOException`; `InputChecker.ofLoadError`
  macht daraus einen Befund der Regel `syntax` an `syntax.json:3:22` bzw. `syntax.xml:5:13`.
- Kommandozeile: `fehler.json` ergibt Exit-Code 0 und auf stderr
  `error: fehler.json:13:11: Machine data/Speed (value): value "abc" is not a valid xs:int [value-type]`;
  mit `--no-input-check` fehlt diese Zeile; mit `--strict` endet der Lauf mit Exit-Code 4 und
  `The input violates the AAS metamodel (see above); nothing written.`; `syntax.json` endet mit
  Exit-Code 3 und `error: syntax.json:3:22: cannot read JSON: Unexpected character …`.
