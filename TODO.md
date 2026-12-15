# TODO

Offene Features und Verbesserungen für aas2cd, grob nach Nutzen sortiert. Erledigtes steht in
der [README](README.md), die Abdeckung der Tests in
[src/test/resources/README.md](src/test/resources/README.md).

## 1. Übersetzung: Werte und Instanzen

- [ ] **Vererbung.** Erweiterte Templates (eigene Elemente zusätzlich zu einem IDTA-Template)
  werden mit dem Template zusammengeführt. Alternativ: `extends` zwischen Template-Klasse und
  erweiterter Klasse, sowie `derivedFrom` von Shells als Vererbung zwischen Shell-Klassen.
- [ ] **Listen gemischter Elemente** (`typeValueListElement = SubmodelElement`, z. B. in Asset
  Interfaces Description und Capability Description) werden nur als Kommentar übersetzt und
  fehlen im Objektdiagramm. Möglich: gemeinsame Oberklasse der vorkommenden Elementtypen.
- [ ] **Ganze Zahlen über `long`.** `xs:integer`, `xs:unsignedLong` und
  `xs:nonNegativeInteger` werden `long`; größere Instanzwerte bleiben im Objektdiagramm Text
  (mit Hinweis). Ein Typ mit unbegrenztem Bereich fehlt in CD4Code.

## 2. Übersetzung: bisher ungenutzte Angaben

- [ ] **`administration`** (Version, Revision) von Submodels und Shells als Stereotyp, z. B.
  `<<version="3.0">>`.
- [ ] **`extensions`** der Elemente werden ignoriert.
- [ ] **`category`** (CONSTANT, PARAMETER, VARIABLE) wird ignoriert; möglich wäre ein Stereotyp,
  bei `CONSTANT` evtl. `final`.
- [ ] **`isCaseOf`** von Concept Descriptions wird ignoriert; möglich wäre ein Stereotyp.
- [ ] **Annotationen** von AnnotatedRelationshipElements werden nur gemeldet, nicht übersetzt.
  Möglich: Assoziationsklasse bzw. Hilfsklasse mit den Annotationen als Attributen.
- [ ] **Bedeutung bekannter Relationen.** Platzhalter-Enden werden nur strukturell abgeleitet
  (`<<derivedEnds>>`). Für bekannte semanticIds (z. B. HSEBoM `IsPartOf`) könnte ein kleiner
  Katalog die fachliche Richtung festlegen.
- [ ] **ReferenceElements als Operationsparameter** werden zu `String`, nicht zu einer
  Referenz auf die Zielklasse.
- [ ] **Data Specifications außer IEC 61360** werden ignoriert.
- [ ] **Events.** `messageBroker` wird nicht übersetzt. `observed` ist ein String; es könnte im
  Klassendiagramm eine Assoziation zur beobachteten Klasse und im Objektdiagramm ein Link zum
  beobachteten Objekt werden.

## 3. Eingabe

- [ ] **Supplementary Files** in AASX-Paketen (Bilder, PDFs) werden ignoriert; denkbar wären
  Verweise im Diagramm.
- [ ] **AAS-Server als Quelle.** Modelle direkt über die AAS-API (IDTA 01002, z. B. Eclipse
  BaSyx) laden statt aus Dateien.
- [ ] **Verzeichnisse als Eingabe.** Alle `.json`, `.xml` und `.aasx` eines Ordners in ein
  Diagramm übersetzen.

## 4. Prüfung der Eingabe

- [ ] **Referenzen auflösen.** Prüfen, ob `semanticId`, `ReferenceElement`-Werte und die Enden
  von Relationen auf etwas zeigen, das in der Eingabe vorkommt (Shell, Submodel, Element,
  Concept Description); hängende Verweise als Warnung melden. Externe Referenzen
  (`ExternalReference`, z. B. ECLASS-IRDIs) bleiben ungeprüft.
- [ ] **Weitere Constraints des Metamodells.** Bisher geprüft: AASd-002, -022, -108, -109,
  -121 bis -128 und -133, eindeutige ids, Wert passend zum `valueType`, Reihenfolge der
  Range-Grenzen. Es fehlen u. a. eindeutige Qualifier-Typen (AASd-021), eindeutige
  Extension-Namen (AASd-077), eindeutige idShorts der Operationsvariablen (AASd-134),
  idShorts in und außerhalb von Listen (AASd-117, -120), semanticIds in Listen (AASd-107,
  -114, -118), Werte von Qualifiern (AASd-020), Template-Qualifier (AASd-119, -129),
  Asset-Informationen (AASd-005, -014, -116, -131) und IEC 61360 (AASc-3a-002, -009, -010).
  AASd-120 schlägt bei vielen IDTA-Templates an; vorher zählen.
- [ ] **XML gegen die XSD prüfen.** XML wird über AAS4J in den JSON-Baum gelesen und dann gegen
  das JSON-Schema geprüft; Elemente, die AAS4J nicht kennt, fallen dabei ohne Meldung weg.
