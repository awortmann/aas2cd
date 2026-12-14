/**
 * aas2cd translates models of the Asset Administration Shell (AAS V3.0; JSON, XML, AASX) into
 * UML/P class diagrams in CD4Code and validates them with MontiCore.
 *
 * <p>Pipeline: {@link de.wortmann.aas2cd.AasLoader} reads an input file into the JSON
 * tree of the AAS metamodel, {@link de.wortmann.aas2cd.AasToCdTranslator} translates
 * one or more such trees into the intermediate model
 * {@link de.wortmann.aas2cd.model.CdModel},
 * {@link de.wortmann.aas2cd.CdPrinter} renders it as CD4Code (and
 * {@link de.wortmann.aas2cd.PlantUmlPrinter} as PlantUML), and
 * {@link de.wortmann.aas2cd.CdValidator} checks the result. The command line
 * {@link de.wortmann.aas2cd.Aas2CdCli} connects these steps.
 *
 * <p>Internally, the translator creates a {@code TranslationContext} per run and delegates to
 * the {@code ElementTranslator}, {@code ShellTranslator}, {@code OperationTranslator},
 * {@code RelationshipTranslator} and {@code EnumBuilder}. Further
 * package-private helpers: {@code CliArguments} (command line), {@code AasJson} (access to the
 * JSON tree), {@code Naming} (identifier rules), {@code ValueTypes} (XSD types),
 * {@code Qualifiers} (template qualifiers) and {@code ConceptDescriptions} (IEC 61360 data).
 */
package de.wortmann.aas2cd;
