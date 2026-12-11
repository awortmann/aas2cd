# U15: PlaceholderEnds

Testklasse: [`PlaceholderEndsTest`](../../java/de/wortmann/aas2cd/PlaceholderEndsTest.java), geprüfte Klasse:
[`PlaceholderEnds`](../../../main/java/de/wortmann/aas2cd/PlaceholderEnds.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Klassendiagramm wird im Test von Hand gebaut, Referenzen
stehen als kleine JSON-Bausteine im Test. Das Zusammenspiel mit dem Übersetzer prüft T34.

## Fälle

| Fall | geprüft |
|---|---|
| Platzhalter erkennen | genau ein Schlüssel, dessen Wert auf `/SMT/General/IntentionallyEmpty` endet; keine Schlüssel, fehlende Referenz, ModelReference und ein Platzhalter als letzter von mehreren Schlüsseln zählen nicht |
| Ableitbarkeit | Besitzer ist eine Entity, mindestens ein Ende ist offen, und jedes offene Ende ist ein Platzhalter; nicht bei zwei aufgelösten Enden, bei einem offenen Ende ohne Platzhalter und außerhalb einer Entity |
| Enden ableiten | erstes Ende ist der Besitzer; zweites Ende die einzige Kind-Entity-Klasse, wobei zwei Kompositionen zur selben Klasse einmal zählen und Collections nicht; bei mehreren Kind-Entity-Klassen oder nur einer gerichteten Assoziation der Besitzer |