- [ ] **Positionen in AASX-Paketen.** Bisher steht nur der Elementpfad; Zeile und Spalte im
  enthaltenen XML- bzw. JSON-Teil samt Name des Teils wären möglich.
- [ ] **Paketstruktur von AASX** (Open Packaging Conventions: Beziehungen, Content Types,
  verwiesene Supplementary Files) wird nicht geprüft.

## 5. Ausgabe und Weiterverarbeitung

- [ ] **Rückrichtung CD4Code → Submodel-Template.** Templates in UML/P modellieren und als
  AAS-JSON erzeugen (inkl. `SMT/Cardinality`, Concept Descriptions, Enums als Wertelisten).
- [ ] **Code-Generierung.** Beispiel-Pipeline mit MontiCores CD-Generator (cd2java), die aus
  einer Verwaltungsschale ein Java-Datenmodell samt Methodenrümpfen für die Operationen
  erzeugt.
- [ ] **Gradle-/Maven-Plugin** für den Einsatz in MontiCore-Generatorketten.
- [ ] **PDF mit eingebetteter Unicode-Schrift.** PlantUML schreibt nur die Standardschriften mit
  WinAnsi-Kodierung; Griechisch, mathematische Zeichen und CJK fehlen im PDF. Möglich wäre SVG →
  PDF über eine eigene Bibliothek (Apache Batik/FOP oder PDFBox) mit eingebetteter Schrift wie
  Noto Sans (mehrere MB, CJK deutlich mehr). Damit ließen sich auch große Seiten verkleinern.

## 6. Qualität und Betrieb

- [ ] **PMD-Befunde im Pull Request.** PMD als SARIF ausgeben und mit
  `github/codeql-action/upload-sarif` hochladen, damit Befunde als Anmerkungen an den Zeilen
  erscheinen.
- [ ] **Weitere Prüfungen.** Checkstyle (Formatierung), SpotBugs (Fehlermuster im Bytecode),
  CodeQL (Sicherheit).
- [ ] **Maven Central.** Veröffentlichung der Bibliothek (Signatur, Sources- und Javadoc-Jar),
  damit aas2cd als Abhängigkeit nutzbar ist. GitHub-Releases mit dem CLI-Jar gibt es bereits.
- [ ] **Restliche Listen im Zwischenmodell.** Stereotype, Dokumentation und Kommentare
  (`Annotated`), `CdModel.sources` und `warnings` sowie die Listen des `OdModel` sind
  `public final`, aber veränderbar. Nur lesbare Sichten mit `add…`-Methoden wie bei
  `attributes()` würden die Kapselung vervollständigen.
- [ ] **Verbleibende PMD-Befunde** (gemessen nach 0.6.0 mit `config/pmd/measure.xml`). Die
  Schranken des Gates (`config/pmd/gate.xml`) greifen ab dem Schwellwert: zyklomatische
  Komplexität unter 15 je Methode und unter 120 je Klasse, kognitive unter 20.
  - `InputChecker` (Gesamtkomplexität 87) gilt als „God Class“ und ist der nächste Kandidat für
    eine Aufteilung; die Referenzregeln stehen schon in `ReferenceRules`, die übrigen eigenen
    Regeln ließen sich ebenso vom Schema-Teil trennen. `ElementTranslator` liegt nach seiner
    Aufteilung bei 73. `TranslationContext` gilt ebenfalls als „God Class“.
  - `PlantUmlPrinter.printClass` hat eine kognitive Komplexität von 19, eins unter der Schranke;
    die nächste Erweiterung dort sollte die Methode zuerst teilen.
  - Kognitive Komplexität über 10 außerdem bei `Naming.singular` (16), `Aas2CdCli.run` (15),
    `ReferenceRules.walk` (14), `CliArguments.parse`, `ObjectDiagramBuilder.list`,
    `PlantUmlPrinter.printAssociation` (je 12), `ReferenceRules.modelKeys`, `InputChecker.list`
    und `InputChecker.elementPath` (je 11).
  - Zyklomatische Komplexität 12–13 bei `ElementTranslator.list`, `InputChecker.list`,
    `AasLoader.load`, `CliArguments.parse`, `Aas2CdCli.run`, `InstanceValues.anyValue` und
    `ObjectDiagramBuilder.element`.
  - „Too many methods“ bei `CdModel`, `TranslationContext`, `ElementTranslator`, `InputChecker`,
    `ReferenceRules`, `CdPrinter`, `PlantUmlPrinter`, `AasJson`, `Aas2CdCli`,
    `ObjectDiagramBuilder` und `OdContext`.
- [ ] **Jar-Größe.** Das CLI-Jar ist durch Apache POI, AAS4J und MontiCore ca. 76 MB groß; nicht
  benötigte Abhängigkeiten ausschließen (shade `minimizeJar`, prüfen).
