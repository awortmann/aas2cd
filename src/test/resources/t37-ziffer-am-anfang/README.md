# T37: Namen mit Ziffer oder Unterstrich am Anfang

Testmethode: `leadingDigit` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

CD4Code verlangt, dass Typnamen mit einem Großbuchstaben und Attribut- und Rollennamen mit einem
Kleinbuchstaben beginnen. Früher wurde aus der idShort `221-412` (die Produktnummer der WAGO-
Verbindungsklemme 221-412) der Klassenname `_221_412`, den MontiCore ablehnt. Der Test prüft,
dass solche idShorts gültige Namen ergeben und Klassen- wie Objektdiagramm angenommen werden.
Die Regel im Einzelnen prüft U1.

## Eingabe

`terminal.json`: eine Shell mit der idShort `221-412` und ein Instanz-Submodel *TechnicalData*
mit den Properties `3DModelAvailable` (Ziffer am Anfang) und `_internalCode` (Unterstrich am
Anfang).

## Erwartung

| idShort | Klassendiagramm | Objektdiagramm |
|---|---|---|
| `221-412` (Shell) | `<<aas, assetKind="Type">> class N221_412`, `association [*] N221_412 -> (technicalData) TechnicalData [1];` | Objekt `n221_412:N221_412`, `link n221_412 -> (technicalData) technicalData;` |
| `3DModelAvailable` | `boolean n3DModelAvailable;` | `n3DModelAvailable = true;` |
| `_internalCode` | `String internalCode;` | `internalCode = "X-7";` |

Kein Bezeichner beginnt mit `_`; MontiCore nimmt beide Diagramme an.
