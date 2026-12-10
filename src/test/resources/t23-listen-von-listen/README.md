# T23: Listen von Listen

Testmethode: `listsOfLists` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

CD4Code erlaubt verschachtelte Generics. Eine SubmodelElementList, deren Elemente selbst Listen
sind, wird deshalb ein Attribut `List<List<T>>`. Der Elementtyp `T` wird rekursiv bestimmt:

- Property: Typ nach `valueType`
- Collection: gemeinsame Klasse der Elemente

Fehlt einer inneren Liste ein Beispielelement, wird `String` angenommen, und es gibt einen
Hinweis.

Mit der Instanz-Variante prüft der Test auch die Werte im Objektdiagramm: verschachtelte
Listenwerte im innersten Typ, und Collections in inneren Listen als benannte Objekte im
Listenwert.

Der Test prüft außerdem die Benennung von Listenelement-Klassen ohne Concept Description. Ist die
letzte Silbe der semanticId ein Bezeichner, wird die Klasse danach benannt, hier `Point` aus
`urn:example:cd:Point`.

## Eingabe

`lists.json` (selbst erstellt), Submodel *Geometry*:

| SML | Aufbau |
|---|---|
| `Matrix` | Liste von Listen von `xs:double` (eine innere Liste mit Element, eine leere) |
| `Polygons` | Liste von Listen von SMCs mit der semanticId `urn:example:cd:Point` (X, Y) |
| `Cube` | Liste von Listen von Listen von `xs:int` |
| `Unknown` | Liste von Listen ohne Beispielelement |

`lists-instance.json` (selbst erstellt) ist dasselbe Submodel mit `kind = Instance` und Werten:
`Matrix` = [[1.0, 2.5], []], `Polygons` = [[(0, 0), (1, 0)], [(5, 5)]], `Cube` = [[[1, 2]]].

## Erwartung

| Fall | erwartete CD4Code-Zeile |
|---|---|
| zweistufig, primitiv | `List<List<Double>> matrix;` |
| zweistufig, Collection | `List<List<Point>> polygons;` und `<<collection, semanticId="urn:example:cd:Point">> class Point {` |
| dreistufig | `List<List<List<Integer>>> cube;` |
| ohne Beispiel | `List<List<String>> unknown;` und der Hinweis `Geometry.Unknown: inner list without example; item type String` |

Das Diagramm ist gültiges CD4Code.

Objektdiagramm der Instanz (`lists-instance.json`), von MontiCore als gültig akzeptiert und
ohne Hinweise der Konformitätsprüfung:

| Fall | erwarteter Wert |
|---|---|
| zweistufig, primitiv | `matrix = [ [1.0, 2.5], [] ];` (Leerzeichen, weil `[[` und `]]` eigene Token sind) |
| zweistufig, Collection | `polygons = [ [polygons_0_0:Point { x = 0; y = 0; }, polygons_0_1:Point { … }], [polygons_1_0:Point { x = 5; … }] ];` |
| dreistufig | `cube = [ [ [1, 2] ] ];` |
