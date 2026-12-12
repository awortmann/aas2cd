# U4: CliArguments

Testklasse: [`CliArgumentsTest`](../../java/de/wortmann/aas2cd/CliArgumentsTest.java), geprüfte Klasse:
[`CliArguments`](../../../main/java/de/wortmann/aas2cd/CliArguments.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Zweck

T16 und T32 führen die Kommandozeile als Ganzes aus. Dieser Test prüft das Zerlegen der
Argumente einzeln.

## Fälle

| Fall | geprüft |
|---|---|
| Standardwerte | nur eine Eingabe: alle Ausgaben fehlen, Objektdiagramm an, kompaktes PlantUML im Stil `classic`, Validierung an, Standard-Optionen |
| Optionen mit Wert | Kurz- und Langform, Optionen zwischen mehreren Eingaben, auch `--od-plantuml`, `--od-svg`, `--pdf`, `--od-pdf` und `--plantuml-style` (Groß-/Kleinschreibung egal) |
| Schalter | jeder Schalter, auch der frühere Name `--no-concept-descriptions` |
| Hilfe und Version | `-h`, `--help`, `-V`, `--version` beenden mit Exit-Code 0, auch nach anderen Argumenten |
| Aufruffehler | unbekannte Option, fehlender Wert, keine Eingabe, unbekannter Stil (`--plantuml-style fancy`): Exit-Code 2 mit Meldung |
| Wert mit Bindestrich | ein Wert, der wie eine Option aussieht, wird als Wert genommen |
