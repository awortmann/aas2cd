# U24: ReferenceRules

Testklasse: [`ReferenceRulesTest`](../../java/de/wortmann/aas2cd/ReferenceRulesTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

`ReferenceRules` prüft für den `InputChecker` die Constraints des Metamodells an Referenzen
(IDTA-01001-3-1, AASd-121 bis AASd-128) und an der `externalSubjectId` von Specific Asset Ids
(AASd-133). Als Referenz gilt jedes JSON-Objekt mit `type` und einem Array `keys`. Die Regeln
folgen den formalen Invarianten von aas-core-meta (`v3_1.py`). Die Tests prüfen jede Regel mit
gültigen und ungültigen Referenzen, die Reihenfolge der Regeln für den ersten Schlüssel und die
Fundorte von Referenzen.

## Eingabe

Kleine JSON-Bäume im Test, keine Dateien. Die Befunde werden als `Regel JSON-Pointer`
verglichen.

## Erwartung

| Test | erwartet |
|---|---|
| externe Referenzen `GlobalReference` und `GlobalReference` → `FragmentReference`; Modellreferenzen auf Shell, Concept Description, Property in einer Collection, Element einer Liste mit Index `12` und `+3`, Fragment einer File und eines Blob | kein Befund |
| Modellreferenz, die mit `Property` beginnt; dieselbe als externe Referenz | `AASd-121` (nicht zusätzlich `AASd-123`); bei der externen Referenz `AASd-121` und `AASd-124` |
| externe Referenz, die mit `Submodel` beginnt | `AASd-122` |
| Modellreferenz, die mit `GlobalReference` beginnt | `AASd-123` |
| externe Referenz, die mit `Submodel` endet | `AASd-124` |
| Modellreferenz `Submodel` → `Submodel` → `GlobalReference` | zweimal `AASd-125` |
| `FragmentReference` als dritter von vier Schlüsseln; `FragmentReference` nach einer `Property` | `AASd-126`; `AASd-127` |
| nach einer `SubmodelElementList` der Wert `P` bzw. `-1`; Liste als letzter Schlüssel | je `AASd-128` am `value` des Schlüssels; kein Befund |
| unbekannter Schlüsseltyp `Sumbodel`; leere `keys` | kein Befund (das Schema meldet beides); über den `InputChecker` ist eine leere `keys`-Liste ein Fehler `schema` mit `reference without keys; the metamodel requires at least one key` |
| `referredSemanticId` in einer `semanticId`; Specific Asset Ids einer Shell und einer Entity mit `ExternalReference` bzw. `ModelReference` | `AASd-123` am inneren Schlüssel; `AASd-133` genau für die beiden Modellreferenzen |
