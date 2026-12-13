# U23: InputChecker

Testklasse: [`InputCheckerTest`](../../java/de/wortmann/aas2cd/InputCheckerTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

`InputChecker` prüft eine Eingabedatei gegen das AAS-Metamodell; `InputSchema` stellt das
JSON-Schema bereit, `InputFinding` beschreibt einen Befund. Die Tests prüfen jede Regel einzeln,
die umgeschriebene Typauswahl des Schemas, die lesbaren Elementpfade und Ladefehler.

## Eingabe

Kleine JSON-Environments im Test, keine Dateien.

## Erwartung

| Test | erwartet |
|---|---|
| gültiges Submodel mit einbuchstabigem idShort `X` und einer Range mit `min` = `max` | kein Befund |
| idShorts `_x` und `a-` in einer Collection | zweimal `AASd-002` |
| idShort `A` zweimal unter Geschwistern und einmal in einer Collection; Eingabevariable einer Operation mit `x` bei `xs:int` | ein `AASd-022` (nur unter Geschwistern), ein `value-type` für `S/Op/In (value)` |
| Liste von `xs:int`-Properties mit einem `xs:string`-Element und einem Blob; Liste von Ranges ohne `valueTypeListElement` | `AASd-109`, `AASd-108`, `AASd-109` |
| Qualifier `Cardinality` = `One`, `Multiplicity` = `*`, `SMT/ExampleValue` = `*` | eine Warnung, nur für `Multiplicity` |
| leerer deutscher Text einer MultiLanguageProperty, leerer englischer Text einer `description`, leerer Wert eines Keys | zwei Warnungen `empty-text` mit der Sprache in der Meldung, ein Fehler `schema` mit `empty value; the metamodel requires at least one character` |
| Property ohne `valueType`, mit `valueType` = `string`, `modelType` = `Propertyy` | genau ein `schema`-Befund je Element |
| Typauswahl aus `Blob` und `File` | `modelType` als Aufzählung, je Typ ein `if`/`then` |
| Property in einer Collection in einer Liste | Elementpfad `S/L[0]/V (value)` und die Ausgabe `error: in.json: S/L[0]/V (value): value "x" is not a valid xs:int [value-type]` |
| Ladefehler einer JSON-Datei mit Position, dieselbe Ausnahme für ein AASX-Paket, Ausnahme ohne Position | Befund an `a.json:2:7` mit dem Text ohne Dateinamen; beim AASX keine Zeile, die Position steht in der Meldung; kein Befund |
