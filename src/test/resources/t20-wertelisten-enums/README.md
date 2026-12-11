# T20: Wertelisten werden Enums

Testmethode: `valueListsBecomeEnums` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft, dass Properties mit festen Werten zu Enums werden:

- **Quellen der Werte:** die IEC-61360-Werteliste (`valueList`) der Concept Description, sonst der
  Qualifier `FormChoices` (Werte getrennt durch `;`).
- **Konstantennamen:** UPPER_SNAKE_CASE. Weicht ein Name vom Originalwert ab, steht der
  Originalwert als Kommentar über dem Enum.
- **Zusammenführen:** Wie Klassen werden Enums über die semanticId zusammengeführt. Ihre
  Konstanten sind die Vereinigung aller Werte.
- **Boolean:** Boolean-Properties bleiben `boolean`, auch mit `FormChoices: True;False`.
- **Weitere Verwendung:** Das Enum wird auch für Listen von Properties und für Operationsparameter
  mit derselben semanticId verwendet.

## Eingabe

| Datei | Herkunft | Inhalt |
|---|---|---|
| `enums.json` | selbst erstellt | siehe unten |
| `hsebom-1-1-2.json` | IDTA 02011-1-1-2, unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/` | Property `ArcheType` mit `FormChoices: Full;OneDown;OneUp` |

`enums.json` enthält die Submodelle *ServiceRequest* und *ServiceRequest2*:

- `Priority`: Werteliste `Low, Medium, Very high, High, Low`. Der doppelte Wert `Low` ist Absicht.
- `Mode`: `FormChoices: Auto;Manual;Semi-Auto`
- `Enabled` (`xs:boolean`): `FormChoices: True;False`
- `Code`: Werteliste `a-b, a b, 5 axis, OneDown, in progress`. Sie prüft Trennzeichen, Kollisionen,
  führende Ziffern und CamelCase.
- SML `Priorities` von Properties mit der semanticId von `Priority`
- Operation `Escalate` mit dem Parameter `NewPriority` (semanticId von `Priority`)
- In *ServiceRequest2*: `Priority` mit einer eingebetteten Werteliste `Low, Critical`

## Erwartung

| Fall | erwartete CD4Code-Zeilen |
|---|---|
| Attribut mit Enum-Typ | `<<semanticId="urn:example:cd:Priority", preferredName="Priority">> Priority priority;` |
| Vereinigung aller Werte, ein einziges Enum | `enum Priority { LOW, MEDIUM, VERY_HIGH, HIGH, CRITICAL; }` (genau einmal) |
| Originalwert als Kommentar | `// Priority: VERY_HIGH = "Very high"` |
| Liste und Operationsparameter | `List<Priority> priorities;`, `void escalate(Priority newPriority);` |
| FormChoices | `Mode mode;`, `enum Mode { AUTO, MANUAL, SEMI_AUTO; }` |
| Boolean bleibt Boolean | `boolean enabled;`, kein `enum Enabled` |
| Namensbildung | `enum Code { A_B, A_B_2, _5_AXIS, ONE_DOWN, IN_PROGRESS; }` |
| IDTA-Template | `ArcheType archeType;`, `enum ArcheType { FULL, ONE_DOWN, ONE_UP; }` |

Beide Diagramme sind gültiges CD4Code.
