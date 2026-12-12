# U19: XmlDefaults

Testklasse: [`XmlDefaultsTest`](../../java/de/wortmann/aas2cd/XmlDefaultsTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

`XmlDefaults` ergänzt in einem AAS-XML-Dokument vor dem Einlesen mit AAS4J das Element
`<orderRelevant>true</orderRelevant>` in jeder `submodelElementList`, die keines hat. Das
Metamodell (V3.0 und V3.1) setzt `orderRelevant` als optional mit Standardwert `true`. AAS4J 3
speichert es als einfachen Wahrheitswert mit Vorgabe `false` und würde eine Liste ohne Angabe
deshalb als ungeordnet lesen.

## Eingabe

XML-Texte im Test, keine Dateien.

## Erwartung

| Test | erwartet |
|---|---|
| Liste ohne `orderRelevant` | `<orderRelevant>true</orderRelevant>` direkt vor `typeValueListElement`, wie es das XML-Schema verlangt |
| Liste mit `orderRelevant = false` neben einer ohne | der Wert `false` bleibt; insgesamt zwei `orderRelevant`, keines doppelt |
| verschachtelte Listen mit Namensraum-Präfix `aas:` | beide Listen erhalten `aas:orderRelevant`, die innere ohne folgende Elemente am Ende |
| Dokument ohne fehlende Angabe; abgeschnittenes XML | Bytes unverändert; Fehler meldet anschließend AAS4J in eigenen Worten |
| Dokument mit DTD und externer Entity | nicht verarbeitet, Bytes unverändert |
