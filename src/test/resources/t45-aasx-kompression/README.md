# T45: AASX mit hoher Kompression und Zip-Bombe

Testmethode: `aasxCompressionLimits` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

AAS4J öffnet AASX-Pakete mit Apache POI. POI lehnt jeden Teil als Zip-Bombe ab, der stärker als
1:100 komprimiert ist (Verhältnis komprimiert zu entpackt unter 0,01). Daran scheiterte das
offizielle IDTA-Beispiel `IDTA 02006-4-0_Example_Digital Nameplate.aasx`: Sein CE-Logo wächst
von 27 KB auf 3 MB (0,009). aas2cd erlaubt jetzt bis 1:1000 (0,001) und begrenzt dafür jeden
entpackten Teil auf 256 MiB. Echte Zip-Bomben bleiben abgelehnt.

## Eingabe

Beide Pakete sind Kopien von `contact-1-0-4.aasx` aus T12 mit einem zusätzlichen Teil, der nicht
zum AAS-Modell gehört. Erzeugt werden sie mit [`erzeugen.py`](erzeugen.py).

| Datei | zusätzlicher Teil | Verhältnis |
|---|---|---|
| `kompression-hoch.aasx` | `aasx/files/pattern.xml`: 3 MB, alle 400 Bytes ein Zufallsbyte, sonst Nullen | 0,0086 (1:117) |
| `zip-bombe.aasx` | `aasx/files/zeros.xml`: 20 MB Nullen | 0,00097 (1:1030) |

## Erwartung

- `kompression-hoch.aasx` wird gelesen. Das Klassendiagramm ist gültig und hat dieselbe Normalform
  wie das von `contact-1-0-4.aasx`. Vorher: `Zip bomb detected!`.
- `zip-bombe.aasx` wird abgelehnt: `zip-bombe.aasx: cannot read AASX: Zip bomb detected! …`
  (in der Kommandozeile Exit-Code 3).
- Nach dem Laden gelten in POI die Grenzen von `AasLoader`: `MIN_INFLATE_RATIO` = 0,001 und
  `MAX_ENTRY_SIZE` = 256 MiB.
