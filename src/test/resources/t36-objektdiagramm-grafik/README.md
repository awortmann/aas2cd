# T36: Objektdiagramm als PlantUML und SVG

Testmethode: `objectDiagramGraphics` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die grafische Ausgabe des Objektdiagramms über die Kommandozeile: `--od-plantuml <file>`
schreibt PlantUML, `--od-svg <file>` rendert SVG. `--plantuml-detail` gilt für Klassen- und
Objektdiagramm. Ohne Instanzwerte entsteht keine Grafik, nur ein Hinweis. Die Einzelheiten der
Darstellung prüft U16.

## Eingabe

- `pump.json`: dasselbe Environment wie in T35 (Shell, Instanz-Submodel *Pump* mit Entity
  *Motor*, Template *MaterialSpec*).
- `template.json`: ein Template-Submodel ohne Werte.

## Erwartung

| Aufruf | erwartet |
|---|---|
| `--od-plantuml Pump.puml --od-svg Pump.svg pump.json` | `object "<u>pump : Pump</u>" as pump {` mit `maxPressure = 10.5`; `pump *-- motor : motor` und `pumpAAS --> pump : pump`; keine Notiz; das SVG enthält alle drei Objekte und den Wert; Meldung `Wrote … (object diagram as SVG)` |
| zusätzlich `--plantuml-detail` | Notiz `valueId of material: 0173-1#07-STEEL#001` an *pump* |
| `--od-plantuml None.puml template.json` | keine Datei, Hinweis `no instance values, no object diagram written` |
