# T6: Instanzmodell Fräsmaschine, alle Elementtypen

Testmethode: `instanceModel` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Deckt die Elementtypen und Sonderfälle ab, die in den IDTA-Templates nicht vorkommen.

## Eingabe

`milling-machine.json` (selbst erstellt) enthält zwei Shells und zwei Submodelle:

- Shell *MillingMachine* referenziert die Submodelle *Axes* und *Operation*.
- Shell *Spindle* referenziert ein Submodel, das in der Datei fehlt.
- Submodel *Axes*:
  - SML `Axes` mit den Achsen X (Name, Position, Range Travel) und Y (Name, Position, Homed)
  - leere SML `AlarmCodes` von `xs:int`
  - SelfManagedEntity `Controller` mit CycleTime (`xs:duration`) und Blob Configuration
- Submodel *Operation*:
  - MLP `State`
  - ReferenceElements `ActiveAxis` (ModelReference auf `Axes/0`) und `Manual` (ExternalReference)
  - RelationshipElement `ControlledBy` (Submodel Axes → Entity Controller)
  - Operation `StartProgram`
  - Property mit dem idShort `class`

Diagrammname: `Test`.

## Erwartung

| Fall | erwartete CD4Code-Zeile |
|---|---|
| Diagrammname aus Parameter | `classdiagram Test {` |
| Listenelemente ohne Concept Description → Singular des Listennamens | `class Axis {` |
| Member in allen Listenelementen → Pflicht | `double position;` |
| Member nur in einem Listenelement → optional | `Optional<Boolean> homed;` |
| Range → Min/Max-Attribute | `Optional<Double> travelMin;` |
| geordnete SML von SMCs → `{ordered}` | `composition Axes -> (axes) Axis [1..*] {ordered};` |
| leere SML von Properties → `List` | `List<Integer> alarmCodes;` |
| SelfManagedEntity → `<<entity>>`-Klasse | `<<entity, entityType="SelfManagedEntity">> class Controller {` |
| Blob → `<<blob>> String`, mit contentType; ohne Wert und ohne Kardinalitäts-Qualifier optional | `<<blob, contentType="application/xml">> Optional<String> configuration;` |
| nicht abbildbarer XSD-Typ → `String` + Stereotyp | `<<valueType="xs:duration">> String cycleTime;` |
| ModelReference auf Listenelement → Assoziation | `association [*] Operation -> (activeAxis) Axis [1];` |
| ExternalReference → Attribut | `<<reference>> String manual;` |
| auflösbare Relation → benannte Assoziation | `association controlledBy [*] Axes -> (controlledBy) Controller [*];` |
| Operation → Methode | `boolean startProgram(String program);` |
| Schlüsselwort als idShort → `_` | `String class_;` |
| Shell referenziert fehlendes Submodel → Hinweis | `referenced submodel urn:example:sm:missing is not part of the input` |
