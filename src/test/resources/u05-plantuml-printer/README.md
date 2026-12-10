# U5: PlantUmlPrinter

Testklasse: [`PlantUmlPrinterTest`](../../java/de/wortmann/aas2cd/PlantUmlPrinterTest.java), geprüfte Klasse:
[`PlantUmlPrinter`](../../../main/java/de/wortmann/aas2cd/PlantUmlPrinter.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Eingabe

Ein von Hand gebautes Klassendiagramm: Submodel-Klasse mit Dokumentation, Attribut mit Einheit,
Einheiten-ID und Datentyp, Methode mit Listenparameter, leere Klasse, Enum mit Originalwert,
Komposition, benannte geordnete Assoziation, Übersetzungshinweis.

## Fälle

| Detailstufe | geprüft |
|---|---|
| kompakt | Kopf und Ende, Klassen mit Attributen und Methoden, leere Klasse ohne Rumpf, Enum, Komposition (`*--`), Assoziation mit Name, Multiplizitäten und `{ordered}`; keine Notizen, keine Legende, keine Einheiten |
| ausführlich | kurze Stereotyp-Werte (`<<kind: Template>>`), Einheit `[mm]` und weitere Member-Stereotype, Notiz mit Dokumentation, Originalwerte der Enum-Konstanten, Kommentare als Notiz außer reinen Konstanten-Zuordnungen, Übersetzungshinweise als Legende; semanticIds, Einheiten-IDs und lange Werte bleiben verborgen |
