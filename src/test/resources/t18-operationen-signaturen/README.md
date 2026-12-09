# T18: Operationen, Signaturregeln

Testmethode: `operationSignatures` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Deckt alle Regeln der Abbildung Operation → Methode ab, auch die, die im IDTA-Template aus T17
nicht vorkommen.

## Eingabe

`operations.json` (selbst erstellt) enthält die Shell *Machine* mit dem Submodel *Control*:

- SMC `Job` mit semanticId `urn:example:semantics:Job` (Program, Quantity)
- Operation `Reset` ohne Variablen, mit semanticId
- Operation `GetTemperature` mit einer Ausgabe `Temperature` (`xs:double`)
- Operation `StartJob` mit den Eingaben SMC `Job` (gleiche semanticId wie oben) und `Priority`
  (`xs:int`, Cardinality `ZeroToOne`) sowie der Ausgabe `Accepted` (`xs:boolean`)
- Operation `Measure` mit den Eingaben Range `Window` (`xs:dateTime`) und SML `Channels` von
  `xs:string` sowie den beiden Ausgaben `Mean` und `Max`
- Operation `Calibrate` mit der Eingabe MLP `Note` und der inoutputVariable `Offset` (`xs:double`)
- Operation `Upload` mit den Eingaben File `Program` und Property `class`
- Entity `Station` (semanticId `urn:example:semantics:Station`) und Operation `Assign` mit den
  Eingaben Entity `Station` (gleiche semanticId) und ReferenceElement `Target`
- SML `Spindles` mit zwei Spindeln (gleiche semanticId). Beide enthalten eine Operation `SetSpeed`,
  einmal mit `Rpm` als `xs:double`, einmal als `xs:int`.

## Erwartung

| Abbildungsregel | erwartete CD4Code-Zeile |
|---|---|
| keine Variablen → `void`, semanticId an der Methode | `<<semanticId="urn:example:semantics:Reset">> void reset();` |
| eine Ausgabe → Rückgabetyp | `double getTemperature();` |
| SMC-Parameter → Klasse mit gleicher semanticId; Cardinality `ZeroToOne` → `Optional` | `boolean startJob(Job job, Optional<Integer> priority);` |
| SMC-Parameter legt keine zweite Klasse an | `class Job {` kommt genau einmal vor |
| Range → `…Min`/`…Max`; SML → `List`; mehrere Ausgaben → Ergebnisklasse | `MeasureResult measure(Date windowMin, Date windowMax, List<String> channels);` |
| Ergebnisklasse enthält alle Ausgaben | `<<operationResult>> class MeasureResult { double mean; double max; }` |
| inoutputVariable → Parameter, Ergebnisklasse und Stereotyp | `<<inout="Offset">> CalibrateResult calibrate(MultiLanguageText note, double offset);` |
| inout-Variable in der Ergebnisklasse | `<<operationResult>> class CalibrateResult { double offset; }` |
| File → `String`; Schlüsselwort als Parametername → `_` | `void upload(String program, String class_);` |
| Entity-Parameter → vorhandene Entity-Klasse; ReferenceElement-Parameter → `String` | `void assign(Station station, String target);`, `class Station` genau einmal |
| Operation in zusammengeführten Listenelementen | `void setSpeed(double rpm);` in Klasse `Spindle` |
| abweichende Signatur beim Zusammenführen → Hinweis, erste bleibt | `conflicting signatures void setSpeed(double rpm) and void setSpeed(int rpm); keeping the first` |

Das Diagramm ist gültiges CD4Code.
