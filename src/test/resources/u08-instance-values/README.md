# U8: InstanceValues

Testklasse: [`InstanceValuesTest`](../../java/de/wortmann/aas2cd/InstanceValuesTest.java), geprüfte Klasse:
[`InstanceValues`](../../../main/java/de/wortmann/aas2cd/InstanceValues.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Die Eingaben stehen als kleine JSON-Bausteine oder von Hand
gebaute Modelle direkt im Test.

## Fälle

| Fall | geprüft |
|---|---|
| Werte | Property, File, Blob, MultiLanguageProperty, Range (min oder max), Event, Operation mit Variablenwert; auch verschachtelt in Collection, Entity und Listen von Listen |
| keine Werte | leere Elemente, leere Container, ReferenceElement, Operation ohne Variablen |
| kein Wert (`lacksValue`) | Property, File, Blob ohne `value`, mit `null` oder leerem String; MultiLanguageProperty ohne `value` oder mit leerer Liste; Range ohne `min` und `max`; ReferenceElement ohne `value` |
| Wert oder Struktur (`lacksValue` falsch) | gefüllte Elemente, auch ein einzelnes Leerzeichen und eine Range mit nur einer Grenze; Collection, List und Entity (auch leer), Operation und Event, deren Inhalt Struktur bzw. kein Datenwert ist |
| Instanz oder Template | Instanzen (auch ohne `kind`) mit Werten zählen; Templates nie, auch nicht mit Beispielwerten; Instanzen ohne Werte nicht |
