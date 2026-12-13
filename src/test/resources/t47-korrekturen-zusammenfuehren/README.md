# T47: Korrekturen beim Zusammenführen und im Objektdiagramm

Testmethode: `mergeAndObjectDiagramCorrections` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Beim Abgleich des Handbuchs mit der Implementierung fielen vier Fehler auf. Jede Eingabedatei
dieses Ordners löst einen davon aus; der Test sichert die Korrektur ab.

| Fehler | Verhalten vorher | Verhalten jetzt |
|---|---|---|
| Relation mit nummerierter Rolle | Die Rolle `feeds` ist in `StationA` durch ein Attribut belegt, die Assoziation heißt deshalb `(feeds2)`. Das Objektdiagramm suchte nur `feeds` und ließ den Link weg (`no association feeds … link omitted`). | Gesucht wird die Rolle oder eine ihrer nummerierten Varianten, die genaue bevorzugt: `link stationA -> (feeds2) lineB;` |
| Zusammengeführte Entities mit verschiedenem `entityType` | Die Klasse trug zwei Stereotype `entityType="CoManagedEntity", entityType="SelfManagedEntity"`. | Der erste `entityType` gilt, ein Hinweis nennt die Abweichung. |
| Leere Collection bzw. Liste vor einer gefüllten | Der Kommentar „members unknown“ (und bei Listen der Hinweis) blieb stehen, obwohl ein späteres Vorkommen die Member lieferte. Das Ergebnis hing von der Reihenfolge ab. | Kommentar und Hinweis entstehen nur, solange die Klasse keine Member hat, und werden entfernt, sobald ein Vorkommen mit Elementen folgt. |
| Liste von Ranges im Objektdiagramm | Die Werte fehlten (`class Limits has no such attribute; value omitted`). | Die Grenzen der Elemente füllen die Listen `…Min` und `…Max`. Fehlt einem Element eine Grenze, meldet ein Hinweis, dass die Positionen beider Listen nicht mehr übereinstimmen. |

## Eingabe

| Datei | Inhalt |
|---|---|
| `nummerierte-rolle.json` | Submodel `Plant` mit den Collections `StationA` (Property `Feeds`) und `LineB` und der Relation `Feeds` von `StationA` nach `LineB` |
| `entity-typen.json` | Submodel `Bom` mit zwei Entities derselben semanticId: `Housing` (CoManagedEntity) und `Motor` (SelfManagedEntity mit globalAssetId) |
| `leere-collection.json` | Submodel `Tools`: Collection `Spare` (leer) vor `Mounted` (mit `Diameter`), beide mit semanticId `…/Tool`; Liste `Reserve` (leer) vor `Inserts` (ein Element mit `Grade`), beide mit semanticIdListElement `…/Insert` |
| `range-liste.json` | Submodel `Limits` mit den Range-Listen `Bands` (zwei vollständige Bereiche) und `Partial` (das erste Element ohne `max`) |

## Erwartung

- `nummerierte-rolle.json`: Klassendiagramm mit `association feeds [*] StationA -> (feeds2) LineB [*];`,
  Objektdiagramm mit `link stationA -> (feeds2) lineB;` und ohne Hinweise.
- `entity-typen.json`: `<<entity, semanticId="urn:example:cd:Part", entityType="CoManagedEntity">> class Housing`
  mit `double weight;` und `Optional<String> globalAssetId;`, dazu der Hinweis
  `Housing: Motor is a SelfManagedEntity, merged with CoManagedEntity; keeping entityType="CoManagedEntity"`.
- `leere-collection.json`: keine Zeile mit „members unknown“ und keine Hinweise; `Spare` enthält
  `Optional<Double> diameter;`, `Insert` enthält `String grade;`.
- `range-liste.json`: Objekt `limits:Limits` mit `bandsMin = [0, 20]`, `bandsMax = [10, 30]`,
  `partialMin = [1, 2]`, `partialMax = [5]` und genau dem Hinweis
  `limits.partialMax: 1 of 2 ranges without max; positions differ from the other bound`.

Alle Klassen- und Objektdiagramme sind für MontiCore gültig.
