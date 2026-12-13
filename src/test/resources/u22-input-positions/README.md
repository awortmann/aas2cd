# U22: InputPositions

Testklasse: [`InputPositionsTest`](../../java/de/wortmann/aas2cd/InputPositionsTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

`InputPositions` ordnet JSON-Pointern in das Environment Zeile und Spalte der Eingabedatei zu,
damit Befunde der Eingabeprüfung markiert werden können.

## Eingabe

JSON- und XML-Texte im Test, keine Dateien.

## Erwartung

| Test | erwartet |
|---|---|
| JSON: Eigenschaft, Listenelement, unbekannte Eigenschaft, Wurzel | Eigenschaft an ihrem Namen, Listenelement an seinem ersten Zeichen, Unbekanntes an der Position des nächsten bekannten Vorfahren, die Wurzel an 1:1 |
| JSON mit fehlendem Doppelpunkt | die Positionen vor dem Fehler bleiben; der fehlerhafte Eintrag fällt auf sein Objekt zurück |
| keine JSON-Datei | keine Positionen |
| XML parallel zum JSON-Baum | `idShort` des Submodels in Zeile 3, Wert der ersten Property in Zeile 5, zweite Property in Zeile 6, ihr Wert in Zeile 7; Typ-Elemente wie `property` werden übersprungen |
| XML mit DOCTYPE | wird nicht gelesen (kein Nachladen externer Entitäten), keine Positionen |
| AASX (`InputPositions.NONE`) | keine Positionen |
