# U6: OdLiterals

Testklasse: [`OdLiteralsTest`](../../java/de/wortmann/aas2cd/OdLiteralsTest.java), geprüfte Klasse:
[`OdLiterals`](../../../main/java/de/wortmann/aas2cd/OdLiterals.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Fälle

| Fall | geprüft |
|---|---|
| passende Werte | ganze Zahlen (auch `+3`, `2.0e3` → `2000`, die Grenzen von `int` und `long`), Kommazahlen ohne Exponent (`2.5e1` → `25`), Booleans auch als `1`/`0` und in Großschreibung, Zeichenketten und Datumswerte in Anführungszeichen, Enum-Werte als Konstante über ihren Originalwert |
| nicht passende Werte | `2.5` für `int`, ganze Zahlen außerhalb von `int` bzw. `long` (`2147483648`, `9223372036854775808`, 40 Stellen), `NaN`, `INF`, `-INF` und Überläufe (`1e400` für `double`, `1e39` für `float`), `1,5` für `double`, `yes` für `boolean`, unbekannter Enum-Wert, unbekannter Typ: kein Wert (der Aufrufer behält den Text und meldet es) |
| innerster Typ | Listen werden entfernt, geboxte Typen werden primitiv (`List<List<Integer>>` → `int`), Klassen bleiben |
| Zeichenketten | Anführungszeichen, Backslashes und Zeilenumbrüche werden maskiert, Wagenrückläufe entfernt |
