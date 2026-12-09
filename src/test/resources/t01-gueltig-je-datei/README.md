# T1: Jede Eingabedatei ergibt gültiges CD4Code

Testmethode: `producesValidCd4a` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Smoke-Test über alle JSON-Testdaten. Er stellt sicher, dass die Übersetzung für reale
IDTA-Templates und für Instanzmodelle syntaktisch und statisch-semantisch korrektes CD4Code liefert.

## Eingabe

Der Test ist parametrisiert und übersetzt jede Datei **einzeln** in ein eigenes Diagramm.

| Datei | Herkunft | Inhalt |
|---|---|---|
| `nameplate-3-0-3.json` | IDTA 02006-3-0-3 (Template), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | Submodel *Nameplate*, Cardinality-Qualifier, Concept Descriptions |
| `nameplate-4-0-example.json` | IDTA 02006-4-0 (Beispielinstanz), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | Nameplate-Instanz ohne Qualifier und ohne Concept Descriptions |
| `contact-1-0-4.json` | IDTA 02002-1-0-4 (Template), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | Submodel *ContactInformations* |
| `hsebom-1-1-2.json` | IDTA 02011-1-1-2 (Template), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | Submodel *HierarchicalStructures* mit Entities und Relationen |
| `milling-machine.json` | selbst erstellt | Instanzmodell einer 3-Achs-Fräsmaschine (siehe T6) |

Optionen: Standard, also Shells, semanticId-Stereotype und Merge über die semanticId.

## Erwartung

`CdValidator.validate` meldet für jedes der fünf Diagramme keinen Fehler. Geprüft werden
Parser, After-Parse-Trafo, Symboltabelle mit Typauflösung und die Default-CoCos von
CD4Code.

## Deckt ab

- Grammatik-Konformität aller erzeugten Konstrukte: Stereotype mit Werten, Methoden,
  `Optional`/`List`/`Map`, `{ordered}`, Kommentare
- Auflösbarkeit aller verwendeten Typen: `String`, `Date`, Wrapper-Typen, `MultiLanguageText`
- eindeutige Member- und Rollennamen (CoCo 0xC4A27)
