# T17: Operationen im IDTA-Template Time Series Data

Testmethode: `timeSeriesOperations` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Abbildung von Operationen auf CD4Code-Methoden an dem einzigen veröffentlichten
IDTA-Template, das Operationen enthält. Von 260 V3.0-JSON-Dateien im Ordner `published/` des
IDTA-Repos enthält nur die Variante „withOperations“ von Time Series Data Operationen.

## Eingabe

`time-series-data-1-1-3.json`: IDTA 02008-1-1-3, `IDTA 02008-1-1-3_Template_withOperations_TimeSeriesData.json`,
unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/`.

Das Submodel *TimeSeries* enthält drei Operationen:

| Operation | Eingaben | Ausgabe |
|---|---|---|
| `ReadSegments` | Range `Timespan` (`xs:dateTime`) | SMC `Segment` (ohne semanticId) |
| `ReadRecords` | Range `Timespan` (`xs:dateTime`) | SMC `Records` (ohne semanticId) |
| `DeriveSegment` | Range `Timespan`, Property `SamplingInterval`, Property `AggregationMethod` | SMC `Segments`, deren semanticId fälschlich auf *AggregationMethod* zeigt |

Die Ausgaben sind leere Collections ohne passende semanticId. Daran lässt sich der Rückfall auf
gleichnamige Klassen prüfen.

## Erwartung

| Abbildungsregel | erwartete CD4Code-Zeile |
|---|---|
| Operation → Methode mit semanticId-Stereotyp; Range → zwei Parameter | `<<semanticId="https://admin-shell.io/idta/TimeSeries/ReadSegments/1/1", preferredName="ReadSegments", shortName="ReadSegments">> Segment readSegments(Date timespanMin, Date timespanMax);` |
| mehrere Eingaben unterschiedlicher Elementtypen | `Segments deriveSegment(Date timespanMin, Date timespanMax, String samplingInterval, String aggregationMethod);` |
| Ausgabe-SMC ohne semanticId → vorhandene Klasse gleichen Namens | `Records readRecords(Date timespanMin, Date timespanMax);` |
| keine doppelten Klassen | `class Segments` und `class Records` kommen je genau einmal vor |
| Hinweis bei Rückfall auf den Namen | `reusing class Segments of the same name` |
| keine Klasse gleichen Namens → neue, leere Klasse | `<<collection>> class Segment;` |

Das Diagramm ist gültiges CD4Code.
