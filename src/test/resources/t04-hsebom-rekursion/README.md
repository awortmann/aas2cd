# T4: HSEBoM 1.1.2, rekursive Entities

Testmethode: `recursiveEntitiesBecomeSelfComposition` in [`AasToCdTranslatorTest`](../../java/de/wortmann/aas2cd/AasToCdTranslatorTest.java)  
Übersicht aller Testfälle: [../README.md](../README.md)

## Zweck

Prüft die Identifikation über die semanticId bei Rekursion und den Umgang mit
Relationen, deren Enden sich nicht auflösen lassen.

## Eingabe

`hsebom-1-1-2.json`: IDTA 02011-1-1-2 (Hierarchical Structures enabling Bills of Material),
unverändert aus [admin-shell-io/submodel-templates](https://github.com/admin-shell-io/submodel-templates), Ordner `published/`.

- Entity *EntryNode* enthält Entities *Node*.
- Diese enthalten wiederum *Node* mit **derselben** semanticId.
- Die RelationshipElements *SameAs*, *IsPartOf* und *HasPart* zeigen auf den Platzhalter
  `https://admin-shell.io/SMT/General/IntentionallyEmpty`.

## Erwartung

| Abbildungsregel | erwartete CD4Code-Zeile |
|---|---|
| verschachtelte Entities mit gleicher semanticId → Selbstkomposition | `composition Node -> (node) Node [*];` |
| `OneToMany` → `[1..*]` | `composition EntryNode -> (node) Node [1..*];` |
| `xs:unsignedLong`, `ZeroToOne` → `Optional<Long>` | `Optional<Long> bulkCount;` |
| Relation mit nicht auflösbaren Enden → Kommentar + Hinweis | Kommentar mit `relationship HasPart` |
