package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The variable values of an AAS Operation in an instance, as text for a comment of the object
 * diagram. Objects have no invocations, so the values of the variables are documented next to
 * the owning object: {@code startProgram(program = "P1") : accepted = true}.
 */
final class OperationValues {

  /** Not instantiable: static methods only. */
  private OperationValues() {
  }

  /**
   * The values of an operation's variables as {@code name(in = v, ...) : out = v, ...}, or
   * {@code ""} if no variable has a value. Inoutput variables appear on both sides.
   *
   * @param operation the Operation element
   * @return the comment text, or {@code ""}
   */
  static String call(JsonNode operation) {
    List<String> in = variables(operation, "inputVariables");
    List<String> out = variables(operation, "outputVariables");
    List<String> inout = variables(operation, "inoutputVariables");
    if (in.isEmpty() && out.isEmpty() && inout.isEmpty()) {
      return "";
    }
    in.addAll(inout);
    out.addAll(inout);
    String call = memberName(text(operation, "idShort").orElse("operation")) + "("
        + String.join(", ", in) + ")";
    return out.isEmpty() ? call : call + " : " + String.join(", ", out);
  }

  /** {@code name = value} for the variables of one kind that have a value. */
  private static List<String> variables(JsonNode operation, String kind) {
    List<String> result = new ArrayList<>();
    for (JsonNode variable : operation.path(kind)) {
      JsonNode e = variable.path("value");
      variableValue(e).ifPresent(v ->
          result.add(memberName(text(e, "idShort").orElse("value")) + " = " + v));
    }
    return result;
  }

  /** The value of an operation variable in the notation of the comment, if it has one. */
  private static Optional<String> variableValue(JsonNode e) {
    return switch (modelType(e)) {
      case "Property" -> text(e, "value")
          .map(v -> isPlainLiteral(e) ? v : OdLiterals.quotedText(v));
      case "MultiLanguageProperty" -> AasJson.langStrings(e.path("value")).values().stream()
          .findFirst().map(OdLiterals::quotedText);
      case "File" -> text(e, "value").map(OdLiterals::quotedText);
      case "Range" -> e.hasNonNull("min") || e.hasNonNull("max")
          ? Optional.of(text(e, "min").orElse("") + ".." + text(e, "max").orElse(""))
          : Optional.empty();
      default -> {
        JsonNode children = e.path("value").isArray() ? e.path("value") : e.path("statements");
        yield ObjectDiagramBuilder.hasValues(children) ? Optional.of("...") : Optional.empty();
      }
    };
  }

  /** Whether a property value is printed unquoted: numbers and booleans. */
  private static boolean isPlainLiteral(JsonNode property) {
    String type = ValueTypes.cdType(text(property, "valueType").orElse("xs:string"));
    return switch (type) {
      case "int", "long", "double", "float", "boolean" -> true;
      default -> false;
    };
  }
}
