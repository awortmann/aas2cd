# T24: PlantUML-Ausgabe

Testmethode: `plantUml` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft den `PlantUmlPrinter` und die Option `--plantuml`. Die PlantUML-Fassung dient der
Ansicht. Sie zeigt Klassen, Enums, Attribute, Methoden und Assoziationen. Stereotype mit Werten
(semanticId, Einheiten, Qualifier) und Kommentare lässt sie weg. Maßgeblich bleibt der
CD4Code-Text.

## Eingabe

| Datei | Herkunft |
|---|---|
| `milling-machine.json` | wie T6 (Fräsmaschine mit Operation, Relation, Liste) |
| `enums.json` | wie T20 (Enums) |

## Ablauf und Erwartung

**1. `PlantUmlPrinter.print`** auf das gemeinsame Diagramm `Machine` beider Dateien:

| Fall | erwartete PlantUML-Zeilen |
|---|---|
| Rahmen | beginnt mit `@startuml`, endet mit `@enduml`, enthält `title Machine` |
| Klasse mit Stereotyp und Attributen | `class Axis <<collection>> {` / `name : String` / `position : double` |
| Methode | `startProgram(program : String) : boolean` |
| Enum | `enum Priority {` / `LOW` |
| Komposition, geordnet | `Axes *-- "1..*" Axis : axes {ordered}` |
| Assoziation mit Multiplizitäten | `Operation "*" --> "1" Axis : activeAxis` |
| benannte Assoziation | `Axes "*" --> "*" Controller : controlledBy / controlledBy` |
| keine Stereotype mit Werten | `semanticId` kommt nicht vor |

**2. Kommandozeile** mit
`-o target/t24-plantuml/machine.cd --plantuml target/t24-plantuml/machine.puml milling-machine.json`:

- Exit-Code 0
- `machine.puml` enthält `class Axis <<collection>> {`
- `machine.cd` enthält `classdiagram MillingMachine {`

Die erzeugte `.puml`-Datei lässt sich mit PlantUML, einem IDE-Plugin oder auf plantuml.com
rendern. Den Test selbst prüft aas2cd ohne PlantUML-Bibliothek.
