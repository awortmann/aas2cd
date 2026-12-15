# Changelog

Alle wesentlichen Änderungen an aas2cd. Das Format folgt
[Keep a Changelog](https://keepachangelog.com/de/1.1.0/), die Versionen folgen
[Semantic Versioning](https://semver.org/lang/de/). Der Abschnitt einer Version ist zugleich der
Text ihres GitHub-Releases (siehe [README](README.md#releases)).

## [Unreleased]

## [0.6.1] - 2026-12-15

### Behoben

- Eine Liste von Collections oder Entities, die Pflicht ist und Elemente hat, wird wie
  dokumentiert `[1..*]`. Bisher zählte ein Listenelement ohne eigenen Kardinalitäts-Qualifier als
  „darf fehlen“; dadurch wurde fast jede Liste `[*]`, auch eine mit `SMT/Cardinality = OneToMany`.
  Betroffen sind Listen in Instanzen und Templates, deren Elemente keinen Qualifier tragen (in den
  Testdaten z. B. `axes` der Fräsmaschine und `markings` der Nameplate-4.0-Instanz). Test T49.
- Dokumentation: README und Handbuch an die Implementierung angeglichen (u. a. Exit-Codes,
  Schranken der PMD-Prüfung, Abbildung von Listen, Herkunft von Typ, `displayName` und
  `description`, `valueId`, Namen von Listenelementen, Enden von Platzhalter-Relationen).

## [0.6.0] - 2026-12-15

### Hinzugefügt

- Prüfung der Eingabe: die Constraints des Metamodells an Referenzen, AASd-121 bis AASd-128
  (Typ des ersten und letzten Schlüssels, Fragment-Schlüssel, Stellung von `FragmentReference`,
  Index nach einer `SubmodelElementList`), und AASd-133 (`externalSubjectId` ist eine externe
  Referenz). Geprüft werden alle Referenzen der Eingabe, auch verschachtelte wie
  `referredSemanticId`. Neue Klasse `ReferenceRules`, Unit-Test U24, T48 um einen Fall von
  AASd-128 erweitert.

### Geändert

- Prüfung der Eingabe: Eine Referenz ohne Schlüssel (`"keys": []`) ist ein Fehler der Regel
  `schema` statt einer Warnung `empty-list`, da sie auf nichts verweist.
- Prüfung der Eingabe: Ein leerer Text einer Sprache (`{"language": "de", "text": ""}` in
  MultiLanguageProperties, Beschreibungen, Anzeigenamen und IEC-61360-Angaben) ist nur noch eine
  Warnung der neuen Regel `empty-text`, mit der Sprache in der Meldung. Das Schema verbietet ihn,
  viele Werkzeuge schreiben ihn aber; im WAGO-Beispiel von aas2cd-web waren es 24 der 25 Fehler.
  Andere leere Zeichenketten bleiben Fehler, jetzt mit der Meldung
  `empty <Eigenschaft>; the metamodel requires at least one character` statt
  `must be at least 1 characters long`.
- `ElementTranslator` aufgeteilt: Shells und Asset-Informationen übersetzt jetzt der
  `ShellTranslator`, ReferenceElements und Relationen der `RelationshipTranslator`. Die
  Gesamtkomplexität des `ElementTranslator` sinkt von 102 auf 73 (PMD-Schranke 120). Die
  Ausgaben aller Testeingaben sind unverändert.

## [0.5.0] - 2026-12-13

### Hinzugefügt

- Prüfung der AAS-Eingabe (`InputChecker`): Jede Eingabedatei wird vor der Übersetzung gegen das
  JSON-Schema des Metamodells (IDTA-01001-3-1), gegen Constraints (AASd-002, AASd-022, AASd-108,
  AASd-109, eindeutige ids) und auf Werte geprüft, die nicht zu ihrem `valueType` passen
  (Zahlen samt Wertebereich, Booleans, Datum), dazu `min > max` bei Ranges und unbekannte Werte von
  Kardinalitäts-Qualifiern. Befunde stehen auf stderr im Compiler-Format mit Datei, Zeile und
  Spalte, Elementpfad und Regel, z. B.
  `error: machine.json:13:11: Machine/Speed (value): value "abc" is not a valid xs:int [value-type]`.
  Positionen gibt es für JSON und XML, auch für Syntaxfehler; bei AASX nur den Elementpfad.
  Übersetzt wird trotzdem; `--strict` endet bei Fehlern mit dem neuen Exit-Code 4,
  `--no-input-check` schaltet die Prüfung ab. Die API (`InputChecker.check`,
  `InputChecker.ofLoadError`, `InputFinding`) liefert die Befunde für andere Programme wie
  aas2cd-web. Das Schema wählt den Typ eines Elements mit `oneOf`; aas2cd prüft stattdessen nur
  gegen den Typ, den `modelType` nennt, damit jeder Fehler einmal gemeldet wird. Leere Listen,
  die viele Werkzeuge schreiben, sind nur Warnungen. Neue Testfälle T48 und U21 bis U23.

### Geändert

- Eingaben für das Metamodell V1.0 oder V2.0 werden mit einer klaren Meldung und Exit-Code 3
  abgewiesen (`metamodel V2.0 is not supported; aas2cd reads V3.0 and V3.1 …`). Bisher brach
  XML mit einer unverständlichen Parser-Meldung ab, und JSON ergab mit Exit-Code 0 ein fast leeres
  Diagramm mit irreführenden Hinweisen. Erkannt werden der XML-Namespace `…/aas/1/0` bzw.
  `…/aas/2/0` und in JSON `assets`, `identification` und `modelType` als Objekt (neue Klasse
  `MetamodelVersion`).
- Handbuch an die Implementierung angeglichen. Falsch waren: semanticId als Identität auch von
  Attributen, das Operations-Schema mit inout-Parameter und einfachem Rückgabetyp, der
  `valueType`-Stereotyp bei Enums, „nur Editorhinweise werden ignoriert“ bei Qualifiern und der
  Vorrang eingebetteter Data Specifications. Ergänzt sind unter anderem Inhalt und Benennung der
  Ergebnisklasse von Operationen, Parameterregeln, Zusammenführen, ältere Kardinalitäts-Qualifier,
  die Event-Attribute, die Abweisung von V1.0/V2.0 und die fehlenden IEC-61360-Angaben. Das
  Beispiel zu Operationen zeigt jetzt zwei inoutput-Variablen und Range-Ein- und -Ausgaben.
  Sonderfälle der Normalisierung stehen in der README.

### Behoben

Gefunden beim Abgleich des Handbuchs, abgesichert durch Testfall T47:

- Eine Relation, deren Rolle nummeriert ist, weil der Name in der Quellklasse schon belegt ist
  (`(feeds2)`), bekommt im Objektdiagramm wieder ihren Link. Bisher wurde er mit
  `no association feeds … link omitted` weggelassen.
- Zusammengeführte Entities mit verschiedenem `entityType` tragen nur noch den ersten als
  Stereotyp, mit einem Hinweis auf die Abweichung. Bisher hatte die Klasse zwei
  `entityType`-Stereotype.
- Der Kommentar „members unknown“ einer leeren Collection oder Liste (bei Listen auch der
  Hinweis) bleibt nicht mehr stehen, wenn ein später übersetztes Vorkommen derselben Klasse die
  Member liefert. Bisher hing das Ergebnis von der Reihenfolge der Vorkommen ab.
- Listen von Ranges erhalten im Objektdiagramm ihre Werte in `…Min` und `…Max`. Bisher fehlten
  sie mit dem Hinweis `has no such attribute; value omitted`.

## [0.4.0] - 2026-12-12

### Hinzugefügt

- Listen von ReferenceElements und RelationshipElements im Objektdiagramm: Auflösbare Elemente
  werden Links der Assoziation zu ihrer Klasse, die übrigen Werte des Attributs
  `<<reference>> List<String>`. Bisher wurden diese Listen mit dem Hinweis
  `list item of type ReferenceElement omitted` weggelassen (z. B. `RefersToEntities` in Handover
  Documentation 2.0).

- Stil UML für die Grafiken: `--plantuml-style uml` (API: `PlantUmlPrinter.Style.UML`, auch für
  `OdPlantUmlPrinter`) zeichnet Klassen- und Objektdiagramm schwarz-weiß mit fetten Namen, ohne
  Klassensymbole und leere Abschnitte, mit Membern in CD4Code-Schreibweise
  (`Optional<Double> travelMin;`), Stereotypen nur bei Enums und Rolle samt Multiplizität am Ende
  jeder Assoziation. Gilt für PlantUML, SVG und PDF; Standard bleibt `classic`.
- Metamodell V3.1: XML mit dem Namespace `https://admin-shell.io/aas/3/1` und die neuen
  Konstrukte werden gelesen und übersetzt: `assetKind` `Role`, Entities ohne `entityType`
  (kein Stereotyp `entityType`, `globalAssetId` nur wenn angegeben), File und Blob ohne
  `contentType`, Relationen ohne `first`/`second` (eigener Hinweis) und Listenelemente mit
  idShort, die im Objektdiagramm dem Objekt den Namen geben (`axis1` statt `axis`).

### Geändert

- Handbuch gegen die aktuelle Version geprüft und korrigiert: Ergebnisklassen von Operationen mit
  Schema und Beispiel (mehrere Ausgaben, inoutput-Variable), JSON wird ohne AAS4J gelesen,
  Namensregeln für Ziffern und Unterstriche, fehlende Optionen (`--plantuml-style classic|uml`,
  `--version`, `--help`), Listen von Referenzen, Relationen und gemischten Elementen, PDF im
  Ablaufbild.

- Eclipse AAS4J 1.0.5 → 3.0.2 für XML und AASX. AAS4J 3 liest V3.0 und V3.1. Es liest eine Liste
  ohne `orderRelevant` als ungeordnet; aas2cd ergänzt deshalb vor dem Einlesen den Standardwert
  `true` des Metamodells (neue Klasse `XmlDefaults`). JSON-Teile von AASX-Paketen liest aas2cd
  jetzt direkt wie JSON-Dateien. Die Ausgaben aller bisherigen Testeingaben sind unverändert; die
  Warnungen der JVM zu `sun.misc.Unsafe` beim Lesen von XML und AASX entfallen.

### Behoben

- Zahlen außerhalb des Bereichs ihres CD4Code-Typs werden im Objektdiagramm nicht mehr still
  übernommen: ganze Zahlen über `int` bzw. `long` (z. B. `xs:unsignedLong` `18446744073709551615`
  oder eine 70-stellige `xs:integer`) und Überläufe von `double` und `float` bleiben Zeichenkette
  und werden gemeldet, wie bisher schon `NaN` und `INF`.
- AASX-Pakete mit stark komprimierten Teilen werden gelesen. Apache POI lehnte jeden Teil über
  1:100 als Zip-Bombe ab, darunter das IDTA-Beispiel zu Digital Nameplate 4.0. aas2cd erlaubt
  jetzt bis 1:1000 und begrenzt dafür jeden entpackten Teil auf 256 MiB.

## [0.3.0] - 2026-12-11

### Hinzugefügt

- Klassen- und Objektdiagramm auch als PDF: `--pdf <file>` und `--od-pdf <file>`, mit
  `--plantuml-detail` ausführlich; `--no-od` unterdrückt `--od-pdf`. Für andere Programme rendert
  die neue öffentliche Klasse `DiagramRenderer` (`render(String plantUml, Format format)`,
  `Format.SVG` oder `Format.PDF`) mit demselben Sicherheitsprofil `SANDBOX`;
  `SvgRenderer.render(String)` bleibt unverändert. Das PDF ist deterministisch und enthält Text
  als Text. Hinweise melden Seiten über 14 400 pt, die manche Betrachter nicht anzeigen, und
  Zeichen außerhalb von WinAnsi, die die Standardschriften des PDF nicht zeigen.
- `NOTICE` mit den Lizenzhinweisen für OpenPDF (MPL 2.0), das `plantuml-mit` für die
  PDF-Ausgabe enthält; im Jar unter `META-INF/aas2cd/`.

- Jedes Release baut das Handbuch mit seinem Jar und hängt es als
  `aas2cd-<version>-handbuch.html` samt Prüfsumme an. Die Web-App veröffentlicht es unter
  <https://awortmann.github.io/aas2cd-web/handbuch/>.

### Geändert

- Elemente ohne Wert und ohne Kardinalitäts-Qualifier werden in Instanz-Submodellen, die ihren
  Typ selbst bestimmen (kein Template mit ihrer semanticId), `0..1` statt `1`, bei Attributen
  also `Optional<T>`. `value` ist im Metamodell optional; bisher entstand ein Pflichtattribut,
  zu dem die Prüfung des Objektdiagramms einen fehlenden Wert meldete (etwa `controller:
  mandatory attribute configuration has no value` für einen Blob ohne Inhalt). Ohne Wert heißt:
  `value` fehlt oder ist der leere String (Property, File, Blob), fehlt oder ist leer
  (MultiLanguageProperty), `min` und `max` fehlen (Range), `value` fehlt (ReferenceElement).
  Templates, Instanzen mit Template, Elemente mit Qualifier, Collections, Listen, Entities und
  Operationsvariablen sind nicht betroffen. Leere Strings erscheinen auch im Objektdiagramm
  nicht mehr als Wert `""`.

### Behoben

- Ob Attribute von Ergebnisklassen einer Operation den Stereotyp `valueId` erhalten, hängt jetzt
  vom Submodel der Operation ab (nur Templates geben ihn an). Bisher entschied das zuletzt
  übersetzte Submodel, weil Operationen erst danach übersetzt werden.

## [0.2.0] - 2026-12-11

### Hinzugefügt

- Relationen, deren Enden auf den IDTA-Platzhalter `…/SMT/General/IntentionallyEmpty` zeigen,
  werden innerhalb einer Entity zu Assoziationen zwischen den Entities des Teilbaums statt zu
  Kommentaren. Das erste Ende ist die Entity, das zweite ihre einzige Kind-Entity-Klasse, sonst
  die Entity selbst. Solche Assoziationen tragen `<<derivedEnds>>`. Bei Hierarchical
  Structures/BoM werden so `HasPart`, `IsPartOf` und `SameAs` zu Assoziationen zwischen
  `EntryNode` und `Node`.

- Weitere fachliche Angaben werden übersetzt:
  - IEC 61360: `preferredName`, `shortName`, `symbol` und `levelType` als Stereotype am
    Attribut bzw. an der Methode;
  - `supplementalSemanticIds` als Stereotyp neben `semanticId`;
  - `contentType` von File und Blob als Stereotyp;
  - `valueId`: in Templates als Stereotyp, im Objektdiagramm als Kommentar am Objekt;
  - Asset-Informationen der Shell: `assetType` als Stereotyp, `globalAssetId`,
    `specificAssetIds` und `defaultThumbnail` als Attribute, mit Werten im Objektdiagramm;
  - `specificAssetIds` von Entities, die welche angeben, als Attribut, mit Werten im
    Objektdiagramm;
  - `SMT/AllowedValue`, dessen regulärer Ausdruck nur Alternativen aufzählt
    (`^(good|bad)$`), wird ein Enum.

- Objektdiagramme auch grafisch: `--od-plantuml <file>` schreibt PlantUML, `--od-svg <file>`
  rendert SVG; `--plantuml-detail` zeigt zusätzlich Kommentare als Notizen und die
  Übersetzungshinweise als Legende.

- Handbuch `docs/handbuch/index.html`: Funktionsweise, zwei Beispiele und die Übersetzung jedes
  wichtigen Metamodell-Elements, erzeugt aus echten Ausgaben von aas2cd
  (`docs/handbuch/build.py`).

### Geändert

- `SvgRenderer` ist öffentlich: Andere Programme, etwa eine Web-App, rendern PlantUML damit
  genauso wie die Kommandozeile.

- Das Zwischenmodell ist gekapselt: Multiplizitäten, Typen, Vorkommen, Attribute, Methoden,
  Enum-Konstanten, Assoziationsenden und Package ändern sich nur über Methoden, die ihre
  Invarianten prüfen. Eine Rolle kann nicht mehr zugleich Komposition und Assoziation sein, und
  nur mehrwertige Rollen können geordnet sein. Die Ausgaben bleiben unverändert.

- Unit-Tests für `Naming`, `Qualifiers`, `ConceptDescriptions`, `CliArguments`,
  `PlantUmlPrinter`, `OdLiterals`, `OperationValues`, `InstanceValues`, `OdContext`,
  `OdListValues`, `OdLinks`, `OdConformance`, `EnumBuilder`, `PlaceholderEnds`, `SvgRenderer`
  und das Zwischenmodell; die Mindestabdeckung steigt auf 94 % der Zeilen und 85 % der
  Verzweigungen.

### Behoben

- idShorts, die mit einer Ziffer beginnen, ergeben gültige CD4Code-Namen: aus `221-412` wird
  die Klasse `N221_412` und die Rolle `n221_412` statt `_221_412`, das MontiCore ablehnt.
  Führende Unterstriche entfallen (`_internalCode` → `internalCode`).

- Assoziationsnamen sind im Klassendiagramm eindeutig, wie CD4Code es verlangt. Zwei
  Relationen gleichen Namens in verschiedenen Klassen ergaben bisher ein ungültiges Diagramm;
  der zweite Name wird jetzt mit der Quellklasse qualifiziert (`entryNodeHasPart`).

- Listen, deren idShort auf einen unregelmäßigen Plural endet, ohne dass er ein eigenes Wort ist,
  ergeben jetzt den richtigen Klassennamen: `Taxes` → `Tax` statt `Taxis`, `Metadata` →
  `MetadataItem` statt `Metadatum`.

### Sicherheit

- PlantUML läuft mit dem Sicherheitsprofil `SANDBOX`. Bisher galt das Standardprofil `LEGACY`,
  mit dem `!include` lokale Dateien einbindet; jetzt lesen `!include`, `!includeurl`, `<img:…>`
  und `%getenv` weder Dateien noch URLs noch Umgebungsvariablen.

## [0.1.0] - 2026-12-11

Erste veröffentlichte Version.

### Eingabe

- AAS-Environments nach Metamodell V3.0 als JSON, XML und AASX-Paket, auch gemischt. Mehrere
  Dateien ergeben ein gemeinsames Diagramm.

### Klassendiagramm (CD4Code)

- Submodels, Collections und Entities werden Klassen, Shells Klassen mit Assoziationen zu ihren
  Submodels.
- Properties, MultiLanguageProperties, Ranges, Files und Blobs werden Attribute.
  MultiLanguageProperties bekommen den Datentyp `MultiLanguageText`.
- Listen werden Attribute `List<T>`, Kompositionen mit `[*]` oder verschachtelte Listen.
- ReferenceElements und Relationen werden Assoziationen, sofern ihr Ziel auflösbar ist.
- Operationen werden Methoden, mit Ergebnisklassen bei mehreren Ausgaben.
- Capabilities und Events werden Klassen; Events tragen ihren Zustand als Attribute.
- Multiplizitäten kommen aus `SMT/Cardinality`, weitere Qualifier werden Stereotype.
- Wertelisten (IEC 61360, FormChoices) werden Enums.
- Concept Descriptions (IEC 61360), `description` und `displayName` werden Kommentare und
  Stereotype.
- Elemente mit gleicher semanticId werden zu einer Klasse zusammengeführt.
- Instanzen werden gegen ihr Template geprüft, statt seinen Typ zu verändern.
- Jedes Klassendiagramm wird mit MontiCore (Parser, Symboltabelle, CoCos) validiert.

### Objektdiagramm (OD4Development)

- Instanzwerte ergeben ein Objektdiagramm, typisiert durch das Klassendiagramm: Objekte,
  Attributwerte, Links aus Kompositionen, Referenzen und Relationen.
- Werte in Listen von Listen; Events als Objekte mit ihrem Zustand; Werte von Operationen als
  Kommentar.
- Validierung mit MontiCore und eine eigene Konformitätsprüfung (Attribute, Pflichtwerte,
  Schachtelung, Links, Multiplizitäten).

### Weitere Ausgaben und Werkzeug

- PlantUML-Text und SVG-Grafik des Klassendiagramms.
- Kommandozeile mit Exit-Codes für Erfolg, ungültiges Diagramm, Bedienfehler und unlesbare
  Eingabe; `--version` zeigt die Version.
- CI mit Tests (Mindestabdeckung), Javadoc-Prüfung, PMD-Schranke und Copy-Paste-Prüfung auf
  JDK 21 und 25; Releases per Git-Tag.

[Unreleased]: https://github.com/awortmann/aas2cd/compare/v0.6.1...HEAD
[0.6.1]: https://github.com/awortmann/aas2cd/compare/v0.6.0...v0.6.1
[0.6.0]: https://github.com/awortmann/aas2cd/compare/v0.5.0...v0.6.0
[0.5.0]: https://github.com/awortmann/aas2cd/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/awortmann/aas2cd/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/awortmann/aas2cd/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/awortmann/aas2cd/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/awortmann/aas2cd/releases/tag/v0.1.0
