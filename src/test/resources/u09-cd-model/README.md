# U9: Zwischenmodell (Kapselung)

Testklasse: [`CdModelTest`](../../java/de/wortmann/aas2cd/CdModelTest.java), geprüfte Klasse:
[`CdModel`](../../../main/java/de/wortmann/aas2cd/model/CdModel.java) mit `Attribute`,
`CdClass`, `CdEnum` und `Association`  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Modell wird im Test von Hand gebaut.

## Zweck

Das Zwischenmodell ist gekapselt: Multiplizitäten, Typen, Vorkommen, Attribute, Methoden,
Enum-Konstanten, Assoziationsenden und das Package ändern sich nur über Methoden, die ihre
Invarianten prüfen. Der Test legt diese Invarianten fest und stellt mit einem Strukturtest
sicher, dass das so bleibt.

## Fälle

| Fall | geprüft |
|---|---|
| `Card.widen`, alle 16 Paare | das Ergebnis erlaubt genau, was eine der beiden Multiplizitäten erlaubt; vertauschbar und idempotent |
| Attribut: Multiplizität | wird nur weiter (`1` → `0..1` → `*`), nie enger |
| Attribut: Typkonflikt | gleicher Typ bleibt; ein anderer macht das Attribut zu `String`, und das bleibt so |
| Attribut: Pflichtangaben | Name, Typ und Multiplizität dürfen nicht fehlen |
| Klasse: Vorkommen | der Zähler steigt nur; ein Member zählt je Vorkommen einmal |
| Klasse: nur lesbare Sichten | `attributes()`, `methods()` und `constants()` lassen sich nicht ändern |
| Klasse: Attributnamen | ein Attribut braucht einen für Attribute reservierten Namen; der Name einer Rolle wird abgelehnt, ein zweites Attribut gleichen Namens auch; der Übersetzer bekommt bei Konflikt einen nummerierten Namen |
| Klasse: Methoden | die erste Methode eines Namens bleibt, die vorhandene wird zurückgegeben |
| Enum: Konstanten | nur Bezeichner, keine doppelten, kein fehlender Wert |
| Assoziation: Zusammenführen | gleiche Assoziationen erweitern beide Enden, nie enger; eine Rolle kann nicht zugleich Komposition und Assoziation sein |
| Assoziation: eindeutige Namen | `associationName`: die Assoziation, mit der zusammengeführt wird, behält ihren Namen; ein vergebener Name wird mit der Quellklasse qualifiziert (`entryNodeHasPart`), dann nummeriert; unbenannte Assoziationen blockieren keine Namen |
| Assoziation: geordnet | nur Rollen mit mehreren Zielen (`*`, `1..*`) können `{ordered}` sein |
| Diagramm: Package | leeres Package bedeutet kein Package |
| Struktur | per Reflection: jedes Feld der Modellklassen (`CdModel`, `OdModel`, `TypeKey` und ihre inneren Klassen) ist `private` oder `final` |

## Befund

Der Test fand eine Lücke: `addAssociation` hätte eine gerichtete Assoziation mit der Rolle einer
Komposition still in die Komposition übernommen. Im Übersetzer kommt das nicht vor, weil
Rollen verschiedener Art unterschiedliche Namen bekommen; das Modell lehnt es jetzt selbst ab.

## Absicherung des Umbaus

Vor der Kapselung wurden alle 70 Testeingaben mit drei Optionssätzen übersetzt (Klassen- und
Objektdiagramme, PlantUML, Hinweise, Exit-Codes) und nach dem Umbau erneut. Die Ausgaben sind
gleich; in den `.cdsym`-Dateien unterscheiden sich nur die Kennungen, die MontiCore aus
Identitäts-Hashwerten bildet.
