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
| Instanz oder Template | Instanzen (auch ohne `kind`) mit Werten zählen; Templates nie, auch nicht mit Beispielwerten; Instanzen ohne Werte nicht |
