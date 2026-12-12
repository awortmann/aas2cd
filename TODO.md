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

- [ ] **Metamodell V3.1.** AAS4J 1.0.5 implementiert V3.0. V3.1-Dateien werden nur gelesen,
  solange sie keine neuen Konstrukte enthalten. Umstieg auf AAS4J 2.x/3.x und eigene Tests.
- [ ] **Supplementary Files** in AASX-Paketen (Bilder, PDFs) werden ignoriert; denkbar wären
  Verweise im Diagramm.
- [ ] **AAS-Server als Quelle.** Modelle direkt über die AAS-API (IDTA 01002, z. B. Eclipse
  BaSyx) laden statt aus Dateien.
- [ ] **Verzeichnisse als Eingabe.** Alle `.json`, `.xml` und `.aasx` eines Ordners in ein
  Diagramm übersetzen.

## 4. Ausgabe und Weiterverarbeitung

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

## 5. Qualität und Betrieb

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
- [ ] **Verbleibende PMD-Befunde** (gemessen nach 0.3.0). `ElementTranslator` hat eine
  Gesamtkomplexität von 96 und ist damit der nächste Kandidat für eine Aufteilung (Schranke 120),
  etwa Shells und Asset-Informationen in eine eigene Klasse. „Too many methods“ bei `CdModel`,
  `TranslationContext`, `ElementTranslator`, `CdPrinter`, `AasJson`, `Aas2CdCli`,
  `ObjectDiagramBuilder` und `OdContext`; `TranslationContext` als „God Class“; zyklomatische
  Komplexität 12–13 bei `ElementTranslator.list`, `CliArguments.parse`,
  `InstanceValues.anyValue` und `ObjectDiagramBuilder.element` (Schranke 15);
  `Naming.singular` mit kognitiver Komplexität 16.
- [ ] **Jar-Größe.** Das CLI-Jar ist durch Apache POI, AAS4J und MontiCore ca. 70 MB groß; nicht benötigte
  Abhängigkeiten ausschließen (shade `minimizeJar`, prüfen).
