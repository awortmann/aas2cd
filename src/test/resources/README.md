# Testfälle

Jeder Testfall hat einen eigenen Ordner mit seinen Eingabedateien und einer `README.md`, die
Zweck, Eingabe, Ablauf und erwartetes Ergebnis beschreibt. Es gibt zwei Arten:

- **Ende-zu-Ende-Tests T1 bis T49** in
  [`AasToCdTranslatorTest`](../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java): übersetzen
  ganze AAS-Modelle und prüfen das Ergebnis.
- **Unit-Tests U1 bis U24**, je eine Testklasse pro geprüfter Klasse (`<Klasse>Test`): prüfen
  einzelne Hilfsklassen mit kleinen, im Test stehenden JSON-Bausteinen, auch Grenzfälle, die in
  keinem IDTA-Template vorkommen. Ihre Ordner enthalten nur die README.

Ausführen mit `mvn test` (407 Testläufe). Die Testberichte zeigen die Kennungen T1 bis T49 und
U1 bis U24.

## Prüfprinzip

Jeder Test übersetzt AAS-Modelle mit `AasLoader` und `AasToCdTranslator`, gibt das Ergebnis mit
dem `CdPrinter` als CD4Code-Text aus und prüft es auf drei Arten:

- **Gültigkeit** (`assertValid`): Der Text muss die MontiCore-Prüfkette fehlerfrei passieren.
  Das umfasst Parser, After-Parse-Trafo, Symboltabelle samt Typauflösung und die Default-CoCos
  von CD4Code.
