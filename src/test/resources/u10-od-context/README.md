# U10: OdContext

Testklasse: [`OdContextTest`](../../java/de/wortmann/aas2cd/OdContextTest.java), geprüfte Klasse:
[`OdContext`](../../../main/java/de/wortmann/aas2cd/OdContext.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Klassendiagramm wird im Test von Hand gebaut, AAS-Elemente
stehen als kleine JSON-Bausteine im Test.

## Eingabe

Klasse `Machine` mit `name`, `serial` (semanticId `urn:cd:Serial`), `speed: double` und
`state: MultiLanguageText`, Kompositionen `axes` zu `Axis` (semanticId `urn:cd:Axis`) und
`spindle` zu `Spindle`.

## Fälle

| Fall | geprüft |
|---|---|
| eindeutige Objektnamen | `axis`, `axis2`; `axis-2` wird nach den Namensregeln `axis_2`; Objekte landen im Diagramm |
| Objekte je Elementpfad | registrierte Objekte werden über ihren Pfad gefunden |
| Attribut über Name oder semanticId | Name, sonst semanticId (umbenanntes Element), sonst kein Attribut und ein Hinweis |
| Komposition über Rolle oder semanticId | Rolle, sonst semanticId der Teilklasse, sonst ein Hinweis |
| ein Wert je Attribut | der erste Wert bleibt, der zweite wird mit Hinweis verworfen |
| mehrsprachige Werte | passen nur zu `MultiLanguageText`, einfache Werte nur zu anderen Typen; sonst Hinweis |
| Werte und Hinweise | Schreibweise nach Typ (`1.2e3` → `1200`); unpassender Wert bleibt Text, mit Hinweis |
| MultiLanguageText-Objekt | anonymes Objekt mit Map der Texte, kein eigenes Element des Diagramms |
