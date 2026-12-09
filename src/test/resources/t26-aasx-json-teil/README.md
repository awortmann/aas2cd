# T26: AASX mit JSON-Teil

Testmethoden: `aasxWithJsonPart` und `aasxJsonPartVersusXmlPart` in
[`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Ein AASX-Paket darf den AAS-Teil (aas-spec) statt als XML auch als JSON enthalten. Die IDTA
veröffentlicht ihre Templates nur mit XML-Teil, deshalb war dieser Fall bisher ungetestet. Der
Test prüft:

- AAS4J liest JSON-Teile mit beiden zulässigen Content-Types, `application/json` und
  `text/json`.
- Ein Paket mit JSON-Teil ergibt dasselbe Diagramm wie die JSON-Datei selbst und wie dasselbe
  Template mit XML-Teil.
- Zusatzdateien (Supplementary Files) im Paket stören nicht.
- Ein defekter JSON-Teil führt zu einer verständlichen Fehlermeldung.

AAS4J wählt den Deserializer nach dem Content-Type des AAS-Teils, nicht nach der Dateiendung.
Die Content-Types stehen in `[Content_Types].xml` des Pakets.

## Eingabe

Die Pakete erzeugt das Skript [`erzeuge_pakete.py`](erzeuge_pakete.py) aus den Testdaten anderer
Testfälle (`python3 erzeuge_pakete.py` in diesem Ordner). Es kopiert auch die Vergleichsdateien
hierher.

| Datei | Inhalt | Content-Type des AAS-Teils | Besonderheit |
|---|---|---|---|
| `hsebom-json.aasx` | HSEBoM 1.1.2 (aus T12) | `application/json` | – |
| `nameplate-json.aasx` | Digital Nameplate 3.0.3 (aus T12) | `text/json` | enthält die beiden PNG-Zusatzdateien des IDTA-Pakets samt Beziehungen |
| `milling-machine-json.aasx` | Fräsmaschine (aus T6) | `application/json` | Instanzmodell mit Operation, Referenzen, Relation |
| `abgeschnittener-json-teil.aasx` | Fräsmaschine, JSON-Teil nach der Hälfte abgeschnitten | `application/json` | defekt |
| `hsebom-1-1-2.json`, `nameplate-3-0-3.json`, `milling-machine.json` | die JSON-Dateien zum Vergleich | – | – |
| `hsebom-1-1-2.aasx` | IDTA-Paket mit XML-Teil zum Vergleich | – | – |

## Erwartung

**`aasxWithJsonPart`**, parametrisiert über die drei gültigen Pakete:

- Das Diagramm aus dem Paket ist gültiges CD4Code.
- Es stimmt in der Normalform mit dem Diagramm aus der JSON-Datei überein (siehe T11). Die
  Reihenfolge darf also abweichen, der Inhalt nicht.

**`aasxJsonPartVersusXmlPart`**:

- `hsebom-json.aasx` (JSON-Teil) und `hsebom-1-1-2.aasx` (XML-Teil) ergeben in der Normalform
  dasselbe Diagramm.
- `abgeschnittener-json-teil.aasx` führt zu einer `IOException` mit der Meldung
  `abgeschnittener-json-teil.aasx: cannot read AASX: …`.
