# U21: XsdValues

Testklasse: [`XsdValuesTest`](../../java/de/wortmann/aas2cd/XsdValuesTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

`XsdValues` prüft Werte von Properties und Grenzen von Ranges gegen ihren XSD-Datentyp und
vergleicht Zahlen für die Reihenfolge der Grenzen einer Range.

## Eingabe

Wertepaare im Test, keine Dateien.

## Erwartung

| Test | erwartet |
|---|---|
| gültige Werte: Booleans (`true`, `0`), Grenzen von `xs:int`, `xs:byte`, `xs:unsignedByte`, `xs:unsignedLong`, sehr große `xs:integer`, Vorzeichen und umgebende Leerzeichen, `-.5` und `3.` als `xs:decimal`, `1.5E-3`, `INF`, `NaN`, Schalttag, Datum mit Zeitzone, Zeitpunkt mit Bruchteilen; ungeprüfte Typen wie `xs:string`, `xs:anyURI`, `xs:duration` | kein Problem |
| ungültige Werte: `yes`, `abc`, `1.0` als `xs:int`, Überlauf von `xs:int`, `xs:byte`, negatives `xs:unsignedInt`, `0` als `xs:negativeInteger`, Exponent bei `xs:decimal`, Komma bei `xs:double`, `Infinity`, 29.02.2023, deutsches Datum, Datum statt Zeitpunkt, Monat 13 | `not a valid …`, `outside the range of …` bzw. `… (no such day)` |
| Vergleich: `5` < `10` (`xs:int`), `1.5E2` = `150`, `' 2 '` > `1` | -1, 0, 1 |
| Vergleich bei `xs:string` oder mit `INF` | kein Ergebnis |
