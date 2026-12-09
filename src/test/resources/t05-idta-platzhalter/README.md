# T5: Contact Information 1.0.4, IDTA-Platzhalter

Testmethode: `idtaPlaceholdersAreStripped` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

IDTA-Templates kennzeichnen wiederholbare Elemente mit Zählern im idShort (`{00}`,
`__00__`). Diese dürfen nicht in Klassen- und Rollennamen auftauchen.

## Eingabe

`contact-1-0-4.json`: IDTA 02002-1-0-4, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/`. Enthält die SMC `IPCommunication__00__` mit
Cardinality `ZeroToMany`.

## Erwartung

```
composition ContactInformation -> (ipCommunication) IPCommunication [*];
```
