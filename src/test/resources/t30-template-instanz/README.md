# T30: Template vs. Instanz

Testmethode: `templateVersusInstance` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Submodel-Templates (`kind = Template`) bestimmen den Typ. Ein Instanz-Submodel mit derselben
semanticId darf die Klasse nicht verändern, sondern wird gegen das Template geprüft
(`InstanceChecker`). Früher wurden Instanzen in die Template-Klasse zusammengeführt. Eine
unvollständige Instanz machte so ein Pflichtelement optional, und instanzspezifische Elemente
landeten im Typ. Dieses Verhalten bleibt mit `--merge-instances` abrufbar.

## Eingabe

| Datei | Herkunft | Inhalt |
|---|---|---|
| `nameplate-4-0-template.json` | IDTA 02006-4-0, Template, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates) | `kind = Template` |
| `nameplate-4-0-example.json` | IDTA 02006-4-0, Beispielinstanz, unverändert | `kind = Instance`, gleiche semanticId, passt zum Template |
| `nameplate-4-0-instance-variant.json` | abgeleitet aus der Beispielinstanz | absichtlich abweichend, siehe unten |

Abweichungen der Variante, Submodel-Id `…/DigitalNameplate/4/0/variant`:

| Änderung | Art der Abweichung |
|---|---|
| `ManufacturerName` entfernt | Pflichtelement fehlt |
| `PostalCode` aus `AddressInformation` entfernt | Pflichtelement in einer Collection fehlt |
| `MarkingFile` aus dem ersten Element von `Markings` entfernt | Pflichtelement in einem Listenelement fehlt |
| Property `RatedVoltage` ergänzt | nicht Teil des Templates |
| `SerialNumber` als MultiLanguageProperty statt Property | anderer Elementtyp |
| `HardwareVersion` doppelt | zu häufig (Cardinality `0..1`) |
| `CountryOfOrigin` in `Origin` umbenannt, semanticId unverändert | **keine** Abweichung: Zuordnung über die semanticId |
| eigene Shell `NameplateVariantAAS` mit Verweis auf die Variante | Shell soll auf die Template-Klasse zeigen |

## Erwartung

**Standard (Prüfen):**

- Die Klassen `Nameplate`, `AddressInformation` und `Marking` sind bei Template allein,
  Template + Beispiel und Template + Variante identisch (verglichen über die Normalform, siehe
  T11). Insbesondere bleibt `MultiLanguageText manufacturerName;` Pflicht, und `ratedVoltage`
  kommt nicht vor.
- Zur IDTA-Beispielinstanz gibt es keinen Hinweis.
- Zur Variante gibt es genau diese Hinweise (Präfix `Instance …/variant: `):
  - `ManufacturerName is missing (cardinality 1)`
  - `AddressInformation/PostalCode is missing (cardinality 1)`
  - `Markings[0]/MarkingFile is missing (cardinality 1)`
  - `RatedVoltage is not part of the template`
  - `SerialNumber is a MultiLanguageProperty, the template has a Property`
  - `HardwareVersion occurs 2 times (cardinality 0..1)`
- Zu `Origin` gibt es keinen Hinweis.
- `association [*] NameplateVariantAAS -> (nameplate) Nameplate [1];`

**Mit `mergeInstances` (CLI: `--merge-instances`):**

- Die Instanz verändert die Klasse wie früher: `Optional<MultiLanguageText> manufacturerName;`,
  `Optional<Double> ratedVoltage;` und `Optional<String> origin;`.
- Die Kommandozeile mit `--merge-instances` liefert dasselbe (Exit-Code 0, `ratedVoltage` in
  der Ausgabe).

Alle Diagramme sind gültiges CD4Code.
