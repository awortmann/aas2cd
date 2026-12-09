# T2: Alle Optionskombinationen ergeben gültiges CD4Code

Testmethode: `allOptionCombinationsProduceValidCd4a` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Namenskonflikte entstehen erst, wenn mehrere Dateien zusammenkommen oder ohne Merge jede
Fundstelle eine eigene Klasse erhält. Der Test prüft, dass sie in jeder Konfiguration
aufgelöst werden.

## Eingabe

Alle vier Dateien zusammen in **einem** Diagramm:

| Datei | Herkunft |
|---|---|
| `nameplate-3-0-3.json` | IDTA 02006-3-0-3 (Template), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` |
| `contact-1-0-4.json` | IDTA 02002-1-0-4 (Template), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` |
| `hsebom-1-1-2.json` | IDTA 02011-1-1-2 (Template), unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` |
| `milling-machine.json` | selbst erstellt (siehe T6) |

Optionen: alle 2⁴ = 16 Kombinationen von `includeShells` (`--no-shells`),
`semanticIdStereotypes` (`--no-semantic-ids`), `mergeBySemanticId` (`--no-merge`) und
`documentation` (`--no-documentation`).

## Erwartung

Alle 16 Diagramme sind gültiges CD4Code.

## Deckt ab

- Klassennamen-Konflikte über Dateien hinweg, z. B. `AddressInformation` in Nameplate und
  Contact, `Nameplate` und `MultiLanguageText`
- Weglassen der Shell-Klassen und ihrer Assoziationen
- Weglassen der semanticId-Stereotype
- Identifikation über den Pfad statt über die semanticId, auch für Enums
- Weglassen der Dokumentation (Beschreibungen, displayName, IEC 61360)
