# T41: Stil UML

Testmethode: `umlStyle` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft `--plantuml-style uml` über die Kommandozeile: Klassen- und Objektdiagramm im schlichten
UML-Stil (schwarz-weiß, fette Namen, Member in CD4Code-Schreibweise, keine leeren Abschnitte)
als PlantUML, SVG und PDF. Die Einzelheiten prüfen U5 und U16.

## Eingabe

`milling-machine.json`: dasselbe Instanzmodell wie in T29.

## Erwartung

| Ausgabe | erwartet |
|---|---|
| Klassendiagramm, PlantUML | `hide circle` und Stilblock `classDiagram`; `class Axis { String name; double position; Optional<Double> travelMin; …`; `boolean startProgram(String program);`; `Axes *-- "axes {ordered}\n1..*" Axis`; `Operation "*" --> "activeAxis\n1" Axis`; kein `<<submodel>>` |
| Objektdiagramm, PlantUML | `hide circle`, `hide empty members` und Stilblock `objectDiagram`; `position = 12.5;` |
| SVG | `Optional<Double> travelMin;` bzw. `position = 12.5;` als Text |
| PDF | `String name;` als PDF-Text |
