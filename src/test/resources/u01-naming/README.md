# U1: Naming

Testklasse: [`NamingTest`](../../java/de/wortmann/aas2cd/NamingTest.java), geprüfte Klasse:
[`Naming`](../../../main/java/de/wortmann/aas2cd/Naming.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Zweck

Legt die Namensregeln fest, die T10 und T23 nur im Zusammenhang zeigen, einschließlich
Grenzfällen, die in keinem IDTA-Template vorkommen.

## Fälle

| Methode | geprüft |
|---|---|
| `typeName` | UpperCamelCase (`milling-machine` → `MillingMachine`), Ziffernwörter mit `_` (`Nameplate_3_0_3`), IDTA-Platzhalter entfernt, führende Ziffer mit Präfix `N` (`3DModel` → `N3DModel`, `221-412` → `N221_412`), führender Unterstrich entfernt (`_internal` → `Internal`), leer → `Element`, reservierte Namen (`String_`, `Date_`) |
| `memberName` | lowerCamelCase, führende Akronyme (`URIOfTheProduct` → `uriOfTheProduct`, `IPAddress` → `ipAddress`), Leerzeichen, Schlüsselwörter (`class_`, `default_`, `record_`), führende Ziffer mit Präfix `n` (`221-412` → `n221_412`, `{00}` → `n00`), führender Unterstrich entfernt |
| `enumConstant` | UPPER_SNAKE_CASE (`Very high`, `OneDown`, `HTTPServer`), führende Ziffer (`_5`), nur Sonderzeichen → `EMPTY` |
| `nameFromSemanticId` | letzte Silbe von URN und IRI, nichts bei versionierten IRIs und IRDIs |
| `stripPlaceholder` | `{00}` und `__00__`; bleibt nichts übrig, bleibt der idShort |
| `decapitalize` | Einzelbuchstabe, Akronym, Akronym vor Wort |
| `singular` | unregelmäßige Plurale, Endungsregeln (`ies`, `sses`, `ches`, `shes`, `xes`, `s`), sonst `…Item` |

## Befund

Der Test fand einen Fehler in `singular`: Unregelmäßige Plurale wurden auch mitten im Wort
erkannt, aus `Taxes` wurde `Taxis` und aus `Metadata` wurde `Metadatum`. Jetzt zählt ein
unregelmäßiger Plural nur als ganzes Wort, also am Anfang, nach einem Trennzeichen oder als
letztes Wort eines CamelCase-Namens (`SubAxes` → `SubAxis`). Daraus folgen `Tax` und
`MetadataItem`.
