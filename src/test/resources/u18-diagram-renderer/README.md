# U18: DiagramRenderer

Testklasse: [`DiagramRendererTest`](../../java/de/wortmann/aas2cd/DiagramRendererTest.java), geprüfte Klasse:
[`DiagramRenderer`](../../../main/java/de/wortmann/aas2cd/DiagramRenderer.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die PlantUML-Texte und, für die Seitengröße, minimale PDF-Bytes
stehen im Test. Die Kommandozeile prüft T40.

## Fälle

| Fall | geprüft |
|---|---|
| SVG wie SvgRenderer | `render(…, Format.SVG)` liefert dasselbe Dokument wie `SvgRenderer.render` |
| PDF mit Text, deterministisch | beginnt mit `%PDF-`; die Klassennamen stehen als Text im PDF (`(Drill)`); ein zweiter Lauf ergibt dieselben Bytes; keine Hinweise |
| PDF: `!include` | das Sicherheitsprofil `SANDBOX` gilt auch für PDF: der Inhalt einer lokalen Datei erscheint nicht |
| große Seiten | eine Seitenkante über 14 400 pt ergibt den Hinweis `PDF page 92611 x 2452 pt exceeds 14400 pt; …`; genau 14 400 pt keinen |
| fehlende Zeichen | Zeichen außerhalb von WinAnsi werden einmal und in Reihenfolge genannt (`Ω α ∑ → 中 文`), höchstens zehn; Latin-1 und die Zusatzzeichen von Windows-1252 (`€`, `„“`, `–`, `…`) nicht |
