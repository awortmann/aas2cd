# U14: EnumBuilder

Testklasse: [`EnumBuilderTest`](../../java/de/wortmann/aas2cd/EnumBuilderTest.java), geprüfte Klasse:
[`EnumBuilder`](../../../main/java/de/wortmann/aas2cd/EnumBuilder.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Klassendiagramm wird im Test von Hand gebaut, AAS-Elemente
stehen als kleine JSON-Bausteine im Test.

## Eingabe

Eine Concept Description `urn:cd:Level` mit der IEC-61360-Werteliste `low`, `high`;
Properties mit oder ohne semanticId und FormChoices.

## Fälle

| Fall | geprüft |
|---|---|
| FormChoices | Konstanten `FULL`, `ONE_DOWN`, `ONE_UP` in Reihenfolge; Kommentar zur Quelle und zu jedem abweichenden Originalwert |
| IEC-61360-Werteliste hat Vorrang | `LOW`, `HIGH` statt der FormChoices, Quelle im Kommentar |
| kein Enum | `xs:boolean` und Properties ohne erlaubte Werte |
| gleichnamige Konstanten | `A_B`, `A_B_2`, `A_B_3`; ein gleicher Wert kommt nur einmal hinzu |
| Zusammenführen | gleiche semanticId: ein Enum, benannt nach dem ersten, Werte vereinigt, ein Quellkommentar; ohne semanticId bestimmt der Pfad das Enum, der zweite Name bekommt das Präfix des Besitzers |
| Namenskonflikt mit einer Klasse | `MachineMode` statt `Mode` |
