# U7: OperationValues

Testklasse: [`OperationValuesTest`](../../java/de/wortmann/aas2cd/OperationValuesTest.java), geprüfte Klasse:
[`OperationValues`](../../../main/java/de/wortmann/aas2cd/OperationValues.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Zweck

T33 zeigt den Kommentar zu einer Operation in einem ganzen Objektdiagramm. Dieser Test prüft
den Text einzeln.

## Fälle

| Fall | erwartet |
|---|---|
| Ein-, Ein-/Aus- und Ausgaben | `startProgram(program = "P1", speed = 1.5, counter = 3) : accepted = true, counter = 3` |
| nur Eingaben, nur Ausgaben | `reset(mode = "hard")`, `status() : ok = false` |
| ohne Werte | leerer Text (kein Kommentar), auch bei leerer Property, MultiLanguageProperty, Range und Collection |
| andere Elementtypen | MultiLanguageProperty (bevorzugte Sprache), File, Range (`8..`), Collection mit Werten (`...`) |
| Sonderzeichen | Zeilenumbrüche und Anführungszeichen werden maskiert, der Kommentar bleibt einzeilig |
