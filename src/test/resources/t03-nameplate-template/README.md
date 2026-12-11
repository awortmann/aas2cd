# T3: Digital Nameplate 3.0.3 (Template)

Testmethode: `nameplateTemplate` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die zentralen Abbildungsregeln an einem realen Template mit Qualifiern.

## Eingabe

`nameplate-3-0-3.json`: IDTA 02006-3-0-3, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/`. Das Submodel *Nameplate* hat 20 Properties,
6 MultiLanguageProperties, 4 SMCs, 4 Files und 2 SubmodelElementLists. Alle Elemente tragen den
Qualifier `SMT/Cardinality`. Dazu kommen 30 Concept Descriptions.

## Erwartung

| Abbildungsregel | erwartete CD4Code-Zeile |
|---|---|
| MLP, Cardinality `One` → Datentyp-Attribut | `MultiLanguageText manufacturerName;` |
| MLP, `ZeroToOne` → `Optional` | `Optional<MultiLanguageText> manufacturerProductRoot;` |
| `xs:date`, `ZeroToOne` → `Optional<Date>` | `Optional<Date> dateOfManufacture;` |
| Property, `ZeroToMany` → `List` | `List<String> markingAdditionalText;` |
| verlustbehafteter Typ `xs:anyURI` → `String` + Stereotyp | `valueType="xs:anyURI">> String uriOfTheProduct;` |
| Listenelemente ohne idShort → Klasse nach Concept Description | `class Marking {` |
| SML (`ZeroToOne`) mit Elementen (`OneToMany`) → Komposition `[*]` | `composition Nameplate -> (markings) Marking [*];` |
| SMC, `ZeroToOne` → Komposition `[0..1]` | `composition Nameplate -> (assetSpecificProperties) AssetSpecificProperties [0..1];` |
| Shell → `<<aas>>`-Klasse mit assetKind und assetType, globalAssetId als Attribut | `<<aas, assetKind="Type", assetType="Type">> class DigitalNameplateAAS {` / `String globalAssetId;` |
| Submodel-Referenz der Shell → Assoziation | `association [*] DigitalNameplateAAS -> (nameplate) Nameplate [1];` |

Indirekt geprüft wird außerdem, dass `URIOfTheProduct` zu `uriOfTheProduct` wird (führendes
Akronym).
