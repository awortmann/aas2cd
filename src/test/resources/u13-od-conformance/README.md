# U13: OdConformance

Testklasse: [`OdConformanceTest`](../../java/de/wortmann/aas2cd/OdConformanceTest.java), geprüfte Klasse:
[`OdConformance`](../../../main/java/de/wortmann/aas2cd/OdConformance.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Klassendiagramm wird im Test von Hand gebaut, AAS-Elemente
stehen als kleine JSON-Bausteine im Test.

## Eingabe

Klassen `Machine` (`name` Pflicht, `note` optional, `points: List<Point>`), `Axis`, `Spindle`,
`Point` (`x` Pflicht); Kompositionen `axes [1..*]` und `spindle [0..1]`. Jeder Test baut ein
Objektdiagramm mit genau einer Art von Verstoß; das Ausgangsdiagramm ist konform.

## Fälle

| Fall | erwarteter Hinweis |
|---|---|
| konformes Diagramm | keiner |
| unbekanntes Attribut | `machine: class Machine has no attribute voltage` |
| fehlender Pflichtwert | `machine: mandatory attribute name has no value` |
| Link ohne Assoziation | falsche Zielklasse und unbekannte Rolle: `no association … from … to …` |
| Anzahl der Links | `link axes is missing (cardinality 1..*)`, `2 links spindle (cardinality 0..1)` |
| Objekte in Werten | Objekte in Listenwerten werden mitgeprüft; Liste für ein einwertiges Attribut wird gemeldet |

Die Schachtelungstiefe von Listen prüft zusätzlich T33.
