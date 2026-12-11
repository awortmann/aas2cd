# T34: Relationen mit Platzhalter-Enden

Testmethode: `placeholderRelationships` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Strukturregel für Relationen, deren Enden auf den IDTA-Platzhalter
`https://admin-shell.io/SMT/General/IntentionallyEmpty` zeigen. Submodel-Templates wie
Hierarchical Structures/BoM (IDTA 02011, siehe T4) lassen die Enden von `HasPart`, `IsPartOf`
und `SameAs` offen; erst die Instanzen setzen sie. Liegt eine solche Relation in einer Entity,
verbindet sie die Entities dieses Teilbaums. Die Enden werden deshalb abgeleitet:

- **erstes Ende:** die Entity-Klasse, die die Relation enthält;
- **zweites Ende:** deren einzige Kind-Entity-Klasse (über Komposition), sonst die Entity selbst.

Ein aufgelöstes Ende bleibt, wie es ist. Abgeleitete Assoziationen tragen den Stereotyp
`<<derivedEnds>>`, und ein Hinweis nennt die Ableitung. Außerhalb einer Entity oder bei einem
nicht auflösbaren Ende, das kein Platzhalter ist, bleibt die Relation ein Kommentar.

Assoziationsnamen müssen im Klassendiagramm eindeutig sein. Ein bereits vergebener Name wird
mit der Quellklasse qualifiziert (`hasPart` → `lineHasPart`).

## Eingabe

`plant-template.json`: selbst erstelltes Template-Submodel *Plant* (`kind: Template`).

| Element | Inhalt |
|---|---|
| Entity *Line* | Kind-Entity *Station*, Relation *HasPart* mit zwei Platzhaltern |
| Entity *Station* (in *Line*) | Property *StationNumber*, Relation *HasPart* mit zwei Platzhaltern, keine Kind-Entity |
| Entity *Cell* | zwei Kind-Entities *Robot* und *Conveyor*, Relation *IsPartOf* mit zwei Platzhaltern |
| Entity *Hall* | Relation *Uses*: erstes Ende Platzhalter, zweites Ende ModelReference auf *Line* |
| Collection *Notes* | Relation *SameAs* mit zwei Platzhaltern, aber keine Entity |
| Entity *Area* | Relation *Borders*: erstes Ende Platzhalter, zweites Ende ModelReference auf das fehlende *Missing* |

## Erwartung

| Fall | erwartete CD4Code-Zeile |
|---|---|
| genau eine Kind-Entity-Klasse | `<<derivedEnds>> association lineHasPart [*] Line -> (hasPart) Station [*];` |
| keine Kind-Entity; zuerst übersetzt, behält daher den einfachen Namen | `<<derivedEnds>> association hasPart [*] Station -> (hasPart) Station [*];` |
| mehrere Kind-Entity-Klassen | `<<derivedEnds>> association isPartOf [*] Cell -> (isPartOf) Cell [*];` |
| ein Ende aufgelöst, eines Platzhalter | `<<derivedEnds>> association uses [*] Hall -> (uses) Line [*];` |
| keine Entity | Kommentar `// Notes: relationship SameAs: … -> …` |
| anderes Ende nicht auflösbar | Kommentar `// Area: relationship Borders: … -> urn:example:sm:plant/Missing` |
| Hinweise | `Line.HasPart: relationship ends are placeholders, derived as Line -> Station` bzw. `Area.Borders: relationship ends not resolvable to classes, kept as comment` |

Das Klassendiagramm wird mit MontiCore validiert.

## Grenzen der Regel

Die Regel kennt die Bedeutung der Relation nicht. Bei HSEBoM ergibt sie für `IsPartOf` in
*EntryNode* die Richtung `EntryNode -> Node`, obwohl die Relation fachlich auch nach oben zeigen
kann. Der Stereotyp `<<derivedEnds>>` macht solche Assoziationen deshalb kenntlich.
