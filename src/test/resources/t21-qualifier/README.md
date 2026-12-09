# T21: Qualifier

Testmethode: `qualifiers` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Auswertung der Qualifier von Submodel-Templates:

- Einschränkungen und Vorgabewerte werden Stereotype:

  | Qualifier | Stereotyp |
  |---|---|
  | `SMT/AllowedValue` | `allowedValue` |
  | `SMT/AllowedRange` | `allowedRange` |
  | `SMT/RequiredLang` | `requiredLang` (mehrere werden mit `, ` verbunden) |
  | `SMT/DefaultValue` | `defaultValue` |
  | `SMT/InitialValue` | `initialValue` |
  | `SMT/EitherOr` | `eitherOr` |
  | `SMT/AccessMode` | `accessMode` |

- Die Multiplizität kommt auch aus den älteren Qualifier-Typen `Multiplicity` und `Cardinality`
  sowie aus der in Templates vorkommenden Schreibweise `SMT/SMT/Cardinality`.
- Beispiele und Editorhinweise gehören nicht zum Typ und werden ignoriert, z. B.
  `SMT/ExampleValue` und `FormInfo`.

## Eingabe

`qualifiers.json` (selbst erstellt) mit dem Submodel *Settings*:

| Element | Qualifier |
|---|---|
| Property `Code` | `SMT/Cardinality: One`, `SMT/AllowedValue: [A-Z]{3}`, `SMT/ExampleValue: ABC`, `FormInfo: fill in a code` |
| Property `Percentage` (`xs:int`) | `SMT/AllowedRange: [0, 100]`, `SMT/DefaultValue: 50`, `SMT/InitialValue: 0` |
| MLP `Label` | zweimal `SMT/RequiredLang` (`en`, `de`) |
| Property `Token` | `SMT/AccessMode: WriteOnly` |
| Property `Tags` | `Multiplicity: ZeroToMany` |
| Property `Note` | `Cardinality: ZeroToOne` |
| Property `Legacy` | `SMT/SMT/Cardinality: OneToMany` |
| SMC `Contact` | `SMT/EitherOr: phone or email` |

## Erwartung

| Fall | erwartete CD4Code-Zeile |
|---|---|
| AllowedValue | `<<allowedValue="[A-Z]{3}">> String code;` |
| Bereich und Vorgabewerte | `<<allowedRange="[0, 100]", defaultValue="50", initialValue="0">> int percentage;` |
| mehrere Sprachen | `<<requiredLang="en, de">> MultiLanguageText label;` |
| Zugriffsmodus | `<<accessMode="WriteOnly">> String token;` |
| Qualifier an einer Collection | `<<collection, eitherOr="phone or email">> class Contact {` |
| ältere Cardinality-Qualifier | `List<String> tags;`, `Optional<String> note;`, `List<String> legacy;` |
| ignorierte Qualifier | `ABC` und `fill in` kommen nicht vor |

Das Diagramm ist gültiges CD4Code.
