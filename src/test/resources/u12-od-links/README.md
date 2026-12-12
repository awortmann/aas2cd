# U12: OdLinks

Testklasse: [`OdLinksTest`](../../java/de/wortmann/aas2cd/OdLinksTest.java), geprüfte Klasse:
[`OdLinks`](../../../main/java/de/wortmann/aas2cd/OdLinks.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

Unit-Test ohne Eingabedateien: Das Klassendiagramm wird im Test von Hand gebaut, AAS-Elemente
stehen als kleine JSON-Bausteine im Test.

## Eingabe

Klassen `Machine` (Attribut `manual`), `Axis`, `Controller` und die Shell-Klasse von
`urn:aas:1`; Assoziationen `Machine -> (activeAxis) Axis`, `controlledBy: Axis ->
(controlledBy) Controller` und `Shell -> (machine) Machine`. Die Objekte `machine`, `axis` und
`controller` sind unter den Pfaden von Submodel `urn:sm:1` und seinen Collections registriert.

## Fälle

| Fall | geprüft |
|---|---|
| Referenz wird Link | auflösbare ModelReference mit Assoziation ergibt einen Link mit deren Rolle |
| Ziel nicht in den Instanzen | Hinweis statt Link; ExternalReference wird nicht aufgelöst |
| Referenz als Text | ohne Assoziation wird die Referenz Text, wenn die Klasse ein solches Attribut hat; ohne Wert nichts |
| Referenzliste | auflösbare Elemente werden Links der Assoziation zu ihrer Klasse (auch mit nummerierter Rolle `documents2`), die übrigen Listenwerte des `<<reference>>`-Attributs; ein Ziel ohne passende Assoziation ergibt einen Hinweis, ein Element ohne Wert wird übergangen |
| Referenzliste ohne Textattribut | ein nicht auflösbares Element ohne `<<reference>>`-Attribut ergibt denselben Hinweis wie eine einzelne Referenz |
| Relation wird Link | Link der Assoziation mit dem Namen der Relation |
| Relation ohne Assoziation oder Ende | fehlende Assoziation ergibt einen Hinweis; ein Ende ohne Objekt (Platzhalter in Templates) wird still übergangen |
| Shell | Objekt mit Links nur zu Instanz-Submodels; Templates und unbekannte Submodels werden nicht verknüpft; ohne Instanz-Submodel oder ohne Shell-Klasse entsteht kein Objekt |
