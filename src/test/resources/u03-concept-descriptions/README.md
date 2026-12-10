# U3: ConceptDescriptions

Testklasse: [`ConceptDescriptionsTest`](../../java/de/wortmann/aas2cd/ConceptDescriptionsTest.java), geprüfte Klasse:
[`ConceptDescriptions`](../../../main/java/de/wortmann/aas2cd/ConceptDescriptions.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Fälle

| Fall | geprüft |
|---|---|
| Concept über die semanticId | alle Felder: englische Definition mit zusammengefassten Leerzeichen, Einheit ohne Leerzeichen, Einheiten-ID (IRDI), Datentyp, leeres `valueFormat` als fehlend, Werteliste ohne Doppelte und Leere |
| idShort und doppelte ids | die erste Concept Description einer id gilt; Beschreibungen ohne IEC 61360 behalten ihren idShort |
| ohne Concept | ohne oder mit unbekannter semanticId: `Concept.NONE` |
| eingebettete Data Specification | überschreibt nur die Felder, die sie hat |
| Sprache der Definition | Englisch, sonst Deutsch, sonst die erste Sprache |
