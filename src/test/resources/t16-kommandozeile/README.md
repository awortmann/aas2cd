# T16: Kommandozeile

Testmethode: `commandLine` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft `Aas2CdCli.run` mit einer AASX-Eingabe sowie die Exit-Codes und Meldungen für Erfolg und
Fehler.

## Eingabe

`hsebom-1-1-2.aasx`: IDTA 02011-1-1-2, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/`.

## Ablauf und Erwartung

| Aufruf | Exit-Code | Erwartung |
|---|---|---|
| `-o target/t16-kommandozeile/hsebom.cd -n BoM hsebom-1-1-2.aasx` | 0 | Datei geschrieben, enthält `classdiagram BoM {` und `composition Node -> (node) Node [*];`. Auf stderr steht `Wrote …`. |
| `target/t16-kommandozeile/fehlt.aasx` (existiert nicht) | 3 | stderr enthält `error: …` |
| `--unbekannt hsebom-1-1-2.aasx` | 2 | stderr enthält `Unknown option --unbekannt` |
| ohne Argumente | 2 | Hilfetext auf stderr |
| `hsebom-1-1-2.aasx -o` (Wert fehlt) | 2 | stderr enthält `Option -o needs a value` |
| `--version` und `-V hsebom-1-1-2.aasx` | 0 | stdout enthält zweimal `aas2cd <Version>`, z. B. `aas2cd 0.1.0-SNAPSHOT`; die Version stammt aus `aas2cd.properties`, die Maven beim Bauen füllt. Die Eingabedatei wird nicht übersetzt. |

Die Ausgabe landet unter `target/`, damit der Test auch dort läuft, wo kein System-Temp-
Verzeichnis beschreibbar ist.

## Bedeutung der Exit-Codes

| Code | Bedeutung |
|---|---|
| 0 | Erfolg |
| 1 | erzeugtes Diagramm ist kein gültiges CD4Code |
| 2 | Aufruffehler (unbekannte Option, keine Eingabe) |
| 3 | Eingabedatei nicht lesbar (fehlt, unbekanntes Format, defekt) |