- **Inhalt** (`assertContains`): Bestimmte CD4Code-Zeilen müssen wörtlich vorkommen. Damit wird
  jede Abbildungsregel aus der [README](../../../README.md#abbildung) gezielt geprüft.
- **Gleichheit** (`assertSameDiagram`): Zwei Diagramme müssen in ihrer Normalform
  übereinstimmen, also bis auf die Reihenfolge gleich sein. So werden XML und AASX gegen JSON
  verglichen.

Dateien, die mehrere Testfälle brauchen, liegen in jedem dieser Ordner als Kopie. Git speichert
identische Dateien nur einmal.

## Übersicht

| Test | Ordner | Thema | Eingabeformate |
|---|---|---|---|
| T1 | [t01-gueltig-je-datei](t01-gueltig-je-datei/README.md) | jede Eingabedatei ergibt gültiges CD4Code | JSON |
| T2 | [t02-optionskombinationen](t02-optionskombinationen/README.md) | alle 16 Optionskombinationen gültig | JSON |
| T3 | [t03-nameplate-template](t03-nameplate-template/README.md) | Abbildungsregeln am Digital Nameplate 3.0.3 | JSON |
| T4 | [t04-hsebom-rekursion](t04-hsebom-rekursion/README.md) | rekursive Entities, Relationen mit Platzhalter-Enden | JSON |
| T5 | [t05-idta-platzhalter](t05-idta-platzhalter/README.md) | IDTA-Platzhalter `__00__` in Namen | JSON |
| T6 | [t06-instanzmodell-fraesmaschine](t06-instanzmodell-fraesmaschine/README.md) | alle übrigen Elementtypen an einer Fräsmaschine | JSON |
| T7 | [t07-merge-ueber-dateien](t07-merge-ueber-dateien/README.md) | gleiche semanticId über Dateien ergibt eine Klasse | JSON |
| T8 | [t08-ohne-merge](t08-ohne-merge/README.md) | `--no-merge` ergibt getrennte Klassen | JSON |
| T9 | [t09-validator-negativ](t09-validator-negativ/README.md) | Validator erkennt ungültige Diagramme | CD4Code |
| T10 | [t10-namensregeln](t10-namensregeln/README.md) | Namensregeln (Unit-Test) | – |
| T11 | [t11-xml-nameplate](t11-xml-nameplate/README.md) | XML ergibt dasselbe Diagramm wie JSON | XML, JSON |
| T12 | [t12-aasx-templates](t12-aasx-templates/README.md) | AASX ergibt dasselbe Diagramm wie JSON (3 Templates) | AASX, JSON |
| T13 | [t13-aasx-metamodell-v31](t13-aasx-metamodell-v31/README.md) | AASX-Pakete für Metamodell V3.1 | AASX |
| T14 | [t14-formaterkennung](t14-formaterkennung/README.md) | Formaterkennung am Inhalt, Fehlermeldungen | JSON, XML, AASX, defekt |
| T15 | [t15-gemischte-formate](t15-gemischte-formate/README.md) | JSON, XML und AASX in einem Diagramm | JSON, XML, AASX |
| T16 | [t16-kommandozeile](t16-kommandozeile/README.md) | Kommandozeile und Exit-Codes | AASX |
| T17 | [t17-operationen-time-series](t17-operationen-time-series/README.md) | Operationen des IDTA-Templates Time Series Data werden Methoden | JSON |
| T18 | [t18-operationen-signaturen](t18-operationen-signaturen/README.md) | alle Regeln der Abbildung Operation → Methode | JSON |
| T19 | [t19-iec61360](t19-iec61360/README.md) | IEC 61360: Einheit, Datentyp, Definition | JSON |
| T20 | [t20-wertelisten-enums](t20-wertelisten-enums/README.md) | Wertelisten und FormChoices werden Enums | JSON |
| T21 | [t21-qualifier](t21-qualifier/README.md) | Qualifier als Stereotype, ignorierte Qualifier | JSON |
| T22 | [t22-capability-event](t22-capability-event/README.md) | Capability, BasicEventElement als Klasse, annotierte Relation | JSON |
| T23 | [t23-listen-von-listen](t23-listen-von-listen/README.md) | Listen von Listen, auch als Werte im Objektdiagramm | JSON |
| T24 | [t24-plantuml](t24-plantuml/README.md) | PlantUML-Ausgabe und `--plantuml` | JSON |
| T25 | [t25-translator-wiederverwendung](t25-translator-wiederverwendung/README.md) | ein Translator für mehrere Diagramme | JSON |
| T26 | [t26-aasx-json-teil](t26-aasx-json-teil/README.md) | AASX-Pakete mit JSON- statt XML-Teil | AASX (JSON-Teil), JSON |
| T27 | [t27-description-displayname](t27-description-displayname/README.md) | description und displayName der Elemente | JSON |
| T28 | [t28-plantuml-detail](t28-plantuml-detail/README.md) | ausführliche PlantUML-Ausgabe (`--plantuml-detail`) | JSON |
| T29 | [t29-svg](t29-svg/README.md) | SVG-Ausgabe (`--svg`) | JSON |
| T30 | [t30-template-instanz](t30-template-instanz/README.md) | Templates bestimmen den Typ, Instanzen werden geprüft | JSON |
| T31 | [t31-objektdiagramm](t31-objektdiagramm/README.md) | Objektdiagramm der Instanzwerte, geprüft mit MontiCore und aas2cd | JSON |
| T32 | [t32-objektdiagramm-cli](t32-objektdiagramm-cli/README.md) | Objektdiagramm auf der Kommandozeile (`--od`, `--no-od`, Standard) | JSON |
| T33 | [t33-objektdiagramm-operation-event](t33-objektdiagramm-operation-event/README.md) | Operationen als Kommentar, Events als Objekte, Konformität verschachtelter Listen | JSON |
| T34 | [t34-relationen-platzhalter](t34-relationen-platzhalter/README.md) | Relationen mit Platzhalter-Enden: Strukturregel, eindeutige Assoziationsnamen | JSON |
| T35 | [t35-fachliche-angaben](t35-fachliche-angaben/README.md) | IEC-61360-Namen, Symbol, levelType; valueId; contentType; supplementalSemanticIds; Asset-Informationen; AllowedValue als Enum | JSON |
| T36 | [t36-objektdiagramm-grafik](t36-objektdiagramm-grafik/README.md) | Objektdiagramm als PlantUML und SVG (`--od-plantuml`, `--od-svg`) | JSON |
| T37 | [t37-ziffer-am-anfang](t37-ziffer-am-anfang/README.md) | idShorts mit Ziffer oder Unterstrich am Anfang ergeben gültige Namen (`221-412` → `N221_412`) | JSON |
| T38 | [t38-leere-instanzwerte](t38-leere-instanzwerte/README.md) | leere Instanz-Elemente ohne Kardinalitäts-Qualifier sind optional; Grenzen der Regel (Qualifier, Template, Instanz mit Template, Zusammenführen) | JSON |
| T39 | [t39-operationen-valueid](t39-operationen-valueid/README.md) | `valueId` in Ergebnisklassen von Operationen hängt vom Submodel der Operation ab | JSON |
| T40 | [t40-pdf](t40-pdf/README.md) | Klassen- und Objektdiagramm als PDF (`--pdf`, `--od-pdf`), kompakt und ausführlich, deterministisch | JSON |
| T41 | [t41-stil-uml](t41-stil-uml/README.md) | Klassen- und Objektdiagramm im Stil UML (`--plantuml-style uml`) als PlantUML, SVG und PDF | JSON |
| T42 | [t42-od-referenzlisten](t42-od-referenzlisten/README.md) | Listen von ReferenceElements und RelationshipElements im Objektdiagramm: Links und Listenwerte statt Auslassung | JSON |
| T43 | [t43-od-zahlenbereiche](t43-od-zahlenbereiche/README.md) | Zahlen außerhalb des Bereichs ihres CD4Code-Typs bleiben Text und werden gemeldet | JSON |
| T44 | [t44-metamodell-v31](t44-metamodell-v31/README.md) | Metamodell V3.1: `Role`, optionale `entityType`, `contentType` und Relationsenden, idShort von Listenelementen, Standardwert von `orderRelevant`; JSON, XML und AASX gleich | JSON, XML, AASX |
| T45 | [t45-aasx-kompression](t45-aasx-kompression/README.md) | AASX mit stark komprimiertem Teil (1:117) wird gelesen, eine Zip-Bombe (1:1030) weiter abgelehnt | AASX |
| T46 | [t46-metamodell-v2](t46-metamodell-v2/README.md) | Eingaben für Metamodell V1.0 und V2.0 werden mit klarer Meldung und Exit-Code 3 abgewiesen | JSON, XML, AASX |
| T47 | [t47-korrekturen-zusammenfuehren](t47-korrekturen-zusammenfuehren/README.md) | Link bei nummerierter Relationsrolle, ein `entityType` bei zusammengeführten Entities, „members unknown“ unabhängig von der Reihenfolge, Range-Listen im Objektdiagramm | JSON |
| T48 | [t48-eingabepruefung](t48-eingabepruefung/README.md) | Prüfung der AAS-Eingabe: Schema, Constraints (auch einer Referenz), Werte, Syntaxfehler mit Zeile und Spalte; `--strict` und `--no-input-check` | JSON, XML, AASX |
| T49 | [t49-listen-multiplizitaet](t49-listen-multiplizitaet/README.md) | Multiplizität von Listen von Collections: `[1..*]` bei Pflichtlisten mit Elementen, auch ohne Qualifier an den Elementen | JSON |

## Unit-Tests

| Test | Ordner | geprüfte Klasse | Thema |
|---|---|---|---|
| U1 | [u01-naming](u01-naming/README.md) | `Naming` | Typ-, Member- und Enum-Namen, Singular von Listennamen |
| U2 | [u02-qualifiers](u02-qualifiers/README.md) | `Qualifiers` | Kardinalität, FormChoices, AllowedValue-Alternativen, Stereotype aus Qualifiern |
| U3 | [u03-concept-descriptions](u03-concept-descriptions/README.md) | `ConceptDescriptions` | IEC-61360-Angaben (auch Namen, Symbol, levelType), Vorrang eingebetteter Data Specifications |
| U4 | [u04-cli-arguments](u04-cli-arguments/README.md) | `CliArguments` | Optionen, Standardwerte, Hilfe, Version, Aufruffehler |
| U5 | [u05-plantuml-printer](u05-plantuml-printer/README.md) | `PlantUmlPrinter` | kompakte und ausführliche PlantUML-Ausgabe |
| U6 | [u06-od-literals](u06-od-literals/README.md) | `OdLiterals` | Schreibweise der Werte im Objektdiagramm |
| U7 | [u07-operation-values](u07-operation-values/README.md) | `OperationValues` | Kommentar mit den Werten einer Operation |
| U8 | [u08-instance-values](u08-instance-values/README.md) | `InstanceValues` | was als Instanzwert zählt |
| U9 | [u09-cd-model](u09-cd-model/README.md) | `CdModel` | Kapselung des Zwischenmodells: Invarianten und Struktur |
| U10 | [u10-od-context](u10-od-context/README.md) | `OdContext` | Objektnamen, Zuordnung zu Attributen und Kompositionen, Werte mit Hinweisen |
| U11 | [u11-od-list-values](u11-od-list-values/README.md) | `OdListValues` | Listen von Listen, Objekte in inneren Listen |
| U12 | [u12-od-links](u12-od-links/README.md) | `OdLinks` | Links aus Referenzen, Relationen und Shells |
| U13 | [u13-od-conformance](u13-od-conformance/README.md) | `OdConformance` | Konformität des Objektdiagramms |
| U14 | [u14-enum-builder](u14-enum-builder/README.md) | `EnumBuilder` | Wertelisten zu Enums |
| U15 | [u15-placeholder-ends](u15-placeholder-ends/README.md) | `PlaceholderEnds` | Platzhalter erkennen, Enden von Relationen ableiten |
| U16 | [u16-od-plantuml-printer](u16-od-plantuml-printer/README.md) | `OdPlantUmlPrinter` | Objektdiagramm als PlantUML, kompakt und ausführlich |
| U17 | [u17-svg-renderer](u17-svg-renderer/README.md) | `SvgRenderer` | SVG-Ausgabe; Sicherheitsprofil `SANDBOX` verhindert `!include` und `%getenv` |
| U18 | [u18-diagram-renderer](u18-diagram-renderer/README.md) | `DiagramRenderer` | SVG und PDF; deterministisches PDF mit Text; Sicherheitsprofil auch für PDF; Hinweise zu großen Seiten und fehlenden Zeichen |
| U19 | [u19-xml-defaults](u19-xml-defaults/README.md) | `XmlDefaults` | `orderRelevant = true` in XML-Listen ohne Angabe; vorhandene Werte, fehlerhaftes XML und DTDs bleiben unverändert |
| U20 | [u20-metamodel-version](u20-metamodel-version/README.md) | `MetamodelVersion` | Merkmale von V2.0 in JSON, XML-Namespaces von V1.0/V2.0; V3-Eingaben bleiben unberührt |
| U21 | [u21-xsd-values](u21-xsd-values/README.md) | `XsdValues` | Werte gegen ihren XSD-Datentyp, Wertebereiche, Datum, Vergleich von Zahlen |
| U22 | [u22-input-positions](u22-input-positions/README.md) | `InputPositions` | Zeile und Spalte je JSON-Pointer in JSON und XML |
| U23 | [u23-input-checker](u23-input-checker/README.md) | `InputChecker`, `InputSchema`, `InputFinding` | jede Regel der Eingabeprüfung, Typauswahl des Schemas, Elementpfade, Ladefehler |
| U24 | [u24-reference-rules](u24-reference-rules/README.md) | `ReferenceRules` | Schlüsselketten von Referenzen (AASd-121 bis AASd-128), `externalSubjectId` (AASd-133), Fundorte von Referenzen |

## Nicht abgedeckt

- Darstellung des SVG im Browser (geprüft werden Struktur und Texte des SVG, nicht das Layout)
