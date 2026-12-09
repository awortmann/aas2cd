# aas2cd: Verwaltungsschale → UML/P-Klassendiagramm

Übersetzt Modelle der Verwaltungsschale (Asset Administration Shell, AAS V3.0) aus JSON, XML
oder AASX-Paketen in UML/P-Klassendiagramme (CD4Code, MontiCore). Jedes erzeugte Diagramm wird
mit der MontiCore-CD4Code-Infrastruktur (Parser, Symboltabelle, Default-CoCos) geprüft.

CD4Code ist die Obermenge von CD4Analysis, die zusätzlich Methoden kennt. Operationen der
Verwaltungsschale werden so zu echten Methodensignaturen, und das Ergebnis lässt sich direkt mit
MontiCores Java-Generatoren weiterverarbeiten.

Die Übersetzung abstrahiert von Werten zu Typen. Sie beschreibt die Struktur der Submodelle,
die konkreten Property-Werte fallen weg.

## Bauen und benutzen

Voraussetzungen: JDK 17+ und Maven. MontiCore wird aus dem SE-Nexus der RWTH geladen.
`.mvn/maven.config` legt das lokale Repository nach `./.m2`.

```bash
mvn
java -jar target/aas2cd-cli.jar -o out/Nameplate.cd --plantuml out/Nameplate.puml src/test/resources/t12-aasx-templates/nameplate-3-0-3.aasx
```

Ein nacktes `mvn` kompiliert, testet und baut `target/aas2cd-cli.jar`. Die Javadoc entsteht mit
`mvn javadoc:javadoc` unter `target/reports/apidocs/`.

### Eingabeformate

| Format | Endung | Einlesen |
|---|---|---|
| JSON | `.json` | direkt (Jackson) |
| XML | `.xml` | Eclipse AAS4J 1.0.5 (`XmlDeserializer`) |
| AASX | `.aasx` | Eclipse AAS4J 1.0.5 (`AASXDeserializer`), AAS-Teil als XML oder JSON; AAS4J wählt nach dem Content-Type des Teils (`text/xml`, `application/xml` bzw. `text/json`, `application/json`) |

XML und AASX werden ins AAS-Metamodell gelesen und mit AAS4J in die standardisierte JSON-Form
gebracht. Danach läuft dieselbe Übersetzung wie für JSON, deshalb ergibt dasselbe Modell in
jedem Format dasselbe Diagramm. Bei unbekannter Endung wird das Format am Inhalt erkannt:
`PK` bedeutet AASX, `<` XML und `{` JSON. Supplementary Files in AASX-Paketen (Bilder, PDFs)
werden ignoriert.

Mehrere Eingabedateien, auch in gemischten Formaten, ergeben **ein** Diagramm. Elemente mit
gleicher semanticId werden dabei zu einer Klasse zusammengeführt.

### Optionen

