# TODO

Offene Features und Verbesserungen für aas2cd, grob nach Nutzen sortiert. Erledigtes steht in
der [README](README.md), die Abdeckung der Tests in
[src/test/resources/README.md](src/test/resources/README.md).

## 1. Übersetzung: Werte und Instanzen

- [ ] **Objektdiagramme (OD4A).** Bisher fallen alle Werte weg. Ein Objektdiagramm zum
  Klassendiagramm würde jede Shell, jedes Submodel und jede Collection als Objekt mit seinen
  Property-Werten zeigen. Erst damit wird die Übersetzung verlustfrei, und MontiCore könnte die
  Instanzen gegen das Klassendiagramm prüfen.
- [ ] **Template vs. Instanz (`kind`).** `Submodel.kind` (`Template`/`Instance`) wird ignoriert.
  Templates könnten den Typ, Instanzen die Objekte liefern.
- [ ] **Vererbung.** Instanzen und erweiterte Templates werden heute mit dem Template
  zusammengeführt. Alternativ: `extends` zwischen Template-Klasse und erweiterter Klasse, sowie
  `derivedFrom` von Shells als Vererbung zwischen Shell-Klassen.

## 2. Übersetzung: bisher ungenutzte Angaben

- [ ] **Beschreibungen der Elemente.** `description` und `displayName` der Elemente selbst werden
  nicht übernommen, nur die Definition aus der Concept Description. Sie könnten als Kommentar
  dienen, wenn es keine Concept Description gibt.
- [ ] **Weitere IEC-61360-Felder.** `preferredName`, `shortName`, `symbol` und `levelType`
  (min/nom/typ/max) werden ignoriert.
- [ ] **`supplementalSemanticIds`.** Nur die semanticId identifiziert Typen; die zusätzlichen
  semanticIds könnten als Stereotyp erscheinen oder beim Zusammenführen helfen.
- [ ] **`administration`** (Version, Revision) von Submodels und Shells als Stereotyp, z. B.
  `<<version="3.0">>`.
- [ ] **`extensions`** der Elemente werden ignoriert.
- [ ] **Asset-Informationen.** `globalAssetId`, `specificAssetIds` und `assetType` der Shell
  fehlen; nur `assetKind` wird übernommen.
- [ ] **Annotationen** von AnnotatedRelationshipElements werden nur gemeldet, nicht übersetzt.
  Möglich: Assoziationsklasse bzw. Hilfsklasse mit den Annotationen als Attributen.
- [ ] **Relationen in Templates.** Ihre Enden zeigen meist auf
  `…/SMT/General/IntentionallyEmpty` und bleiben Kommentare. Heuristik: Enden über die
  semanticId der Relation auflösen (z. B. bei HSEBoM `HasPart: Node → Node`).
- [ ] **ReferenceElements als Operationsparameter** werden zu `String`, nicht zu einer
  Referenz auf die Zielklasse.
- [ ] **`SMT/AllowedValue`** ist ein regulärer Ausdruck und bleibt Stereotyp. Einfache
  Alternativen wie `good | bad` könnten zusätzlich als Enum angeboten werden.
- [ ] **Data Specifications außer IEC 61360** werden ignoriert.

## 3. Eingabe

- [ ] **Metamodell V3.1.** AAS4J 1.0.5 implementiert V3.0. V3.1-Dateien werden nur gelesen,
  solange sie keine neuen Konstrukte enthalten. Umstieg auf AAS4J 2.x/3.x und eigene Tests.
- [ ] **AASX mit JSON-Teil.** AAS4J unterstützt das, getestet ist nur der XML-Teil (es fehlen
  Beispieldateien).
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
- [ ] **SVG direkt erzeugen.** Optional `--svg` über die PlantUML-Bibliothek (MIT-Lizenz, ca.
  10 MB, für manche Layouts Graphviz).
- [ ] **PlantUML ausführlicher.** Optional Stereotype mit Werten und Kommentare als Notizen.
- [ ] **Gradle-/Maven-Plugin** für den Einsatz in MontiCore-Generatorketten.

## 5. Qualität und Betrieb

- [ ] **CI.** GitHub Actions mit `mvn`, `mvn pmd:check` und Javadoc auf JDK 17 und 21.
- [ ] **Release.** Versionierung, ausführbares Jar als GitHub-Release, ggf. Maven Central.
- [ ] **Unit-Tests pro Klasse.** Bisher prüfen die 25 Testfälle die Übersetzung end-to-end; für
  `Naming`, `Qualifiers`, `ConceptDescriptions`, `CliArguments` und `PlantUmlPrinter` fehlen
  gezielte Unit-Tests.
- [ ] **Kapselung im Zwischenmodell.** `Attribute`, `Association` und `CdClass` haben öffentliche,
  veränderbare Felder (`baseType`, `card`, `rightCard`, `occurrences`). Setter mit Invarianten
  oder unveränderliche Builder wären robuster.
- [ ] **Verbleibende PMD-Befunde.** „Too many methods“ bei `CdModel`, `TranslationContext`,
  `ElementTranslator` und `CdPrinter`; `CliArguments.parse` und `ElementTranslator.list` mit
  zyklomatischer Komplexität 13.
- [ ] **PMD mit JDK 25.** PMD 7.7 liest die Klassendateien von JDK 25 nicht; auf eine neuere
  PMD-Version aktualisieren, sobald verfügbar.
- [ ] **Jar-Größe.** Das CLI-Jar ist durch Apache POI und AAS4J ca. 50 MB groß; nicht benötigte
  Abhängigkeiten ausschließen (shade `minimizeJar`, prüfen).
