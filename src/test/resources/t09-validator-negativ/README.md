# T9: Validator erkennt ungültige Diagramme

Testmethode: `validatorRejectsInvalidDiagrams` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Negativtest des `CdValidator`. Ohne ihn hätten alle Gültigkeitsprüfungen der anderen Tests
keine Aussagekraft, falls der Validator Fehler verschlucken würde.

Hintergrund: `CD4CodeTool` aus MontiCore 7.9.0 implementiert die Prüfschritte nicht (Meldung
„not implemented yet“). Der `CdValidator` setzt die Kette deshalb selbst zusammen.

## Eingabe

Drei absichtlich fehlerhafte CD4Code-Dateien, der Test ist parametrisiert:

| Datei | Fehler | erwartete Meldung |
|---|---|---|
| `unbekannter-typ.cd` | Attribut vom Typ `Unknown` | Typ nicht auflösbar (0xA0324) |
| `rollenkonflikt.cd` | Attribut `b` und Rolle `(b)` in Klasse `A` | Namenskonflikt Rolle/Attribut (CoCo 0xC4A27) |
| `syntaxfehler.cd` | Klasse nicht geschlossen | Syntaxfehler, unerwartetes Dateiende |

## Erwartung

`CdValidator.validate(...).isValid()` ist für alle drei Dateien `false`.

Die Fehlermeldungen erscheinen bei `mvn` absichtlich im Log.