| Option | Wirkung |
|---|---|
| `-o, --output <file>` | Ausgabedatei für CD4Code (Standard: stdout) |
| `--plantuml <file>` | zusätzlich das Diagramm als PlantUML schreiben (siehe [PlantUML](#plantuml)) |
| `-n, --name <name>` | Name des Klassendiagramms (Standard: Name der ersten Eingabedatei) |
| `-p, --package <pkg>` | `package`-Deklaration |
| `--no-shells` | keine Klassen für die Verwaltungsschalen selbst |
| `--no-semantic-ids` | keine `<<semanticId="…">>`-Stereotype |
| `--no-merge` | Klassen nicht über die semanticId zusammenführen, sondern pro Fundstelle |
| `--no-concept-descriptions` | keine IEC-61360-Angaben (Einheit, Datentyp, Definition) |
| `--no-validate` | MontiCore-Validierung überspringen |

Hinweise zur Übersetzung (verlustbehaftete Stellen) stehen im Kopfkommentar des Diagramms und
auf stderr.

| Exit-Code | Bedeutung |
|---|---|
| 0 | Erfolg |
| 1 | erzeugtes Diagramm ist kein gültiges CD4Code |
| 2 | Aufruffehler (unbekannte Option, fehlender Optionswert, keine Eingabe) |
| 3 | Eingabedatei nicht lesbar (fehlt, unbekanntes Format, defekt) |

## Abbildung

| AAS-Element | CD4Code |
|---|---|
| Environment (eine oder mehrere Dateien) | `classdiagram` mit `import java.util.*; import java.lang.*;` |
| AssetAdministrationShell | `<<aas, assetKind="…">> class`, Assoziation `[*] Shell -> (submodel) Submodel [1]` |
| Submodel | `<<submodel>> class` |
| SubmodelElementCollection | `<<collection>> class` + `composition Parent -> (idShort) Child [m]` |
| Entity | `<<entity, entityType="…">> class`; `statements` werden Member; SelfManagedEntity erhält `String globalAssetId` |
| Capability | `<<capability>> class` + `composition Parent -> (idShort) Capability [m]`; damit sind Relationen auf Capabilities auflösbar |
| SubmodelElementList von SMC/Entity | eine Klasse für alle Listenelemente, `composition … [*]` bzw. `[1..*]`, `{ordered}` falls `orderRelevant` |
| SubmodelElementList von Property/MLP/File/Blob | Attribut `List<T>` |
| SubmodelElementList von Listen | Attribut `List<List<T>>` (beliebig tief) |
| Property | Attribut, Typ nach `valueType` (siehe unten) oder ein Enum (siehe [Wertelisten](#wertelisten--enums)) |
| MultiLanguageProperty | Attribut vom Datentyp `MultiLanguageText { Map<String, String> texts; }`, der das AAS-Konzept benennt |
| Range | zwei Attribute `<idShort>Min`, `<idShort>Max` (optional) |
| File, Blob | `<<file>>`/`<<blob>> String` |
| BasicEventElement | `<<event, direction="…", state="…", observed="…", messageTopic="…">> String` |
| ReferenceElement (ModelReference, auflösbar) | gerichtete Assoziation `[*] Owner -> (idShort) Ziel [m]` |
| ReferenceElement (extern / nicht auflösbar) | `<<reference>> String` |
| RelationshipElement, AnnotatedRelationshipElement | `association <idShort> [*] First -> (idShort) Second [*]`, falls beide Enden auf Klassen auflösbar sind, sonst Kommentar + Hinweis; Annotationen werden nicht übersetzt (Hinweis) |
| Operation | Methode der umgebenden Klasse (siehe [Operationen](#operationen)) |
| ConceptDescription | IEC-61360-Angaben an Attributen und Klassen (siehe [IEC 61360](#concept-descriptions-iec-61360)), Benennung von Listenelement-Klassen |

### Multiplizitäten

Die Multiplizität stammt aus dem IDTA-Qualifier `SMT/Cardinality` (`One`→`1`,
`ZeroToOne`→`0..1`, `ZeroToMany`→`*`, `OneToMany`→`1..*`). Ebenso gelten die älteren Typen
`Cardinality` und `Multiplicity` sowie die in Templates vorkommende Schreibweise
`SMT/SMT/Cardinality`. Ohne Qualifier gilt `1`. Bei Attributen wird `0..1` zu `Optional<T>` und
`*`/`1..*` zu `List<T>`.

### Zusammenführen

Klassen und Enums werden über ihre semanticId identifiziert, ohne semanticId über den Pfad. Sind
mehrere Vorkommen zu einer Klasse zusammengeführt (Listenelemente, gleiche Submodelle in
mehreren Dateien, rekursive Entities), ist das Ergebnis die Vereinigung aller Member. Ein Member,
das nicht in allen Vorkommen auftritt, wird optional. Ein Enum enthält die Vereinigung aller
Werte.

### Datentypen

| `valueType` | CD4Code |
|---|---|
| `xs:string`, `xs:anyURI`, `xs:time`, `xs:duration`, `xs:gYear`, … | `String` |
| `xs:boolean` | `boolean` |
| `xs:int`, `xs:short`, `xs:byte`, `xs:unsignedShort`, `xs:unsignedByte` | `int` |
| `xs:integer`, `xs:long`, `xs:unsignedInt`, `xs:unsignedLong`, `xs:*Integer` | `long` |
| `xs:double`, `xs:decimal` | `double` |
| `xs:float` | `float` |
| `xs:date`, `xs:dateTime` | `Date` |

Ist die Abbildung verlustbehaftet, steht der Originaltyp als `<<valueType="xs:…">>` am Attribut.

### Concept Descriptions (IEC 61360)

Die Data Specification IEC 61360 einer Concept Description (über die semanticId des Elements)
oder eine direkt im Element eingebettete Data Specification (hat Vorrang) liefert:

| IEC 61360 | CD4Code |
|---|---|
| `unit`, `unitId`, `dataType`, `valueFormat` | Stereotype am Attribut bzw. an der Methode, z. B. `<<unit="mm", dataType="REAL_MEASURE">>` |
| `definition` | Kommentar über dem Attribut, der Methode oder der Klasse. Bevorzugt wird Englisch, dann Deutsch, sonst die erste Sprache; umbrochen nach etwa 100 Zeichen. |
| `valueList` | Enum (siehe unten) |
| `idShort` der Concept Description | Name von Listenelement-Klassen |

`--no-concept-descriptions` schaltet die Stereotype und Definitionen ab.

### Wertelisten → Enums

Properties mit festen Werten werden zu Enums. Die Werte kommen aus der IEC-61360-`valueList`,
ersatzweise aus dem Qualifier `FormChoices` (z. B. `Full;OneDown;OneUp`). Boolean-Properties
bleiben `boolean`.

```
  // ArcheType: values of ArcheType (FormChoices)
  // ArcheType: FULL = "Full"
  // ArcheType: ONE_DOWN = "OneDown"
  // ArcheType: ONE_UP = "OneUp"
  enum ArcheType {
    FULL, ONE_DOWN, ONE_UP;
  }
```

Die Konstanten sind UPPER_SNAKE_CASE (`Very high` → `VERY_HIGH`, `5 axis` → `_5_AXIS`,
Kollisionen werden nummeriert). Weicht eine Konstante vom Originalwert ab, steht die Zuordnung als
Kommentar über dem Enum. Enums gelten auch für Listen von Properties und für Operationsparameter
mit derselben semanticId.

### Qualifier

| Qualifier | CD4Code |
|---|---|
| `SMT/Cardinality`, `Cardinality`, `Multiplicity` | Multiplizität |
| `FormChoices` | Enum |
| `SMT/AllowedValue`, `SMT/AllowedRange`, `SMT/RequiredLang`, `SMT/DefaultValue`, `SMT/InitialValue`, `SMT/EitherOr`, `SMT/AccessMode` | Stereotyp `allowedValue`, `allowedRange`, `requiredLang`, `defaultValue`, `initialValue`, `eitherOr`, `accessMode`; mehrere gleichen Typs werden mit `, ` verbunden |
| `SMT/ExampleValue`, `FormInfo`, `FormTitle`, `EditIdShort`, `PresetIdShort`, … | ignoriert: Beispiele und Editorhinweise beschreiben das Ausfüllen eines Templates, nicht den Typ |

### Operationen

| AAS | CD4Code |
|---|---|
| Operation `ReadSegments` | Methode `readSegments(…)` in der Klasse, die die Operation enthält |
| inputVariable / inoutputVariable | Parameter, Typ wie bei Attributen (Property nach `valueType` oder Enum, MLP als `MultiLanguageText`, File/Blob/ReferenceElement als `String`) |
| Parameter vom Typ Range | zwei Parameter `<idShort>Min`, `<idShort>Max` |
| Parameter vom Typ SMC/Entity | Klasse mit derselben semanticId. Gibt es keine, wird eine Collection- oder Entity-Klasse gleichen Namens wiederverwendet (mit Hinweis), sonst eine neue Klasse angelegt. |
| Parameter vom Typ SubmodelElementList | `List<T>` |
| `SMT/Cardinality` eines Parameters | `Optional<T>` bzw. `List<T>` |
| keine outputVariable | Rückgabetyp `void` |
| genau eine outputVariable (keine Range) | ihr Typ als Rückgabetyp |
| mehrere outputVariables, Range als Ausgabe oder inoutputVariables | Ergebnisklasse `<<operationResult>> class <Operation>Result` mit allen Ausgaben und inout-Variablen als Member |
| inoutputVariables | zusätzlich Stereotyp `<<inout="…">>` an der Methode |
| semanticId, IEC 61360 | Stereotype und Definitionskommentar an der Methode |

Kommt dieselbe Operation in zusammengeführten Vorkommen einer Klasse mit unterschiedlicher
Signatur vor, bleibt die erste erhalten. Die abweichende Signatur steht als Kommentar an der
Klasse und als Hinweis im Kopf des Diagramms.

### Namen

Klassen- und Enum-Namen kommen aus dem idShort (UpperCamel), Attribut-, Rollen-, Methoden- und
Parameternamen aus dem idShort (lowerCamel, z. B. `URIOfTheProduct` → `uriOfTheProduct`).
IDTA-Platzhalter (`{00}`, `__00__`) werden entfernt. Schlüsselwörter erhalten ein `_`,
Namenskonflikte eine Nummer oder das Präfix der Elternklasse. Elemente von Listen ohne idShort
werden benannt nach (1) der Concept Description ihrer semanticId, (2) der letzten Silbe der
semanticId, wenn sie ein Bezeichner ist (`urn:example:cd:Point` → `Point`), oder (3) dem
Singular des Listen-idShorts (`Markings` → `Marking`).

## PlantUML

`--plantuml <file>` schreibt das Diagramm zusätzlich als PlantUML. Die Datei lässt sich mit
PlantUML, einem IDE-Plugin oder auf plantuml.com zu SVG oder PNG rendern. Die PlantUML-Fassung
dient der Ansicht. Sie zeigt Klassen, Enums, Attribute, Methoden und Assoziationen mit
Multiplizitäten und Rollen. Stereotype mit Werten (semanticId, Einheiten, Qualifier),
Kommentare und Hinweise lässt sie weg. Maßgeblich bleibt der CD4Code-Text.

## Architektur

Packages: `de.wortmann.aas2cd` (Übersetzung) und `de.wortmann.aas2cd.model` (Zwischenmodell).

| Klasse | Aufgabe |
|---|---|
| `Aas2CdCli` | Kommandozeile: laden, übersetzen, prüfen, schreiben; Exit-Codes |
| `CliArguments` | parst die Kommandozeile über zwei Optionstabellen (Schalter, Optionen mit Wert) |
| `AasLoader` | liest JSON, XML und AASX (über AAS4J) in den JSON-Baum des Metamodells |
| `AasToCdTranslator` | öffentliche Schnittstelle; steuert die Phasen: Submodelle, Shells, Operationen, Referenzen/Relationen, Optionalität zusammengeführter Member |
| `TranslationContext` | Zustand eines Laufs (pro Aufruf neu) und gemeinsame Bausteine: Typidentität, Namen, Attribute, Kompositionen, Annotationen |
| `ElementTranslator` | Shells, Submodelle und Submodell-Elemente; eine Verteilertabelle ordnet jedem `modelType` einen Handler zu |
| `OperationTranslator` | Operationen → Methoden, Parameter, Ergebnisklassen |
| `EnumBuilder` | Wertelisten und `FormChoices` → Enums |
| `ConceptDescriptions` | Index der Concept Descriptions und ihrer IEC-61360-Angaben |
| `Qualifiers` | Auswertung der Template-Qualifier |
| `ValueTypes` | Tabelle der XSD-Werttypen |
| `Naming` | Bezeichnerregeln (Klassen, Member, Enum-Konstanten, Singular als Regeltabelle) |
| `AasJson` | Lesezugriffe auf den JSON-Baum (semanticId, Mehrsprachen-Texte, Referenzen) |
| `model.CdModel` | Zwischenmodell: Klassen, Enums, Attribute, Methoden, Assoziationen |
| `model.TypeKey` | Identität einer Klasse oder eines Enums (semanticId, Pfad, Shell, …) |
| `CdPrinter` | gibt das Zwischenmodell als CD4Code aus |
| `PlantUmlPrinter` | gibt das Zwischenmodell als PlantUML aus |
| `CdValidator` | prüft CD4Code mit MontiCore (Parser, Symboltabelle, CoCos) |

### Code-Qualität

`mvn pmd:pmd` misst zyklomatische, kognitive und NPath-Komplexität und sucht Code Smells nach
`config/pmd/ruleset.xml`; der Bericht liegt in `target/pmd.xml`. PMD 7 läuft mit einem JDK bis
Version 23 (die Klassendateien von JDK 25 kann es noch nicht lesen). `mvn javadoc:javadoc`
prüft mit Doclint, dass alle Klassen und Member, auch paketinterne, dokumentiert sind.

## Grenzen

- Ziel ist das Metamodell V3.0. Dateien für V3.1 werden gelesen, solange sie keine
  V3.1-spezifischen Konstrukte enthalten (getestet am Digital Nameplate, T13).
- ReferenceElements als Operationsparameter werden zu `String` und nicht zu Assoziationen
  aufgelöst.
- Werte (Instanzdaten) fallen weg. Eine Übersetzung in Objektdiagramme (OD4A) wäre die
  natürliche Ergänzung.
- Relationen in Templates zeigen meist auf Platzhalter
  (`…/SMT/General/IntentionallyEmpty`). Sie bleiben deshalb Kommentare.
- Annotationen von AnnotatedRelationshipElements werden nicht übersetzt (Hinweis).
- `SMT/AllowedValue` ist laut IDTA ein regulärer Ausdruck und bleibt deshalb ein Stereotyp, auch
  wenn er wie eine Aufzählung aussieht (`good | bad`).

## Tests

`mvn test` führt 26 Testfälle aus (T1 bis T26, 37 Testläufe). Getestet wird mit
IDTA-Submodel-Templates als JSON, XML und AASX (Digital Nameplate 3.0.3 und 4.0, Contact
Information 1.0.4, Hierarchical Structures/BoM 1.1.2, Time Series Data 1.1.3 mit Operationen)
und mit selbst erstellten Modellen für die übrigen Regeln. Alle Ergebnisse werden mit MontiCore
validiert und gezielt auf die Abbildungsregeln geprüft. XML und AASX werden zusätzlich gegen die
JSON-Übersetzung verglichen.

Jeder Testfall hat unter `src/test/resources/tNN-…/` einen eigenen Ordner mit seinen
Eingabedateien und einer README. Die Übersicht steht in
[src/test/resources/README.md](src/test/resources/README.md).

## Lizenz

MIT, siehe [LICENSE](LICENSE).
