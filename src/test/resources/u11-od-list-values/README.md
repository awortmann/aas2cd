# U11: OdListValues

Testklasse: [`OdListValuesTest`](../../java/de/wortmann/aas2cd/OdListValuesTest.java), geprüfte Klasse:
[`OdListValues`](../../../main/java/de/wortmann/aas2cd/OdListValues.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Klassendiagramm wird im Test von Hand gebaut, AAS-Elemente
stehen als kleine JSON-Bausteine im Test.

## Eingabe

Klasse `Geometry` mit `matrix: List<List<Double>>`, `polygons: List<List<Point>>`,
`tags: List<String>`, `notes: List<MultiLanguageText>` und `ghosts: List<List<Ghost>>`, wobei
es keine Klasse `Ghost` gibt. Statt die Objekte zu füllen, merkt sich der Test, mit welchen
Pfaden der Füller aufgerufen wurde.

## Fälle

| Fall | geprüft |
|---|---|
| flache Liste | Werte in der Schreibweise des Typs |
| ohne Wert | Properties ohne Wert werden übersprungen |
| Liste von Listen | verschachtelte Werte im innersten Typ, auch leere innere Listen; keine Hinweise |
| Collections in inneren Listen | Objekte `polygons_0_0`, `polygons_0_1`, `polygons_1_0` vom Typ `Point`, unter ihrem Pfad registriert und gefüllt; sie sind Werte, keine Elemente des Diagramms |
| fehlende Elementklasse | Hinweis `type Ghost is no class`, nichts gefüllt |
| mehrsprachige Elemente | `MultiLanguageText`-Objekte nur bei passendem Typ, sonst Hinweis |
| andere Elementtypen | z. B. ReferenceElement in der Liste: weggelassen, mit Hinweis |
