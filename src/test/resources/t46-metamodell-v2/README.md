# T46: Metamodell V1.0 und V2.0 werden abgewiesen

Testmethode: `metamodelV2Rejected` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

aas2cd liest das Metamodell V3.0 und V3.1. Ältere Serialisierungen sind anders aufgebaut. Bisher
brach XML mit einer Parser-Meldung ab, die den Grund nicht nannte, und JSON ergab mit Exit-Code 0
ein fast leeres Diagramm mit irreführenden Hinweisen (`unsupported element type` mit leerem
Typnamen, „referenced submodel … is not part of the input“). Der Test sichert ab, dass solche
Eingaben mit einer klaren Meldung abgewiesen werden.

## Eingabe

Alle Dateien erzeugt [`erzeuge_dateien.py`](erzeuge_dateien.py) (Aufruf in diesem Ordner:
`python3 erzeuge_dateien.py`).

| Datei | Merkmal der alten Version |
|---|---|
| `machine-v2.json` | V2.0: `modelType` als Objekt, `identification` statt `id`, Abschnitt `assets` |
| `machine-v2.xml` | Namespace `http://www.admin-shell.io/aas/2/0` |
| `machine-v1.xml` | Namespace `http://www.admin-shell.io/aas/1/0` |
| `machine-v2.aasx` | AASX-Paket mit dem XML-Teil von `machine-v2.xml` |

## Erwartung

`AasLoader.load` wirft für jede Datei eine `IOException` mit der Meldung

```
<Datei>: metamodel <Version> is not supported; aas2cd reads V3.0 and V3.1 (convert the file, e.g. with the AASX Package Explorer)
```

mit `<Version>` = `V2.0 or older` für JSON (dort ist V1.0 nicht von V2.0 zu unterscheiden),
`V2.0` bzw. `V1.0` für XML und AASX. Auf der Kommandozeile endet `aas2cd machine-v2.json` mit
Exit-Code 3 (Eingabefehler) und dieser Meldung als `error:`.
