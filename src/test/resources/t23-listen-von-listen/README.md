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

## Erwartung

| Fall | erwartete CD4Code-Zeile |
|---|---|
| zweistufig, primitiv | `List<List<Double>> matrix;` |
| zweistufig, Collection | `List<List<Point>> polygons;` und `<<collection, semanticId="urn:example:cd:Point">> class Point {` |
| dreistufig | `List<List<List<Integer>>> cube;` |
| ohne Beispiel | `List<List<String>> unknown;` und der Hinweis `Geometry.Unknown: inner list without example; item type String` |

Das Diagramm ist gültiges CD4Code.
