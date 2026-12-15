# aas2cd: Verwaltungsschale → UML/P-Klassendiagramm

Übersetzt Modelle der Verwaltungsschale (Asset Administration Shell, AAS V3.0 und V3.1) aus JSON, XML
oder AASX-Paketen in UML/P-Klassendiagramme (CD4Code, MontiCore). Jedes erzeugte Diagramm wird
mit der MontiCore-CD4Code-Infrastruktur (Parser, Symboltabelle, Default-CoCos) geprüft.

CD4Code ist die Obermenge von CD4Analysis, die zusätzlich Methoden kennt. Operationen der
Verwaltungsschale werden so zu echten Methodensignaturen, und das Ergebnis lässt sich direkt mit
MontiCores Java-Generatoren weiterverarbeiten.

Die Übersetzung abstrahiert von Werten zu Typen. Sie beschreibt die Struktur der Submodelle,
die konkreten Property-Werte fallen weg.

## Handbuch

[docs/handbuch/index.html](docs/handbuch/index.html) erklärt die Funktionsweise, zeigt die Übersetzung
an einem kleinen (Fräsmaschine) und einem umfangreichen Beispiel (Digital Nameplate 4.0) und
beschreibt für jedes wichtige Metamodell-Element schematisch, wie es übersetzt wird, jeweils mit
Klassen- und Objektdiagramm als Text und Grafik. Die Datei ist eigenständig und offline lesbar. Alle
Ausgaben darin sind echte Ergebnisse von aas2cd; nach Änderungen am Werkzeug neu erzeugen mit:

```bash
mvn package
python3 docs/handbuch/make_examples.py   # nur nach Änderung der Beispiele für Kapitel 3
python3 docs/handbuch/build.py
```

