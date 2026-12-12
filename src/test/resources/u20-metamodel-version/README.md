# U20: MetamodelVersion

Testklasse: [`MetamodelVersionTest`](../../java/de/wortmann/aas2cd/MetamodelVersionTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

`MetamodelVersion` erkennt Eingaben für das Metamodell V1.0 und V2.0 an Merkmalen, die V3.0 und
V3.1 nicht haben, damit `AasLoader` sie mit klarer Meldung abweisen kann.

## Eingabe

JSON- und XML-Texte im Test, keine Dateien.

## Erwartung

| Test | erwartet |
|---|---|
| JSON mit `assets`, mit `identification` an einem Submodel, mit `modelType` als Objekt an einer Concept Description | jeweils dieses Merkmal als erstes gefundenes |
| JSON nach V3, leer oder mit einem Element namens `assets` bzw. dem Wert `identification` | kein Merkmal; `checkJson` wirft nicht |
| XML mit Namespace `…/aas/2/0` bzw. `…/aas/1/0` | `UnsupportedVersionException`, Meldung nennt V2.0 bzw. V1.0 |
| XML mit Namespace `…/aas/3/0` oder `…/aas/3/1` | keine Ausnahme |
| alter Namespace erst nach den ersten 4 KB, z. B. als Text in einem Wert | keine Ausnahme: gesucht wird nur die Deklaration am Dokumentanfang |
