# T43: Zahlen außerhalb des Zieltyps

Testmethode: `numbersOutOfRange` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Mehrere XSD-Typen werden auf CD4Code-Typen mit kleinerem Wertebereich abgebildet:
`xs:integer`, `xs:unsignedLong` und `xs:nonNegativeInteger` auf `long`, `xs:decimal` auf
`double`. Früher schrieb das Objektdiagramm zu große ganze Zahlen trotzdem als `long`-Wert,
ohne Hinweis. Beispiele aus den Grenzfällen des aas-core-Projekts:
`18446744073709551615` (`xs:unsignedLong`) und eine 70-stellige `xs:integer`. Jetzt bleibt
ein Wert außerhalb des Bereichs Zeichenkette und wird gemeldet, wie bisher schon `NaN` und `INF`.

## Eingabe

`limits.json`: Instanz-Submodel *Limits* mit Properties:

| Property | Typ | Wert |
|---|---|---|
| Count | `xs:int` | `42` |
| IntOverflow | `xs:int` | `2147483648` |
| LongMax | `xs:long` | `9223372036854775807` |
| UnsignedMax | `xs:unsignedLong` | `18446744073709551615` |
| HugeInteger | `xs:integer` | 70 Stellen |
| Ratio | `xs:double` | `1.5E2` |
| DoubleOverflow | `xs:double` | `1e400` |
| FloatOverflow | `xs:float` | `1e39` |
| NotANumber | `xs:double` | `NaN` |

## Erwartung

Klassen- und Objektdiagramm sind gültig. Werte im Objektdiagramm:

```
count = 42;
intOverflow = "2147483648";
longMax = 9223372036854775807;
unsignedMax = "18446744073709551615";
hugeInteger = "1234567890…";
ratio = 150;
doubleOverflow = "1e400";
floatOverflow = "1e39";
notANumber = "NaN";
```

Genau sechs Hinweise, für *intOverflow*, *unsignedMax*, *hugeInteger*, *doubleOverflow*,
*floatOverflow* und *notANumber*. Sie lauten etwa:
`limits.unsignedMax: value "18446744073709551615" does not fit type long; kept as string`.
