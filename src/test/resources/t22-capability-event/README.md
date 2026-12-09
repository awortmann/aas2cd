# T22: Capability, Event, annotierte Relation

Testmethode: `capabilityAndEvent` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Elementtypen, die bisher nur als Kommentar erschienen:

- **Capability:** wird eine eigene Klasse `<<capability>>` mit einer Komposition vom Besitzer.
  Capabilities mit gleicher semanticId werden zu einer Klasse zusammengeführt. Weil die Capability
  eine Klasse ist, lassen sich Relationen von und zu ihr auflösen, etwa Capability → Skill im
  Capability-Skill-Service-Modell.
- **BasicEventElement:** wird ein Attribut `<<event>> String`. Seine Stereotype tragen Richtung,
  Zustand, beobachtetes Element und Message-Topic.
- **AnnotatedRelationshipElement:** wird eine Assoziation wie eine einfache Relation. Für die
  nicht übersetzten Annotationen gibt es einen Hinweis.

## Eingabe

`capability-event.json` (selbst erstellt), Submodel *Capabilities*:

- SMC `Drilling` mit der Capability `DrillingCapability` und der Property `MaxDepth`
- SMC `DrillingAgain` mit einer zweiten Capability `DrillingCapability` (gleiche semanticId)
- SMC `DrillSkill` mit der Property `Endpoint`
- RelationshipElement `RealizedBy`: `Drilling/DrillingCapability` → `DrillSkill`
- AnnotatedRelationshipElement `Requires`: `DrillSkill` → `Drilling/DrillingCapability`, mit
  der Annotation `Since`
- BasicEventElement `DepthExceeded`: direction `output`, state `on`, observed
  `Drilling/MaxDepth`, messageTopic `machine/drilling/depth`

## Erwartung

| Fall | erwartete CD4Code-Zeile |
|---|---|
| Capability-Klasse, einmal | `<<capability, semanticId="urn:example:cd:DrillingCapability">> class DrillingCapability;` |
| Kompositionen von beiden Besitzern | `composition Drilling -> (drillingCapability) DrillingCapability [1];` und dasselbe von `DrillingAgain` |
| Relation von der Capability | `association realizedBy [*] DrillingCapability -> (realizedBy) DrillSkill [*];` |
| annotierte Relation zur Capability | `association requires [*] DrillSkill -> (requires) DrillingCapability [*];` |
| Hinweis auf Annotationen | `Capabilities.Requires: annotations of relationship not translated` |
| Event | `<<event, direction="output", state="on", observed="urn:example:sm:caps/Drilling/MaxDepth", messageTopic="machine/drilling/depth">> String depthExceeded;` |

Das Diagramm ist gültiges CD4Code.
