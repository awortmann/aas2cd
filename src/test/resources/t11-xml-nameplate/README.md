# T11: XML ergibt dasselbe Diagramm wie JSON

Testmethode: `xmlEqualsJson` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die XML-Unterstützung. Dasselbe Modell muss als XML und als JSON zum selben
Klassendiagramm führen.

## Eingabe

| Datei | Herkunft |
|---|---|
| `nameplate-3-0-3.xml` | XML-Teil `aasx/DigitalNameplateAAS/DigitalNameplateAAS.aas.xml`, entpackt aus dem IDTA-Paket `IDTA 02006-3-0-3_Template_Digital Nameplate.aasx`, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` |
| `nameplate-3-0-3.json` | JSON-Serialisierung desselben Templates, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` |

Die XML-Datei verwendet den Namespace `https://admin-shell.io/aas/3/0`.

## Ablauf

XML wird mit Eclipse AAS4J (`XmlDeserializer`) in das AAS-Metamodell gelesen, mit dem
`JsonSerializer` von AAS4J in die standardisierte JSON-Form gebracht und dann wie JSON übersetzt.

## Erwartung

- Das XML-Diagramm ist gültiges CD4Code.
- Es stimmt in seiner **Normalform** mit dem JSON-Diagramm überein: dieselben Klassen mit
  denselben Membern und dieselben Assoziationen. Die Reihenfolge darf abweichen, weil die IDTA
  XML und JSON mit unterschiedlicher Elementreihenfolge exportiert hat. Der Kopfkommentar mit
  den Dateinamen wird ignoriert.
- `composition Nameplate -> (markings) Marking [*];`

Die Normalform bildet die Hilfsfunktion `normalForm` im Test: jede Klasse mit der sortierten
Menge ihrer Memberzeilen, dazu die sortierten Assoziationen und Kommentare.
