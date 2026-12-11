# U2: Qualifiers

Testklasse: [`QualifiersTest`](../../java/de/wortmann/aas2cd/QualifiersTest.java), geprüfte Klasse:
[`Qualifiers`](../../../main/java/de/wortmann/aas2cd/Qualifiers.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Fälle

| Methode | geprüft |
|---|---|
| `cardinality` | alle vier SMT-Kardinalitäten, auch unter `Cardinality`, `Multiplicity` und `SMT/SMT/Cardinality`; Rückfallwert ohne Qualifier, bei unbekanntem Wert und bei anderen Qualifiern |
| `formChoices` | Trennung an `;`, Leerzeichen entfernt, leere und doppelte Werte entfernt, nichts bei leerer Liste oder ohne Qualifier |
| `allowedValueAlternatives` | Enum-Werte aus `SMT/AllowedValue` nur bei reinen Alternativen, mit oder ohne `^…$` und Klammern (auch `(?:…)`), ohne Doppelte; nichts bei anderer Regex-Syntax (`[a-z]+`, `*`, `.`), einer einzigen Alternative, leerer Alternative, unpaarigen Klammern oder anderem Qualifier |
| `stereotypes` | Reihenfolge der Qualifier; gleiche Typen werden zusammengefasst (`requiredLang="en, de"`); Qualifier ohne Wert werden Stereotype ohne Wert; Kardinalität und unbekannte Typen werden keine Stereotype |
