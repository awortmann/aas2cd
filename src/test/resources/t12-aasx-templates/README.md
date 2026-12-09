# T12: AASX ergibt dasselbe Diagramm wie JSON

Testmethode: `aasxEqualsJson` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die AASX-Unterstützung an drei realen IDTA-Paketen. Jedes Paket muss dasselbe
Klassendiagramm ergeben wie die JSON-Serialisierung desselben Templates.

## Eingabe

Der Test ist parametrisiert. Je Template gibt es ein Paar aus AASX und JSON, alle unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/`:

| Template | AASX | JSON | Besonderheit des Pakets |
|---|---|---|---|
| Digital Nameplate 3.0.3 | `nameplate-3-0-3.aasx` | `nameplate-3-0-3.json` | enthält zusätzlich zwei PNG-Dateien (Supplementary Files) |
| Contact Information 1.0.4 | `contact-1-0-4.aasx` | `contact-1-0-4.json` | – |
| HSEBoM 1.1.2 | `hsebom-1-1-2.aasx` | `hsebom-1-1-2.json` | XML-Teil beginnt mit UTF-8-BOM |

## Ablauf

AASX wird mit Eclipse AAS4J (`AASXDeserializer`) gelesen. Das ist ein OPC-Paket (ZIP), aus dem
der AAS-Teil (XML) über `aasx-origin` gefunden wird. Danach geht es weiter wie in T11.
Supplementary Files (Bilder, PDFs) werden nicht ausgewertet.

## Erwartung

Für jedes der drei Templates gilt:

- Das AASX-Diagramm ist gültiges CD4Code.
- Es stimmt in der Normalform mit dem JSON-Diagramm überein (siehe T11).
