# U16: OdPlantUmlPrinter

Testklasse: [`OdPlantUmlPrinterTest`](../../java/de/wortmann/aas2cd/OdPlantUmlPrinterTest.java), geprüfte Klasse:
[`OdPlantUmlPrinter`](../../../main/java/de/wortmann/aas2cd/OdPlantUmlPrinter.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Objektdiagramm wird im Test von Hand gebaut. Das
Zusammenspiel mit der Kommandozeile prüft T36.

## Eingabe

Ein Objekt *drill* mit Zahl, weggelassenem Blob (`...`), mehrsprachigem Text als anonymem
Objekt, einer Liste von Listen mit einem benannten Punkt, einem 72 Zeichen langen Text und einem
Kommentar; dazu *tool* (Komposition), *drillAAS* (Link) und ein Übersetzungshinweis.

## Fälle

| Fall | geprüft |
|---|---|
| kompakt | Kopf mit Quelle und Titel; Objekte als `object "<u>name : Typ</u>" as name { … }` mit Werten; anonymes Objekt inline (`MultiLanguageText{texts = […]}`); verschachtelte Listen mit Leerzeichen (`[ [path_0_0], [] ]`, weil PlantUML `[[` als Link liest); benannte Listenelemente als eigenes Objekt mit gestricheltem Pfeil; lange Werte auf 60 Zeichen gekürzt; Komposition `*--`, Link `-->`; keine Notizen, keine Legende |
| ausführlich | Werte ungekürzt, Kommentare als Notiz am Objekt, Übersetzungshinweise als Legende |
| Stil UML | Stilblock für Objektdiagramme, `hide circle` und `hide empty members` (kein leerer Abschnitt bei Objekten ohne Werte); Werte mit Semikolon (`speed = 1200;`, `path = [ [path_0_0], [] ];`); Kästen, Kompositionen und Links wie im klassischen Stil; ohne Stil wie `CLASSIC` |
| Kürzen langer Werte | bis zur Grenze unverändert, darüber auf die Grenze mit `…` gekürzt |
| SVG | PlantUML rendert das Diagramm; alle Objekte und die verschachtelte Liste stehen im SVG |
