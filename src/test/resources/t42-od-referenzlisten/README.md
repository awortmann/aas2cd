# T42: Referenzlisten im Objektdiagramm

Testmethode: `referenceListsInObjectDiagram` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Im Klassendiagramm wird jedes Element einer Liste von ReferenceElements wie eine einzelne
Referenz übersetzt: Auflösbare Elemente werden Assoziationen zu ihrer Klasse, die übrigen ein
`<<reference>> List<String>`-Attribut. Das Objektdiagramm ließ diese Listen bisher ganz weg und
meldete jedes Element mit `list item of type ReferenceElement omitted`. In öffentlichen
IDTA-Beispielen betraf das 74 Elemente, etwa `RefersToEntities` und `TranslationOfEntities` in
Handover Documentation 2.0. Jetzt entstehen Links und Listenwerte. Listen von
RelationshipElements werden ebenfalls zu Links.

## Eingabe

`documentation.json`: Instanz-Submodel *Documentation* mit

- den Collections *Manual* und *Datasheet* (je mit *Title*),
- der Liste *RefersTo* von ReferenceElements: ModelReference auf *Manual*, ExternalReference auf
  `https://example.org/iso-4413`, ModelReference auf *Datasheet*, ein Element ohne Wert,
- der Liste *Replaces* von RelationshipElements: *Manual* → *Datasheet*.

## Erwartung

Klassendiagramm, unverändert: Die drei Arten von Elementen erhalten nummerierte Namen, weil sich
Manual und Datasheet als Ziele und der Text einen Namen teilen.

```
class Documentation {
  <<reference>> List<String> refersTo2;
}
association [*] Documentation -> (refersTo) Manual [*];
association [*] Documentation -> (refersTo3) Datasheet [*];
association replaces [*] Manual -> (replaces) Datasheet [*];
```

Objektdiagramm, gültig und ohne Hinweise:

```
documentation:Documentation {
  refersTo2 = ["https://example.org/iso-4413"];
};
link documentation -> (refersTo) manual;
link documentation -> (refersTo3) datasheet;
link manual -> (replaces) datasheet;
```

Das Element ohne Wert wird übergangen.
