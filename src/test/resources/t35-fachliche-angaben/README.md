# T35: fachliche Angaben (IEC 61360, valueId, Asset-Informationen, AllowedValue)

Testmethode: `domainInformation` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Angaben, die die fachliche Bedeutung von Attributen und Shells tragen und bis
Version 0.1.0 ignoriert wurden:

- IEC 61360: `preferredName`, `shortName`, `symbol` und `levelType` als Stereotype;
- `supplementalSemanticIds` als Stereotyp;
- `contentType` von Files (und des Thumbnails der Shell) als Stereotyp;
- `valueId`: im Klassendiagramm nur aus Templates, im Objektdiagramm als Kommentar;
- Asset-Informationen der Shell: `assetType` als Stereotyp, `globalAssetId`,
  `specificAssetIds` und `defaultThumbnail` als Attribute mit Werten im Objektdiagramm;
- `specificAssetIds` einer Entity;
- `SMT/AllowedValue` aus reinen Alternativen als Enum.

## Eingabe

`pump.json`: selbst erstelltes Environment.

| Element | Inhalt |
|---|---|
| Shell *PumpAAS* | assetKind `Instance`, assetType `urn:type:pump`, globalAssetId `urn:asset:pump`, specificAssetIds `serialNumber = P-1`, `manufacturerId = ACME`, Thumbnail `/aasx/pump.png` (`image/png`); verweist auf *Pump* und *MaterialSpec* |
| Instanz-Submodel *Pump* | Property *MaxPressure* (`xs:double`, `10.5`) mit semanticId und zwei supplementalSemanticIds; Property *Condition* (`good`) mit `SMT/AllowedValue` `^(good|bad)$`; Property *Material* (`steel`) mit valueId `0173-1#07-STEEL#001`; File *Manual* (`application/pdf`); SelfManagedEntity *Motor* mit globalAssetId und specificAssetId `serialNumber = M-42` |
| Template-Submodel *MaterialSpec* | Property *Material* mit valueId `0173-1#07-STEEL#001`, ohne Wert |
| Concept Description `urn:cd:MaxPressure` | IEC 61360 mit preferredName (deutsch, englisch), shortName, Einheit `bar`, Symbol `p_max`, Datentyp, levelType nur `max` |

## Erwartung

| Abbildungsregel | erwartete Zeile |
|---|---|
| IEC 61360 und supplementalSemanticIds | `<<semanticId="urn:cd:MaxPressure", supplementalSemanticIds="0173-1#02-AAA123#001, urn:other:Pressure", unit="bar", dataType="REAL_MEASURE", preferredName="Maximum pressure", shortName="MaxPressure", symbol="p_max", levelType="max">> double maxPressure;` |
| AllowedValue aus Alternativen → Enum, Stereotyp bleibt | `<<allowedValue="^(good|bad)$">> Condition condition;`, `enum Condition { GOOD, BAD; }`, Kommentar `values of Condition (SMT/AllowedValue)` |
| valueId im Template | `<<valueId="0173-1#07-STEEL#001">> String material;` in *MaterialSpec* |
| valueId in der Instanz: kein Stereotyp | `String material;` in *Pump* |
| contentType einer File | `<<file, contentType="application/pdf">> String manual;` |
| specificAssetIds einer SelfManagedEntity | `String globalAssetId;` und `Map<String, String> specificAssetIds;` in *Motor* |
| Asset-Informationen der Shell | `<<aas, assetKind="Instance", assetType="urn:type:pump">> class PumpAAS {` mit `String globalAssetId;`, `Map<String, String> specificAssetIds;`, `<<file, contentType="image/png">> String defaultThumbnail;` |

Objektdiagramm:

| Abbildungsregel | erwartete Zeile |
|---|---|
| valueId als Kommentar am Objekt | `// valueId of material: 0173-1#07-STEEL#001` in `pump:Pump` |
| Enum-Wert aus AllowedValue | `condition = Condition.GOOD;` |
| specificAssetIds der Entity | `specificAssetIds = ["serialNumber" -> "M-42"];` |
| Asset-Informationen der Shell | `globalAssetId = "urn:asset:pump";`, `specificAssetIds = ["serialNumber" -> "P-1", "manufacturerId" -> "ACME"];`, `defaultThumbnail = "/aasx/pump.png";` |

Klassen- und Objektdiagramm werden mit MontiCore validiert. Weil *MaterialSpec* ein Template
ohne Werte ist, meldet das Objektdiagramm den fehlenden Link der Shell dorthin als Hinweis.
