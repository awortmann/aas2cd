# T49: Multiplizität von Listen

Testmethode: `listMultiplicity` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Eine SubmodelElementList von Collections oder Entities wird eine Komposition zur gemeinsamen
Elementklasse. Sie ist `[1..*]`, wenn die Liste Pflicht ist und Elemente hat, sonst `[*]`. Bis
0.6.0 zählte ein Listenelement ohne eigenen Kardinalitäts-Qualifier als „darf fehlen“; dadurch
wurde fast jede Liste `[*]`, auch eine mit `SMT/Cardinality = OneToMany`. Der Test sichert die
Korrektur ab: Ein Element ohne Qualifier sagt nichts über die Liste aus.

## Eingabe

`listen.json`: Submodel-Template `Storage` mit fünf Listen von Collections, jedes Element mit
eigener semanticId (eine Elementklasse je Liste).

| Liste | Qualifier der Liste | Elemente |
|---|---|---|
| `Boxes` | `OneToMany` | ein Element ohne Qualifier |
| `Pallets` | keiner (gilt als 1) | ein Element ohne Qualifier |
| `Crates` | `ZeroToMany` | ein Element ohne Qualifier |
| `Bins` | `OneToMany` | ein Element mit Qualifier `ZeroToMany` |
| `Trays` | `OneToMany` | keine (Warnung `empty-list`) |

## Erwartung

- `composition Storage -> (boxes) Box [1..*] {ordered};`
- `composition Storage -> (pallets) Pallet [1..*] {ordered};`
- `composition Storage -> (crates) Crate [*] {ordered};`
- `composition Storage -> (bins) Bin [*] {ordered};`
- `composition Storage -> (trays) Tray [*] {ordered};` (Elementklasse ohne Member, Kommentar
  „members unknown“)
