# T13: AASX für Metamodell V3.1

Testmethode: `aasxMetamodelV31` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Die IDTA veröffentlicht viele Templates zusätzlich für das AAS-Metamodell V3.1
(`_forAASMetamodelV3.1.aasx`). Der Übersetzer zielt auf V3.0 (AAS4J 1.0.5). Der Test sichert ab,
dass solche Pakete trotzdem gelesen werden, solange sie keine V3.1-spezifischen Konstrukte
verwenden.

## Eingabe

| Datei | Herkunft | XML-Namespace |
|---|---|---|
| `nameplate-3-0-3-v31.aasx` | `IDTA 02006-3-0-3_Template_Digital Nameplate_forAASMetamodelV3.1.aasx`, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | `https://admin-shell.io/aas/3/1` |
| `nameplate-3-0-3.aasx` | `IDTA 02006-3-0-3_Template_Digital Nameplate.aasx`, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | `https://admin-shell.io/aas/3/0` |

## Erwartung

- Das V3.1-Paket wird ohne Fehler gelesen und ergibt gültiges CD4Code.
- Es stimmt in der Normalform mit dem Diagramm des V3.0-Pakets überein (siehe T11).

## Grenze

Neue Konstrukte von V3.1 werden nicht geprüft und von AAS4J 1.0.5 nicht unterstützt.
