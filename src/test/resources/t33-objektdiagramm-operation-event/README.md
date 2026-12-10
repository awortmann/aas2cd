# T33: Operationen und Events im Objektdiagramm

Testmethode: `operationsAndEventsInObjectDiagram` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft, wie Instanzwerte von Operationen und Events ins Objektdiagramm kommen, und die
Konformitätsprüfung verschachtelter Listen:

- **Operation:** Ein Objektdiagramm zeigt Zustände, keine Aufrufe. Die Werte der Variablen
  stehen deshalb als Kommentar im Objekt des Besitzers, in der Form
  `name(eingabe = wert, …) : ausgabe = wert, …`. inoutput-Variablen stehen auf beiden Seiten.
  Eine Operation ohne Variablenwerte erzeugt keinen Kommentar.
- **BasicEventElement:** wird ein Objekt der Event-Klasse (siehe T22) mit Komposition vom
  Besitzer. Richtung und Zustand werden Enum-Konstanten, `lastUpdate` (`xs:dateTime`) und die
  Intervalle (`xs:duration`) bleiben Zeichenketten. OD4Development kennt keine Datumsliterale.
- **Konformität verschachtelter Listen (Negativtest):** Ein von Hand gebautes Objekt mit falsch
  geschachtelten Listen und einem Objekt der falschen Klasse muss die passenden Hinweise ergeben.

## Eingabe

`drill-instance.json` (selbst erstellt), Submodel *Drill* mit `kind = Instance`:

- Property `Speed` = 1200 (`xs:double`)
- Operation `StartProgram`: Eingabe `Program` = "P1", inoutput `Counter` = 3, Ausgabe
  `Accepted` = true
- Operation `Reset` ohne Variablen
- BasicEventElement `SpeedChanged`: observed `Speed`, direction `output`, state `on`,
  messageTopic `drill/speed`, lastUpdate `2026-12-10T08:15:00Z`, minInterval `PT1S`

Für den Negativtest dient das Klassendiagramm von `lists-instance.json` aus T23.

## Erwartung

| Fall | erwartete Ausgabe |
|---|---|
| Methode im Klassendiagramm | `<<inout="Counter">> StartProgramResult startProgram(String program, int counter);` |
| Operation im Objektdiagramm | `// startProgram(program = "P1", counter = 3) : accepted = true, counter = 3` als erste Zeile im Objekt `drill` |
| Operation ohne Werte | kein Kommentar `reset(` |
| Event-Objekt | `speedChanged:SpeedChanged { observed = "urn:example:sm:drill/Speed"; direction = EventDirection.OUTPUT; state = EventState.ON; messageTopic = "drill/speed"; lastUpdate = "2026-12-10T08:15:00Z"; minInterval = "PT1S"; }` |
| Komposition | `composition drill -> (speedChanged) speedChanged;` |
| Liste zu flach | Hinweis `geometry.matrix: single value for type List<List<Double>>` |
| falsche Klasse in Liste | Hinweis `geometry.polygons: object of class Geometry for type List<List<Point>>` |
| Einzelwert statt Liste | Hinweis `geometry.cube: single value for type List<List<List<Integer>>>` |

Klassen- und Objektdiagramm sind gültiges CD4Code bzw. OD4Development.