Jedes Release baut das Handbuch mit seinem eigenen Jar neu und hängt es als
`aas2cd-<version>-handbuch.html` an (siehe [Releases](#releases)). Die Web-App
[aas2cd-web](https://github.com/awortmann/aas2cd-web) veröffentlicht das Handbuch ihrer
aas2cd-Version unter <https://awortmann.github.io/aas2cd-web/handbuch/>.

## Bauen und benutzen

**Ohne eigenen Build:** Das ausführbare Jar jeder Version liegt unter
[Releases](https://github.com/awortmann/aas2cd/releases), samt SHA-256-Prüfsumme. Es braucht
Java 21 oder neuer:

```bash
java -jar aas2cd-0.6.0.jar --version
```

**Selbst bauen:** Voraussetzungen: JDK 21+ (MontiCore 7.9 ist für Java 21 kompiliert) und Maven. MontiCore wird
aus dem SE-Nexus der RWTH geladen.
`.mvn/maven.config` legt das lokale Repository nach `./.m2/repository`.

```bash
mvn
java -jar target/aas2cd-cli.jar -o out/Nameplate.cd --svg out/Nameplate.svg --plantuml-detail src/test/resources/t12-aasx-templates/nameplate-3-0-3.aasx
```

Ein nacktes `mvn` kompiliert, testet und baut `target/aas2cd-cli.jar`. Die Javadoc entsteht mit
`mvn javadoc:javadoc` unter `target/reports/apidocs/`.

### Eingabeformate

| Format | Endung | Einlesen |
|---|---|---|
| JSON | `.json` | direkt (Jackson) |
| XML | `.xml` | Eclipse AAS4J 3.0.2 (`XmlDeserializer`) |
| AASX | `.aasx` | Eclipse AAS4J 3.0.2 (`AASXDeserializer`) findet den AAS-Teil; einen XML-Teil liest AAS4J, einen JSON-Teil liest aas2cd direkt wie eine JSON-Datei |

XML wird ins AAS-Metamodell gelesen und mit AAS4J in die standardisierte JSON-Form gebracht. Danach läuft dieselbe Übersetzung wie für JSON, deshalb ergibt dasselbe Modell in
jedem Format dasselbe Diagramm. Bei unbekannter Endung wird das Format am Inhalt erkannt:
`PK` bedeutet AASX, `<` XML und `{` JSON. Supplementary Files in AASX-Paketen (Bilder, PDFs)
werden ignoriert.

**Schutz vor Zip-Bomben:** AAS4J öffnet AASX-Pakete mit Apache POI, das jeden Teil beim
Entpacken prüft. POI lehnt einen Teil ab, der stärker als 1:100 komprimiert ist (Verhältnis
0,01). Gewöhnliche AASX-Pakete überschreiten das, etwa das IDTA-Beispiel zu Digital Nameplate
4.0, dessen CE-Logo von 27 KB auf 3 MB wächst (0,009). aas2cd setzt die Grenze deshalb auf
1:1000 (0,001) und begrenzt dafür jeden entpackten Teil auf 256 MiB (POI: 4 GiB). Eine Datei aus
Nullen (etwa 0,00097) bleibt abgelehnt. Die Grenzen gelten für den ganzen Prozess, sobald
`AasLoader` geladen ist, also auch in Programmen, die aas2cd einbinden. Getestet in T45.

### Metamodell V3.0 und V3.1

aas2cd liest Dateien nach dem Metamodell V3.0 und V3.1, im XML mit dem Namespace
`https://admin-shell.io/aas/3/0` oder `https://admin-shell.io/aas/3/1`. Für die Übersetzung
relevante Neuerungen von V3.1:

| V3.1 | Übersetzung |
|---|---|
| `assetKind` `Role` | Stereotyp `assetKind="Role"` an der Klasse der Verwaltungsschale |
| `entityType` optional | ohne Angabe kein Stereotyp `entityType`; `globalAssetId` wird Attribut, wenn die Entity eine angibt |
| `contentType` bei File und Blob optional | ohne Angabe fehlt `contentType` im Stereotyp |
| `first` und `second` einer Relation optional | Kommentar und Hinweis „relationship without first and second (optional since metamodel V3.1)“ |
| idShort von Listenelementen erlaubt | im Objektdiagramm Name des Objekts (`axis1` statt `axis`); die Klasse bleibt der gemeinsame Typ der Listenelemente |
| idShort mit Bindestrich | wie andere Sonderzeichen entfernt, aus `Robot-Arm` wird `RobotArm` |

`DateTimeUtc` (z. B. `lastUpdate` eines Events) und längere Identifier ändern an der Übersetzung
nichts. Getestet in T13 und T44.

Dateien für das Metamodell **V1.0 oder V2.0** liest aas2cd nicht. Sie werden mit einer Meldung
und Exit-Code 3 abgewiesen, zum Beispiel
`error: machine.json: metamodel V2.0 or older is not supported; aas2cd reads V3.0 and V3.1
(convert the file, e.g. with the AASX Package Explorer)`. Erkannt werden sie am XML-Namespace
`http://www.admin-shell.io/aas/1/0` bzw. `…/2/0` und in JSON an einem Abschnitt `assets`, an
`identification` statt `id` oder an `modelType` als Objekt (`{"name": "Submodel"}`). Getestet in
T46.

Mehrere Eingabedateien, auch in gemischten Formaten, ergeben **ein** Diagramm. Elemente mit
gleicher semanticId werden dabei zu einer Klasse zusammengeführt.

### Optionen

| Option | Wirkung |
|---|---|
| `-o, --output <file>` | Ausgabedatei für CD4Code (Standard: stdout) |
| `--plantuml <file>` | zusätzlich das Diagramm als PlantUML schreiben (siehe [PlantUML, SVG und PDF](#plantuml-svg-und-pdf)) |
| `--svg <file>` | zusätzlich das Diagramm als SVG rendern |
| `--pdf <file>` | zusätzlich das Diagramm als PDF rendern |
| `--plantuml-style <s>` | Stil von PlantUML, SVG und PDF: `classic` (Standard) oder `uml` (schwarz-weiß, Member in CD4Code-Schreibweise, siehe [PlantUML, SVG und PDF](#plantuml-svg-und-pdf)) |
| `--plantuml-detail` | PlantUML, SVG und PDF mit Einheiten, kurzen Stereotyp-Werten, Notizen und Übersetzungshinweisen |
| `-n, --name <name>` | Name des Klassendiagramms (Standard: Name der ersten Eingabedatei) |
| `-p, --package <pkg>` | `package`-Deklaration |
| `--no-shells` | keine Klassen für die Verwaltungsschalen selbst |
| `--no-semantic-ids` | keine `<<semanticId="…">>`-Stereotype |
| `--no-merge` | Klassen nicht über die semanticId zusammenführen, sondern pro Fundstelle |
| `--merge-instances` | Instanz-Submodelle in die Klasse ihres Templates zusammenführen, statt sie gegen das Template zu prüfen (siehe [Templates und Instanzen](#templates-und-instanzen)) |
| `--no-documentation` | keine Dokumentation: weder Beschreibungen und Definitionen als Kommentar noch displayName- und IEC-61360-Stereotype (früherer Name `--no-concept-descriptions` gilt weiter) |
| `--od <file>` | Objektdiagramm mit den Instanzwerten nach `<file>` schreiben (Standard: neben `-o`, siehe [Objektdiagramme](#objektdiagramme)) |
| `--no-od` | nie ein Objektdiagramm schreiben, auch nicht als PlantUML, SVG oder PDF |
| `--od-plantuml <file>` | Objektdiagramm zusätzlich als PlantUML schreiben |
| `--od-svg <file>` | Objektdiagramm zusätzlich als SVG rendern |
| `--od-pdf <file>` | Objektdiagramm zusätzlich als PDF rendern |
| `--no-validate` | MontiCore-Validierung überspringen |
| `--no-input-check` | die Eingabedateien nicht gegen das Metamodell prüfen (siehe [Prüfung der Eingabe](#prüfung-der-eingabe)) |
| `--strict` | bei Fehlern in einer Eingabedatei nichts übersetzen und mit Exit-Code 4 enden |
| `-V, --version` | Version ausgeben (z. B. `aas2cd 0.6.0`) |
| `-h, --help` | Hilfe ausgeben |

Hinweise zur Übersetzung (verlustbehaftete Stellen) stehen im Kopfkommentar des Diagramms und
auf stderr.

| Exit-Code | Bedeutung |
|---|---|
| 0 | Erfolg |
| 1 | erzeugtes Klassen- oder Objektdiagramm ist kein gültiges CD4Code bzw. OD4Development |
| 2 | Aufruffehler (unbekannte Option, fehlender Optionswert, keine Eingabe) |
| 3 | Eingabedatei nicht lesbar (fehlt, unbekanntes Format, defekt, Metamodell V1.0 oder V2.0) |
| 4 | nur mit `--strict`: eine Eingabedatei verletzt das Metamodell |

### Prüfung der Eingabe

Bevor aas2cd übersetzt, prüft es jede Eingabedatei gegen das AAS-Metamodell und meldet Probleme
mit Zeile und Spalte. Übersetzt wird trotzdem, denn viele Werkzeuge schreiben kleine Abweichungen,
die die Übersetzung nicht stören. Mit `--strict` endet aas2cd bei Fehlern mit Exit-Code 4 und
schreibt nichts; `--no-input-check` schaltet die Prüfung ab.

```
error: fehler.json:13:11: Machine data/Speed (value): value "abc" is not a valid xs:int [value-type]
error: fehler.json:56:11: Machine data/Travel (min): min 500 is greater than max 10 [range-order]
warning: fehler.json:112:11: Machine data/Spare (value): empty list value; the metamodel requires at least one item or no value [empty-list]
```

Jede Meldung nennt Schwere, Ort (`Datei:Zeile:Spalte`), den Pfad des Elements aus den idShorts
(Listenelemente ohne idShort als `[i]`, die betroffene Eigenschaft in Klammern), den Befund und in
eckigen Klammern die Regel:

| Regel | Schwere | Prüfung |
|---|---|---|
| `syntax` | Fehler | JSON oder XML ist nicht lesbar (Exit-Code 3) |
| `schema` | Fehler | JSON-Schema des Metamodells (IDTA-01001-3-1): Pflichteigenschaften, Aufzählungen wie `valueType` und `modelType`, Typen |
| `empty-list` | Warnung | leere Liste, z. B. `"value": []`; das Schema verbietet sie, viele Werkzeuge schreiben sie aber. Ausnahme: eine Referenz ohne Schlüssel (`"keys": []`) verweist auf nichts und ist ein Fehler der Regel `schema` |
| `empty-text` | Warnung | leerer Text einer Sprache, z. B. `{"language": "de", "text": ""}` in einer MultiLanguageProperty, `description` oder `displayName`; das Schema verbietet ihn, viele Werkzeuge schreiben ihn aber. Andere leere Zeichenketten (z. B. der Wert eines Keys) sind Fehler der Regel `schema` mit der Meldung `empty <Eigenschaft>; the metamodel requires at least one character` |
| `AASd-002` | Fehler | idShort beginnt mit einem Buchstaben, enthält nur Buchstaben, Ziffern, `_` und `-` und endet nicht auf `-` |
| `AASd-022` | Fehler | idShort ist unter Geschwistern eindeutig |
| `unique-id` | Fehler | id von Shells, Submodellen und Concept Descriptions ist eindeutig |
| `AASd-108` | Fehler | Listenelemente haben den Typ aus `typeValueListElement` |
| `AASd-109` | Fehler | Listen von Properties und Ranges geben `valueTypeListElement` an, ihre Elemente haben diesen `valueType` |
| `value-type` | Fehler | Wert einer Property oder Grenze einer Range passt zum `valueType`: Booleans, Ganzzahlen samt Wertebereich (`xs:byte` bis `xs:unsignedLong`), Dezimal- und Gleitkommazahlen, Datum und Zeitpunkt (auch ob es den Tag gibt) |
| `range-order` | Fehler | `min` einer Range ist nicht größer als `max` |
| `AASd-121` | Fehler | der erste Schlüssel einer Referenz ist global identifizierbar (`GlobalReference`, Shell, Submodel, Concept Description, `Identifiable`) |
| `AASd-122` | Fehler | eine externe Referenz beginnt mit `GlobalReference` |
| `AASd-123` | Fehler | eine Modellreferenz beginnt mit Shell, Submodel, Concept Description oder `Identifiable` |
| `AASd-124` | Fehler | eine externe Referenz endet mit `GlobalReference` oder `FragmentReference` |
| `AASd-125` | Fehler | in einer Modellreferenz stehen nach dem ersten Schlüssel nur Submodell-Elemente oder `FragmentReference` |
| `AASd-126` | Fehler | `FragmentReference` ist nur als letzter Schlüssel einer Modellreferenz erlaubt |
| `AASd-127` | Fehler | `FragmentReference` folgt auf `File` oder `Blob` |
| `AASd-128` | Fehler | nach `SubmodelElementList` steht der Index des Elements (nicht-negative ganze Zahl) |
| `AASd-133` | Fehler | die `externalSubjectId` einer Specific Asset Id ist eine `ExternalReference` |
| `cardinality` | Warnung | Kardinalitäts-Qualifier mit einem anderen Wert als `One`, `ZeroToOne`, `ZeroToMany`, `OneToMany`; aas2cd nimmt dann `One` an |

Zeile und Spalte gibt es für JSON und XML, auch für Syntaxfehler. XML liest AAS4J in den JSON-Baum
ein; die Positionen ermittelt aas2cd, indem es die XML-Elemente parallel zu diesem Baum durchläuft.
AASX-Pakete sind binär, dort steht nur der Elementpfad (bei Syntaxfehlern die Position im Teil des
Pakets in der Meldung).

Das Schema stammt aus AAS4J (`aas.json`). Es wählt den Typ eines Submodel-Elements mit `oneOf`
über alle Typen; ein einziger Fehler ergäbe so eine Meldung je Typ. aas2cd schreibt diese Auswahl
beim Laden so um, dass jedes Element nur gegen den Typ geprüft wird, den sein `modelType` nennt.
Das Muster für idShorts verlangt im Schema zwei Zeichen; aas2cd prüft stattdessen AASd-002 selbst,
damit ein idShort aus einem Buchstaben gültig bleibt.

Referenzen findet aas2cd überall im Baum: semanticIds, Werte von ReferenceElements, Enden von
Relationen, die Submodelle einer Shell, `derivedFrom`, `isCaseOf`, `referredSemanticId` und
weitere. Die Regeln AASd-121 bis -128 folgen den formalen Invarianten von
[aas-core-meta](https://github.com/aas-core-works/aas-core-meta) zu V3.1. Für den ersten
Schlüssel meldet aas2cd höchstens einen der Befunde AASd-121, -122 und -123, da AASd-121 die
beiden anderen einschließt. Schlüssel mit unbekanntem Typ meldet schon das Schema; die
Referenzregeln übergehen sie. Ob das Ziel einer Modellreferenz in der Eingabe vorkommt, prüft
aas2cd nicht: es darf auf einem anderen Server liegen.

Andere Programme rufen die Prüfung über `InputChecker.check(fileName, content, environment)` nach
`AasLoader.load` auf; das Ergebnis ist eine Liste von `InputFinding` mit Schwere, Regel, Datei,
JSON-Pointer, Elementpfad, Zeile, Spalte und Meldung. `InputChecker.ofLoadError(fileName, e)` macht
aus einem Ladefehler einen Befund mit Position.

## Abbildung

| AAS-Element | CD4Code |
|---|---|
| Environment (eine oder mehrere Dateien) | `classdiagram` mit `import java.util.*; import java.lang.*;` |
| AssetAdministrationShell | `<<aas, assetKind="…", assetType="…">> class`, Assoziation `[*] Shell -> (idShort) Submodel [1]`; aus den Asset-Informationen, soweit angegeben, die Attribute `String globalAssetId`, `Map<String, String> specificAssetIds` (Name → Wert) und `<<file, contentType="…">> String defaultThumbnail` |
| Submodel | `<<submodel>> class` |
| SubmodelElementCollection | `<<collection>> class` + `composition Parent -> (idShort) Child [m]` |
| Entity | `<<entity, entityType="…">> class` (bei zusammengeführten Entities mit verschiedenem `entityType` der erste, mit Hinweis); `statements` werden Member; SelfManagedEntity erhält `String globalAssetId`; jede Entity, die specificAssetIds angibt, `Map<String, String> specificAssetIds` |
| Capability | `<<capability>> class` + `composition Parent -> (idShort) Capability [m]`; damit sind Relationen auf Capabilities auflösbar |
| SubmodelElementList von SMC/Entity | eine Klasse für alle Listenelemente, `composition … [1..*]`, wenn die Liste Pflicht ist und Elemente hat, sonst `[*]` (ebenso, wenn der Kardinalitäts-Qualifier eines Listenelements 0 erlaubt); `{ordered}` falls `orderRelevant` |
| SubmodelElementList von Property/MLP/File/Blob | Attribut `List<T>` |
| SubmodelElementList von Ranges | zwei Attribute `List<T> <idShort>Min` und `List<T> <idShort>Max` |
| SubmodelElementList von ReferenceElements oder Relationen | jedes Element wie ein einzelnes Element, mit nummerierten Rollen (`refs`, `refs2`, …) |
| SubmodelElementList von Listen | Attribut `List<List<T>>` (beliebig tief) |
| Property | Attribut, Typ nach `valueType` (siehe unten) oder ein Enum (siehe [Wertelisten](#wertelisten--enums)) |
| MultiLanguageProperty | Attribut vom Datentyp `MultiLanguageText { Map<String, String> texts; }`, der das AAS-Konzept benennt |
| Range | zwei Attribute `<idShort>Min`, `<idShort>Max` (optional) |
| File, Blob | `<<file>>`/`<<blob>> String`, mit `contentType="…"`, falls angegeben (bei zusammengeführten Elementen der erste) |
| `valueId` einer Property oder MultiLanguageProperty | in Templates Stereotyp `valueId="…"` am Attribut; Instanzwerte siehe [Objektdiagramme](#objektdiagramme) |
| `supplementalSemanticIds` | Stereotyp `supplementalSemanticIds="…, …"` neben `semanticId`; beim Zusammenführen zählt nur die semanticId |
| BasicEventElement | Klasse `<<event, direction="…", state="…", observed="…", messageTopic="…">>` mit Komposition vom Besitzer; Attribute für den Zustand zur Laufzeit: `observed`, `direction` (Enum `EventDirection`), `state` (Enum `EventState`), optional `messageTopic`, `lastUpdate` (`Date`), `minInterval`, `maxInterval` |
| ReferenceElement (ModelReference, auflösbar) | gerichtete Assoziation `[*] Owner -> (idShort) Ziel [m]` |
| ReferenceElement (extern / nicht auflösbar) | `<<reference>> String` |
| RelationshipElement, AnnotatedRelationshipElement | `association <idShort> [*] First -> (idShort) Second [*]`, falls beide Enden auf Klassen auflösbar sind; ein im Diagramm schon vergebener Name wird mit der Quellklasse qualifiziert (`entryNodeHasPart`). Enden mit dem Platzhalter `…/SMT/General/IntentionallyEmpty` in einer Entity werden abgeleitet (erstes Ende die Entity, zweites ihre einzige Kind-Entity-Klasse, sonst die Entity selbst) und mit `<<derivedEnds>>` markiert; sonst Kommentar + Hinweis. Annotationen werden nicht übersetzt (Hinweis) |
| Operation | Methode der umgebenden Klasse (siehe [Operationen](#operationen)) |
| `description`, `displayName` aller Elemente | Kommentar bzw. Stereotyp `displayName` (siehe [Dokumentation](#dokumentation-description-displayname-iec-61360)) |
| ConceptDescription | IEC-61360-Angaben an Attributen und Klassen (siehe [Dokumentation](#dokumentation-description-displayname-iec-61360)), Benennung von Listenelement-Klassen |

### Multiplizitäten

Die Multiplizität stammt aus dem IDTA-Qualifier `SMT/Cardinality` (`One`→`1`,
`ZeroToOne`→`0..1`, `ZeroToMany`→`*`, `OneToMany`→`1..*`). Ebenso gelten die älteren Typen
`Cardinality` und `Multiplicity` sowie die in Templates vorkommende Schreibweise
`SMT/SMT/Cardinality`. Ohne Qualifier gilt `1`. Ausnahme: In einem Instanz-Submodel, das seinen
Typ selbst bestimmt (`kind = Instance` oder ohne `kind`, kein Template mit seiner semanticId),
gilt für ein Element ohne Wert `0..1`, denn `value` ist im Metamodell optional. Ohne Wert heißt:
bei Property, File und Blob fehlt `value` oder ist der leere String, bei MultiLanguageProperty
fehlt `value` oder ist eine leere Liste, bei Range fehlen `min` und `max`, bei ReferenceElement
fehlt `value`. Collections, Listen und Entities sind Struktur und nicht betroffen, ebenso
Templates, Instanzen mit Template und die Variablen von Operationen. Bei Attributen wird `0..1`
zu `Optional<T>` und `*`/`1..*` zu `List<T>`.

### Zusammenführen

Klassen und Enums werden über ihre semanticId identifiziert, ohne semanticId Submodelle über ihre `id` und alle anderen über den Pfad. Sind
mehrere Vorkommen zu einer Klasse zusammengeführt (Listenelemente, gleiche Submodelle in
mehreren Dateien, rekursive Entities), ist das Ergebnis die Vereinigung aller Member. Ein Member,
das nicht in allen Vorkommen auftritt oder in einem Vorkommen keinen Wert hat, wird optional. Ein Enum enthält die Vereinigung aller
Werte.

### Templates und Instanzen

Submodel-Templates (`kind = Template`) bestimmen den Typ. Ein Instanz-Submodel (`kind =
Instance` oder ohne `kind`) mit der semanticId eines Templates verändert die Klasse nicht,
sondern wird gegen das Template geprüft. Abweichungen erscheinen als Hinweis:

| Abweichung | Hinweis |
|---|---|
| Pflichtelement fehlt (auch in Collections und Listenelementen) | `Instance <id>: AddressInformation/PostalCode is missing (cardinality 1)` |
| Element gibt es im Template nicht | `Instance <id>: RatedVoltage is not part of the template` |
| anderer Elementtyp | `Instance <id>: SerialNumber is a MultiLanguageProperty, the template has a Property` |
| zu häufig | `Instance <id>: HardwareVersion occurs 2 times (cardinality 0..1)` |

Instanz-Elemente werden über die semanticId zugeordnet, erst dann über den idShort; so werden
umbenannte Elemente (`EditIdShort`) erkannt. Shells, die auf eine geprüfte Instanz verweisen,
zeigen auf die Klasse des Templates. Instanzen ohne Template bestimmen den Typ wie bisher selbst.
Mit `--merge-instances` werden Instanzen wie früher in die Template-Klasse zusammengeführt; eine
unvollständige Instanz macht dann z. B. ein Pflichtelement optional. Die Prüfung greift nur bei
Identifikation über die semanticId (nicht mit `--no-merge`).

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
Passt ein Instanzwert nicht in den Zieltyp, etwa ein `xs:unsignedLong` über `long` oder ein
Überlauf von `double`, bleibt er im Objektdiagramm Zeichenkette, und ein Hinweis nennt ihn.

### Dokumentation (description, displayName, IEC 61360)

Jedes Element kann eine eigene Beschreibung (`description`) und einen lesbaren Namen
(`displayName`) tragen. Dazu kommt die Data Specification IEC 61360 seiner Concept Description
(über die semanticId) oder eine direkt im Element eingebettete Data Specification (hat Vorrang).

| Quelle | CD4Code |
|---|---|
| `description` des Elements | Kommentar über der Klasse, dem Attribut oder der Methode |
| `definition` (IEC 61360) | Kommentar darunter, mit `Definition:` markiert, wenn es auch eine description gibt; entfällt, wenn sie der description gleicht (bis auf Groß-/Kleinschreibung und Schlusspunkt) |
| `displayName` des Elements | Stereotyp `displayName="…"` in der bevorzugten Sprache, jede weitere Sprache als `displayName_<sprache>`, z. B. `displayName_de`, `displayName_en_us` |
| `unit`, `unitId`, `dataType`, `valueFormat`, `preferredName`, `shortName`, `symbol`, `levelType` (IEC 61360) | Stereotype am Attribut bzw. an der Methode, z. B. `<<unit="mm", dataType="REAL_MEASURE", preferredName="Shank diameter", symbol="d", levelType="min,max">>`; Namen in der bevorzugten Sprache (Englisch, Deutsch, erste), `levelType` als die gesetzten Stufen in der Reihenfolge min, nom, typ, max |
| `valueList` (IEC 61360) | Enum (siehe unten) |
| `idShort` der Concept Description | Name von Listenelement-Klassen |

Bevorzugt wird Englisch, dann Deutsch, sonst die erste Sprache. Texte werden nach etwa 100
Zeichen umbrochen. Werden Elemente zu einem Typ zusammengeführt, gilt die Dokumentation des
ersten Vorkommens, das eine hat.

```
  // Machine: A machine tool.
  <<submodel, displayName="Machine", displayName_de="Maschine">> class Machine {
    // Torque used for roughing.
    // Definition: Maximum torque of the spindle.
    <<semanticId="urn:example:cd:Torque", preferredName="Torque">> double torque;
```

`--no-documentation` schaltet Kommentare, displayName- und IEC-61360-Stereotype ab.

### Wertelisten → Enums

Properties mit festen Werten werden zu Enums. Die Werte kommen aus der IEC-61360-`valueList`,
ersatzweise aus dem Qualifier `FormChoices` (z. B. `Full;OneDown;OneUp`), sonst aus einem
`SMT/AllowedValue`, dessen regulärer Ausdruck nur Alternativen aufzählt (`good|bad`,
`^(good|bad)$`). Boolean-Properties bleiben `boolean`.

```
  // ArcheType: values of ArcheType (FormChoices)
  // ArcheType: FULL = "Full"
  // ArcheType: ONE_DOWN = "OneDown"
  // ArcheType: ONE_UP = "OneUp"
  enum ArcheType {
    FULL, ONE_DOWN, ONE_UP;
  }
```

Die Konstanten sind UPPER_SNAKE_CASE (`Very high` → `VERY_HIGH`, `5 axis` → `_5_AXIS`, ein leerer
Wert wird `EMPTY`, Kollisionen werden mit `_2`, `_3`, … nummeriert). Weicht eine Konstante vom Originalwert ab, steht die Zuordnung als
Kommentar über dem Enum. Enums gelten auch für Listen von Properties und für Operationsparameter
mit derselben semanticId.

### Qualifier

| Qualifier | CD4Code |
|---|---|
| `SMT/Cardinality`, `Cardinality`, `Multiplicity` | Multiplizität |
| `FormChoices` | Enum |
| `SMT/AllowedValue` aus reinen Alternativen (`^(good\|bad)$`) | Enum, zusätzlich der Stereotyp `allowedValue` |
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
IDTA-Platzhalter (`{00}`, `__00__`) werden entfernt. Weil CD4Code Typnamen mit Groß- und
Membernamen mit Kleinbuchstaben verlangt, entfallen führende Unterstriche, und ein Name, der mit
einer Ziffer beginnt, erhält das Präfix `N` bzw. `n` (`221-412` → Klasse `N221_412`, Rolle
`n221_412`). Schlüsselwörter erhalten ein `_`,
Namenskonflikte eine Nummer oder das Präfix der Elternklasse. Elemente von Listen ohne idShort
werden benannt nach (1) der Concept Description ihrer semanticId, (2) der letzten Silbe der
semanticId, wenn sie ein Bezeichner ist (`urn:example:cd:Point` → `Point`), oder (3) dem
Singular des Listen-idShorts (`Markings` → `Marking`).

## Objektdiagramme

Enthält die Eingabe Instanzwerte, schreibt aas2cd neben das Klassendiagramm ein
UML/P-Objektdiagramm in der MontiCore-Sprache OD4Development (Artefakt `de.monticore.lang:od`). Als
Instanzwert zählt jeder Wert in einem Submodel mit `kind = Instance` (oder ohne `kind`);
Beispielwerte in Templates zählen nicht. Mit `-o out/Nameplate.cd` entstehen:

| Datei | Inhalt |
|---|---|
| `out/Nameplate.cd` | Klassendiagramm (CD4Code) |
| `out/Nameplate.od` | Objektdiagramm mit allen Instanzen der Eingabe |
| `out/<Diagrammname>.cdsym` | Symboltabelle des Klassendiagramms, die das Objektdiagramm per `import <Diagrammname>.*;` einbindet |

`--od <file>` wählt einen anderen Ort (die Symboldatei landet daneben), `--no-od` schaltet das
Objektdiagramm ab. Steht das Klassendiagramm auf stdout, gibt es nur einen Hinweis.

```
package instances;

import Nameplate.*;

objectdiagram NameplateInstances {

  nameplate:Nameplate {
    serialNumber = "12345678";
    manufacturerName = :MultiLanguageText {
      texts = ["en" -> "Muster AG"];
    };
  };

  addressInformation:AddressInformation {
    postalCode = "10719";
  };

  digitalNameplateAAS:DigitalNameplateAAS {};

  composition nameplate -> (addressInformation) addressInformation;
  link digitalNameplateAAS -> (nameplate) nameplate;
}
```

| AAS | Objektdiagramm |
|---|---|
| Instanz-Submodel, Collection, Entity, Capability, Listenelement | Objekt der zugehörigen Klasse, Komposition vom Besitzer |
| Shell, die auf ein Instanz-Submodel verweist | Objekt mit Link zum Submodel-Objekt |
| Property | Attributwert in der Schreibweise des Attributtyps: Zahlen (ohne Exponent, z. B. `2.5e1` → `25`), `true`/`false` (auch `1`/`0`), Enum-Werte als `Priority.VERY_HIGH`, sonst Zeichenkette |
| MultiLanguageProperty | anonymes Objekt `:MultiLanguageText { texts = ["en" -> "…"]; }` |
| Range | Werte von `<idShort>Min` und `<idShort>Max` |
| SubmodelElementList von Ranges | Listen `<idShort>Min = [0, 20]` und `<idShort>Max = [10, 30]` aus den Grenzen der Elemente; fehlt einem Element eine Grenze, meldet ein Hinweis, dass die Positionen nicht mehr übereinstimmen |
| File | Pfad als Zeichenkette; Blob als `...` (Inhalt weggelassen) |
| `valueId` einer Property oder MultiLanguageProperty | Kommentar am Objekt: `// valueId of material: 0173-1#07-…` |
| Asset-Informationen der Shell, specificAssetIds einer Entity | `globalAssetId = "…"`, `specificAssetIds = ["serialNumber" -> "P-1"]`, `defaultThumbnail = "/aasx/…"` |
| SubmodelElementList von Werten | Liste `["a", "b"]` |
| Liste von Listen | verschachtelte Liste `[ [1.0, 2.5], [] ]`, Werte im innersten Typ; Collections darin werden benannte Objekte `polygons_0_1:Point { … }` im Listenwert |
| BasicEventElement | Objekt der Event-Klasse mit Komposition vom Besitzer: `observed`, `direction = EventDirection.OUTPUT`, `state`, `messageTopic`, `lastUpdate`, Intervalle |
| Operation mit Variablenwerten | Kommentar am Objekt des Besitzers: `// startProgram(program = "P1", counter = 3) : accepted = true, counter = 3` (inoutput-Variablen auf beiden Seiten) |
| auflösbares ReferenceElement, RelationshipElement | Link mit der Rolle der Assoziation |
| Liste von ReferenceElements | je Element ein Link (auflösbar) oder ein Wert der Liste `<<reference>> List<String>` (sonst); Elemente ohne Wert entfallen |
| Liste von RelationshipElements | je Element ein Link |

Elemente werden Attributen und Rollen über den Namen zugeordnet, ersatzweise über die semanticId
(so werden in Instanzen umbenannte Template-Elemente gefunden).

**Normalisierung der Werte:**

- Zahlen werden in die Schreibweise der MontiCore-Literale gebracht: ohne Exponent und ohne
  führendes `+` (`+7` → `7`, `1.5E2` → `150`). Boolesche Werte `1` und `0` werden `true` und
  `false`.
- Mehrsprachige Texte: Die Sprache wird klein geschrieben (`de-DE` → `de-de`), Leerraum wird zu
  einem Leerzeichen zusammengefasst, leere Texte entfallen, bei mehreren Texten derselben Sprache
  gilt der erste.
- Hat ein Attribut vom Typ `List<…>` in der Instanz einen einzelnen Wert statt einer Liste, bleibt
  er so stehen, und die Prüfung meldet ihn (`single value for type List<…>`).

Datumswerte (`xs:date`, `xs:dateTime`) bleiben Zeichenketten. Datumsliterale gibt es in MontiCore
nur in OD4Report; in OD4Development wäre `2022-01-01` die Rechnung 2022 − 1 − 1. Operationen
erscheinen nur als Kommentar, weil ein Objektdiagramm Zustände zeigt und keine Aufrufe. Weil
die Lexer-Regeln `[[` und `]]` als eigene Zeichen lesen, stehen verschachtelte Listen mit
Leerzeichen in den Klammern.

**Prüfung:** Das Objektdiagramm wird zweifach geprüft:

- MontiCore (Parser, Symboltabelle, Default-CoCos von OD4Development gegen die `.cdsym`): die
  Objekttypen existieren im Klassendiagramm, Links verweisen auf vorhandene Objekte.
- aas2cd selbst, weil diese CoCos weder Attribute noch Rollen prüfen: Wert passt zum
  Attributtyp, Attribut existiert, Pflichtattribute (`1`) haben einen Wert, jeder Link gehört zu
  einer Assoziation, die Multiplizitäten der Rollen stimmen, verschachtelte Listen sind so tief
  wie der Attributtyp und enthalten Objekte des innersten Typs. Verstöße erscheinen als Hinweis
  (`note: object diagram: serviceRequest.quantity: value "abc" does not fit type int; kept as
  string`); nicht passende Werte bleiben als Zeichenkette erhalten oder werden weggelassen.

Ein ungültiges Objektdiagramm (MontiCore-Fehler) führt zu Exit-Code 1. od 7.9.0 verlangt eine
`package`-Deklaration; aas2cd schreibt `package instances;` bzw. das Package des
Klassendiagramms. Die GPL-Ausgabe von PlantUML, die `od` mitbringt, ist ausgeschlossen
(aas2cd nutzt `plantuml-mit`). Für die PDF-Ausgabe enthält `plantuml-mit` Klassen von
[OpenPDF](https://github.com/LibrePDF/OpenPDF) (Paket `org.openpdf`), die mit dem Jar von aas2cd
weitergegeben werden. OpenPDF steht wahlweise unter MPL 2.0 oder LGPL 2.1; aas2cd nutzt es unter
MPL 2.0. Die MPL erlaubt, die Klassen in ein größeres Werk unter anderer Lizenz (hier MIT)
aufzunehmen, verlangt aber, dass Empfänger erfahren, wo es den Quelltext gibt, und dass die
Lizenzhinweise erhalten bleiben (MPL 2.0, Abschnitte 3.2 bis 3.4). Weil `plantuml-mit` selbst
keinen Hinweis auf OpenPDF mitbringt, legt aas2cd ihn als [NOTICE](NOTICE) bei; das Jar enthält
ihn mit der Lizenz unter `META-INF/aas2cd/`. Das ist eine Einschätzung nach dem Lizenztext,
keine Rechtsberatung.

## PlantUML, SVG und PDF

`--plantuml <file>` schreibt das Diagramm zusätzlich als PlantUML-Text, `--svg <file>` rendert
es direkt als SVG, `--pdf <file>` als PDF. Dafür nutzt aas2cd die PlantUML-Bibliothek
(MIT-Ausgabe) mit ihrer eingebauten Layout-Engine Smetana, damit kein Graphviz installiert sein
muss. Die grafische Fassung dient der Ansicht; maßgeblich bleibt der CD4Code-Text. Andere
Programme rendern über `DiagramRenderer.render(String plantUml, Format format)` mit
`Format.SVG` oder `Format.PDF`; `SvgRenderer.render(String)` ist die Kurzform für SVG.

PlantUML läuft dabei für alle Formate mit dem Sicherheitsprofil `SANDBOX`: Befehle wie
`!include`, `!includeurl`, `<img:…>` oder `%getenv` lesen weder Dateien noch URLs noch
Umgebungsvariablen. Das macht das Rendern auch für PlantUML-Text aus fremder Quelle sicher, etwa
in einem Webdienst. Das Profil gilt für die ganze JVM; wurde PlantUML vorher mit einem anderen
Profil benutzt, bricht das Rendern mit einer Fehlermeldung ab.

### PDF

Das PDF (Version 2.0) enthält Vektorgrafik und echten, markierbaren Text. Es ist deterministisch:
Dieselbe Eingabe ergibt dieselben Bytes (ohne Zeitstempel). Zwei Grenzen kommen von PlantUML:

- **Seitengröße.** Die Seite ist so groß wie das Diagramm; PlantUML ignoriert beim PDF sowohl
  `scale` als auch einen Skalierungsfaktor. Das Objektdiagramm des R.-STAHL-Beispiels mit 316
  Objekten wird 92 611 × 2 452 pt groß. PDF selbst setzt keine Grenze, verbreitete Betrachter wie
  Adobe Acrobat zeigen aber höchstens 200 × 200 Zoll (14 400 pt). Poppler (`pdftotext`,
  `pdftoppm`) und Ghostscript stellen die große Seite dar; Acrobat und die Vorschau von macOS
  sind nicht geprüft. aas2cd schreibt das PDF trotzdem und meldet `note: <datei>: PDF page …
  exceeds 14400 pt; …`. Für große Diagramme ist SVG die bessere Wahl.
- **Schriften.** PlantUML verwendet die nicht eingebetteten PDF-Standardschriften Helvetica und
  Courier mit WinAnsi-Kodierung (Windows-1252). Lateinische Schrift samt Umlauten, `µ`, `²`, `³`,
  `½`, `°`, `±`, `€`, `„“` und `…` erscheint korrekt; der Halbgeviertstrich `–` wird zu `-`.
  Griechische Buchstaben (`Ω`, `α`), mathematische Zeichen (`∑`, `→`, `≤`), chinesische und
  japanische Schrift und Symbole wie `✓` fehlen ersatzlos. aas2cd meldet solche Zeichen
  (`note: <datei>: PDF cannot show … character(s) …`, höchstens zehn); im SVG sind alle Zeichen
  vorhanden. Eine Lösung mit eingebetteter Unicode-Schrift steht in [TODO.md](TODO.md).

Mit `--plantuml-style uml` (API: `PlantUmlPrinter.Style.UML`) erscheinen beide Diagramme im
schlichten UML-Stil: weiße Kästen mit schwarzen Linien und fetten Namen, ohne Klassensymbole,
Attribute und Methoden in CD4Code-Schreibweise (`Optional<Double> travelMin;`,
`boolean startProgram(String program);`), Stereotype nur bei Enums (`«enum»`), Rolle und
Multiplizität am Ende jeder Assoziation, Werte im Objektdiagramm mit Semikolon. Leere Abschnitte
fehlen in beiden Stilen. Die Linien verlaufen auch hier schräg: Smetana kennt keine rechtwinklige
Führung (`linetype ortho`); das ginge nur mit Graphviz oder ELK als weiterer Abhängigkeit.

| Detailstufe | Inhalt |
|---|---|
| kompakt (Standard) | Klassen, Enums, Attribute, Methoden, Assoziationen mit Multiplizitäten und Rollen; nur Stereotype ohne Wert (`<<submodel>>`) |
| ausführlich (`--plantuml-detail`) | zusätzlich Einheiten als `[mm]`, kurze Stereotyp-Werte als `{allowedRange=[0, 100]}` bzw. `<<entityType: SelfManagedEntity>>`, Dokumentation und Kommentare von Klassen und Enums als Notiz, Originalwerte der Enum-Konstanten (`VERY_HIGH (Very high)`), Übersetzungshinweise als Legende |

Objektdiagramme gibt es mit `--od-plantuml <file>`, `--od-svg <file>` und `--od-pdf <file>`
ebenso grafisch:
Objekte mit unterstrichenem Namen und Typ und ihren Werten, Kompositionen und Links mit Rolle,
mehrsprachige Werte inline, benannte Objekte in Listen als eigene Kästen mit gestricheltem Pfeil.
Kompakt werden Werte über 60 Zeichen gekürzt; ausführlich (`--plantuml-detail`) erscheinen alle
Werte, Kommentare der Objekte (Operationswerte, valueIds) als Notiz und die Übersetzungshinweise
als Legende.

semanticIds und Unit-IDs erscheinen in keiner Stufe, weil lange IRIs und IRDIs das Layout
sprengen; Stereotyp-Werte über 40 Zeichen werden ebenfalls weggelassen. Die Dokumentation von
Attributen steht nur im CD4Code-Text.

```
class Tool <<submodel>> {
  shankDiameter : double [mm] {dataType=REAL_MEASURE} {valueFormat=NR2..3.3} {preferredName=shank diameter}
}
note top of Tool
  Werkzeug einer Werkzeugmaschine.
end note
```

## Architektur

Packages: `de.wortmann.aas2cd` (Übersetzung) und `de.wortmann.aas2cd.model` (Zwischenmodell).

| Klasse | Aufgabe |
|---|---|
| `Aas2CdCli` | Kommandozeile: laden, übersetzen, prüfen, schreiben; Exit-Codes |
| `CliArguments` | parst die Kommandozeile über zwei Optionstabellen (Schalter, Optionen mit Wert) |
| `AasLoader` | liest JSON, XML und AASX (über AAS4J) in den JSON-Baum des Metamodells |
| `MetamodelVersion` | erkennt Eingaben für das Metamodell V1.0 und V2.0 und weist sie mit klarer Meldung ab |
| `InputChecker` | prüft eine Eingabedatei gegen das Metamodell (Schema, Constraints, Werte) und liefert `InputFinding`s mit Position |
| `InputSchema` | JSON-Schema des Metamodells aus AAS4J, mit Typauswahl über `modelType` statt `oneOf` |
| `InputPositions` | Zeile und Spalte je JSON-Pointer, für JSON aus der Datei, für XML parallel zum JSON-Baum |
| `ReferenceRules` | prüft die Schlüsselketten aller Referenzen der Eingabe (AASd-121 bis AASd-128) und die `externalSubjectId` von Specific Asset Ids (AASd-133) |
| `InputFinding` | ein Befund der Eingabeprüfung: Schwere, Regel, Datei, JSON-Pointer, Elementpfad, Zeile, Spalte, Meldung |
| `XsdValues` | prüft Werte gegen ihren XSD-Datentyp (Zahlen samt Wertebereich, Booleans, Datum) |
| `XmlDefaults` | ergänzt in XML vor dem Einlesen `orderRelevant = true` bei Listen ohne Angabe (Standardwert des Metamodells, den AAS4J 3 sonst als `false` liest) |
| `AasToCdTranslator` | öffentliche Schnittstelle; steuert die Phasen: Submodelle, Shells, Operationen, Referenzen/Relationen, Optionalität zusammengeführter Member |
| `TranslationContext` | Zustand eines Laufs (pro Aufruf neu) und gemeinsame Bausteine: Typidentität, Namen, Attribute, Kompositionen, Annotationen |
| `ElementTranslator` | Submodelle und Submodell-Elemente; eine Verteilertabelle ordnet jedem `modelType` einen Handler zu |
| `ShellTranslator` | Shells → Klassen `<<aas>>` mit Asset-Informationen und Assoziationen zu ihren Submodellen |
| `RelationshipTranslator` | ReferenceElements und Relationen → Assoziationen, sobald alle Klassen existieren; Platzhalter-Enden über `PlaceholderEnds` |
| `OperationTranslator` | Operationen → Methoden, Parameter, Ergebnisklassen |
| `EnumBuilder` | Wertelisten, `FormChoices` und Alternativen aus `SMT/AllowedValue` → Enums |
| `PlaceholderEnds` | leitet die Enden von Relationen mit Platzhalter-Enden aus dem Entity-Baum ab |
| `InstanceChecker` | prüft Instanz-Submodelle gegen ihr Template und meldet Abweichungen |
| `ObjectDiagramBuilder` | durchläuft die Instanzen und bildet ihre Elemente auf Objekte und Attributwerte ab |
| `InstanceValues` | entscheidet, welche Submodels und Elemente Instanzwerte tragen |
| `OdContext` | Zustand eines Objektdiagramms (Objektnamen, Objekte je Elementpfad) und Zuordnung von Elementen zu Attributen und Rollen |
| `OdListValues` | Werte von Listen und Listen von Listen, Objekte in inneren Listen |
| `OdLinks` | Links aus Referenzen, Relationen und Shells |
| `OdLiterals` | Schreibweise der Werte nach Attributtyp (Zahlen, Booleans, Enum-Konstanten, Zeichenketten) |
| `OperationValues` | Variablenwerte von Operationen als Kommentar am Objekt |
| `OdConformance` | prüft das Objektdiagramm gegen die Klassen (Attribute, Pflichtwerte, Schachtelung von Listen, Links, Multiplizitäten) |
| `OdPrinter` | gibt das Objektdiagramm als OD4Development aus |
| `OdPlantUmlPrinter` | gibt das Objektdiagramm als PlantUML aus (für `--od-plantuml`, `--od-svg` und `--od-pdf`) |
| `OdValidator` | prüft das Objektdiagramm mit MontiCore (Parser, Symboltabelle, CoCos) |
| `model.OdModel` | Zwischenmodell des Objektdiagramms |
| `ConceptDescriptions` | Index der Concept Descriptions und ihrer IEC-61360-Angaben |
| `Qualifiers` | Auswertung der Template-Qualifier |
| `ValueTypes` | Tabelle der XSD-Werttypen |
| `Naming` | Bezeichnerregeln (Klassen, Member, Enum-Konstanten, Singular als Regeltabelle) |
| `AasJson` | Lesezugriffe auf den JSON-Baum (semanticId, Mehrsprachen-Texte, Referenzen) |
| `model.CdModel` | Zwischenmodell: Klassen, Enums, Attribute, Methoden, Assoziationen; gekapselt, Änderungen nur über Methoden mit Invarianten (Multiplizitäten werden nur weiter, Attributnamen sind reserviert, nur mehrwertige Rollen sind geordnet) |
| `model.TypeKey` | Identität einer Klasse oder eines Enums (semanticId, Pfad, Shell, …) |
| `CdPrinter` | gibt das Zwischenmodell als CD4Code aus |
| `PlantUmlPrinter` | gibt das Zwischenmodell als PlantUML aus (kompakt oder ausführlich, Stil `CLASSIC` oder `UML`) |
| `DiagramRenderer` | rendert PlantUML mit der PlantUML-Bibliothek als SVG oder PDF, im Sicherheitsprofil `SANDBOX`; meldet die Grenzen des PDF (Seitengröße, fehlende Zeichen); öffentlich, damit andere Programme PlantUML genauso aufrufen |
| `SvgRenderer` | öffentliche Kurzform von `DiagramRenderer` für SVG |
| `CdValidator` | prüft CD4Code mit MontiCore (Parser, Symboltabelle, CoCos) |

### Code-Qualität und CI

Jeder Push auf `main` und jeder Pull Request startet den Workflow
[`.github/workflows/ci.yml`](.github/workflows/ci.yml) auf JDK 21 und 25. Jede der folgenden
Prüfungen lässt den Lauf scheitern:

| Schritt | Befehl | prüft |
|---|---|---|
| Build und Tests | `mvn verify` | alle Testfälle; Testabdeckung mit JaCoCo mindestens 94 % der Zeilen und 85 % der Verzweigungen (gemessen: 96 % und 88 %) |
| Javadoc | `mvn javadoc:javadoc` | Doclint: alle Klassen und Member, auch paketinterne, dokumentiert; jede Warnung ist ein Fehler |
| PMD-Schranke | `mvn pmd:check` | Regelsatz [`config/pmd/gate.xml`](config/pmd/gate.xml): zyklomatische Komplexität unter 15 pro Methode und unter 120 pro Klasse, kognitive unter 20, NPath unter 200, keine fehleranfälligen Muster und schlechten Praktiken |
| Copy-Paste | `mvn pmd:cpd-check` | keine duplizierten Codeblöcke (ab 100 Token) |
| Smoke-Test | `java -jar target/aas2cd-cli.jar …` | die CLI übersetzt ein IDTA-AASX-Paket in CD4Code und PlantUML |

Die Zusammenfassung des Laufs zeigt die Testabdeckung. Die Berichte (JaCoCo, PMD, CPD, Surefire,
Smoke-Test-Ausgaben) hängen als Artefakte am Lauf. Dependabot
([`.github/dependabot.yml`](.github/dependabot.yml)) öffnet wöchentlich Pull Requests für neue
Versionen der Maven-Abhängigkeiten und der Actions.

Zum Messen statt Prüfen berichtet
`mvn pmd:pmd -Dpmd.ruleset=config/pmd/measure.xml` die Komplexität jeder Methode und
Design-Smells nach `target/pmd.xml`; den Abdeckungsbericht schreibt `mvn verify` nach
`target/site/jacoco/index.html`.

Gegen gelegentliche Drosselung durch Maven Central (429 „Too Many Requests“) wiederholt der
Maven-Resolver in der CI solche Anfragen bis zu sechsmal mit Pausen, und der Maven-Cache wird
auch nach fehlgeschlagenen Läufen gespeichert.

## Releases

Ein Release entsteht aus einem Git-Tag `v<major>.<minor>.<patch>`. Der Workflow
[`.github/workflows/release.yml`](.github/workflows/release.yml) baut genau diese Version
(`mvn -Drevision=<version>`), führt alle Prüfungen der CI aus, testet das Jar
(`--version` muss die Version des Tags ausgeben), erzeugt mit diesem Jar das Handbuch und
veröffentlicht `aas2cd-<version>.jar` und `aas2cd-<version>-handbuch.html`, jeweils mit
Prüfsumme, als GitHub-Release. Schlägt eine Übersetzung des Handbuchs fehl, bricht der Release ab. Der Text des Releases ist der Abschnitt der Version in
[CHANGELOG.md](CHANGELOG.md); fehlt er, bricht der Release ab.

1. In `CHANGELOG.md` den Abschnitt `[Unreleased]` in `[<version>] - <Datum>` umbenennen und einen
   neuen, leeren `[Unreleased]` darüber anlegen.
2. Committen und pushen, dann taggen, z. B. `git tag v0.6.0 && git push origin v0.6.0`.
3. Danach `revision` in der `pom.xml` auf die nächste Version setzen, z. B. `0.7.0-SNAPSHOT`.
4. In aas2cd-web Version und Prüfsumme im `Dockerfile` anheben; das bringt Dienst und Handbuch
   auf die neue Version.

Ohne `-Drevision` baut Maven die Version aus der `pom.xml` (`<revision>`), z. B.
`0.7.0-SNAPSHOT`; `java -jar target/aas2cd-cli.jar --version` zeigt sie an.

## Grenzen

- ReferenceElements als Operationsparameter werden zu `String` und nicht zu Assoziationen
  aufgelöst.
- Werte von Operationsvariablen stehen im Objektdiagramm nur als Kommentar. Das
  `messageBroker` eines Events wird nicht übersetzt.
- Relationen mit Platzhalter-Enden werden nur innerhalb einer Entity und nur strukturell
  aufgelöst. Die Regel kennt die Bedeutung der Relation nicht; `<<derivedEnds>>` markiert das
  Ergebnis (siehe T34).
- Annotationen von AnnotatedRelationshipElements werden nicht übersetzt (Hinweis).
- `SMT/AllowedValue` ist laut IDTA ein regulärer Ausdruck. Nur reine Alternativen werden ein
  Enum; jeder andere Ausdruck bleibt ein Stereotyp.

## Tests

`mvn test` führt 49 Ende-zu-Ende-Testfälle (T1 bis T49) und 24 Unit-Tests (U1 bis U24) aus,
zusammen 407 Testläufe. Die Ende-zu-Ende-Tests arbeiten mit
IDTA-Submodel-Templates als JSON, XML und AASX (Digital Nameplate 3.0.3 und 4.0, Contact
Information 1.0.4, Hierarchical Structures/BoM 1.1.2, Time Series Data 1.1.3 mit Operationen)
und mit selbst erstellten Modellen für die übrigen Regeln. Alle Ergebnisse werden mit MontiCore
validiert und gezielt auf die Abbildungsregeln geprüft. XML und AASX werden zusätzlich gegen die
JSON-Übersetzung verglichen. Die Unit-Tests prüfen Hilfsklassen einzeln mit kleinen
JSON-Bausteinen und Grenzfällen: Namensregeln, Qualifier, Concept Descriptions, Kommandozeile,
PlantUML-Ausgabe, Wertschreibweise und Operationswerte im Objektdiagramm, die Frage, was als
Instanzwert zählt, sowie die Bausteine des Objektdiagramms (Zuordnung, Listenwerte, Links,
Konformität), die Bildung von Enums, die Invarianten des gekapselten Zwischenmodells, die Ableitung
von Platzhalter-Enden, die PlantUML-Ausgabe des Objektdiagramms, das Rendern als SVG und PDF, die
Standardwerte beim Lesen von XML, die Erkennung der Metamodellversion und die Eingabeprüfung
(XSD-Werte, Positionen, Regeln, Referenzen).

Jeder Testfall hat unter `src/test/resources/tNN-…/` bzw. `uNN-…/` einen eigenen Ordner mit
seinen Eingabedateien (falls vorhanden) und einer README. Die Übersicht steht in
[src/test/resources/README.md](src/test/resources/README.md).

## Lizenz

MIT, siehe [LICENSE](LICENSE).
