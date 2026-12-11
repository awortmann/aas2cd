# T38: leere Instanzwerte ohne Kardinalitäts-Qualifier sind optional

Testmethode: `emptyInstanceValues` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Ohne Kardinalitäts-Qualifier gilt die Multiplizität 1. In einem Instanz-Submodel, das seinen Typ
selbst bestimmt (`kind = Instance` oder ohne `kind`, kein Template mit seiner semanticId), wird
ein Element ohne Wert stattdessen `0..1`: Im Metamodell ist `value` optional, und ein
Pflichtattribut ohne Wert erzeugte nur einen Hinweis im Objektdiagramm. Der Test prüft die Regel
je Elementtyp und ihre Grenzen. Die Erkennung von „kein Wert“ prüft U8.

## Eingabe

- `instance.json`: Instanz-Submodel *Device* (semanticId `urn:t38:Device`) mit je einem leeren
  und einem gefüllten Element jedes Typs, einer Property mit leerem String, einer leeren Property
  mit `SMT/Cardinality = One`, einer leeren Collection *Housing* und einer Liste *Parts*, deren
  zweites Element *Label* ohne Wert hat.
- `instance-2.json`: zweites *Device* mit derselben semanticId; dort hat *EmptyProperty* einen Wert.
- `template.json`: Template *Rating* mit den leeren Properties *MaxPressure* und *Unit*.
- `rating-instance.json`: Instanz von *Rating*, *Unit* ohne Wert.

## Erwartung

| Fall | erwartet |
|---|---|
| Property, File, Blob ohne Wert | `Optional<String> emptyProperty;`, `<<file, …>> Optional<String> emptyFile;`, `<<blob, …>> Optional<String> emptyBlob;` |
| Property mit leerem String | `Optional<String> blankProperty;`; im Objektdiagramm kein Wert `""` |
| MultiLanguageProperty mit leerer Liste | `Optional<MultiLanguageText> emptyText;` |
| Range ohne Grenzen | `Optional<Double> emptyRangeMin;` und `…Max;` (die Grenzen einer Range sind immer optional) |
| ReferenceElement ohne Wert | `<<reference>> Optional<String> emptyReference;` |
| jeweils mit Wert | Pflicht: `String filledProperty;`, `MultiLanguageText filledText;`, `<<reference>> String filledReference;` usw. |
| leer, aber `SMT/Cardinality = One` | `String requiredSerial;`; einziger Hinweis im Objektdiagramm `device: mandatory attribute requiredSerial has no value` |
| leere Collection | Struktur, kein Wert: `composition Device -> (housing) Housing [1];` |
| Listenelemente, *Label* nur in einem gefüllt | `class Part { Optional<String> label; String code; }` |
| zwei Dateien, *EmptyProperty* nur in der zweiten gefüllt | `Optional<String> emptyProperty;`, `String filledProperty;` |
| Template | leere Elemente bleiben Pflicht: `double maxPressure; String unit;` |
| Instanz gegen ihr Template geprüft | das Template bestimmt den Typ (`String unit;`); Hinweis `rating: mandatory attribute unit has no value` |

Klassen- und Objektdiagramm sind gültig.
