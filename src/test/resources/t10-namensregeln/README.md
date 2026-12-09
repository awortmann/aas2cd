# T10: Namensregeln

Testmethode: `naming` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Unit-Test der Hilfsfunktionen in `AasToCdTranslator`, aus denen CD4Code-Namen gebildet werden.

## Eingabe

Keine Dateien. Die Eingaben stehen direkt im Test.

## Erwartung

| Funktion | Eingabe | Ergebnis | Regel |
|---|---|---|---|
| `decapitalize` | `URIOfTheProduct` | `uriOfTheProduct` | führendes Akronym klein |
| `decapitalize` | `ID` | `id` | reines Akronym |
| `decapitalize` | `ManufacturerName` | `manufacturerName` | lowerCamel |
| `singular` | `Axes` | `Axis` | unregelmäßiger Plural |
| `singular` | `Addresses` | `Address` | `-sses` |
| `singular` | `Properties` | `Property` | `-ies` |
| `singular` | `Markings` | `Marking` | `-s` |
| `identifier` (Typ) | `milling-machine` | `MillingMachine` | Bindestriche zu CamelCase |
| `identifier` (Typ) | `nameplate-3-0` | `Nameplate_3_0` | Ziffernteile mit `_` |
| `identifier` (Member) | `class` | `class_` | Schlüsselwort-Escaping |
| `stripPlaceholder` | `IPCommunication{00}` | `IPCommunication` | IDTA-Zähler entfernen |
