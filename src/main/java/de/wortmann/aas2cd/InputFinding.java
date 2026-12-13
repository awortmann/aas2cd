package de.wortmann.aas2cd;

import java.util.Locale;

/**
 * A problem in an AAS input file: a violation of the metamodel's JSON schema, of one of its
 * constraints, or a value that does not fit its type. Findings carry the position in the input,
 * so that editors and the web app can mark the line.
 *
 * @param severity whether the input is wrong ({@link Severity#ERROR}) or only questionable
 * @param rule what was checked, e.g. {@code schema}, {@code AASd-022} or {@code value-type}
 * @param file name of the input file
 * @param pointer JSON pointer of the element or property in the environment, e.g.
 *     {@code /submodels/0/submodelElements/2/value}; empty for the whole input
 * @param element readable path of the element from idShorts, e.g. {@code Machine/Axes[1]/Speed};
 *     empty if the finding is not about an element
 * @param line line in the input file, from 1; 0 if unknown (AASX packages)
 * @param column column in the input file, from 1; 0 if unknown
 * @param message what is wrong, in English
 */
public record InputFinding(Severity severity, String rule, String file, String pointer,
    String element, int line, int column, String message) {

  /** How serious a finding is. */
  public enum Severity {
    /** The input violates the metamodel. */
    ERROR,
    /** The input is valid but questionable, or common tools write it although it is invalid. */
    WARNING
  }

  /**
   * Whether this finding is an error.
   *
   * @return true for {@link Severity#ERROR}
   */
  public boolean isError() {
    return severity == Severity.ERROR;
  }

  /**
   * The position as {@code file:line:column}, or the file alone if the line is unknown.
   *
   * @return the location
   */
  public String location() {
    if (line <= 0) {
      return file;
    }
    return file + ":" + line + (column > 0 ? ":" + column : "");
  }

  /**
   * The finding in the usual compiler format, e.g.
   * {@code warning: machine.json:12:9: Machine/Speed: value "fast" is not a valid xs:double
   * [value-type]}.
   *
   * @return one line of text
   */
  @Override
  public String toString() {
    return severity.name().toLowerCase(Locale.ROOT) + ": " + location() + ": "
        + (element.isEmpty() ? "" : element + ": ") + message + " [" + rule + "]";
  }
}
