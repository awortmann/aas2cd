package de.wortmann.aas2cd;

import java.util.Map;
import java.util.Set;

/** Mapping of the XSD value types of the AAS metamodel ({@code valueType}) to CD4Code types. */
final class ValueTypes {

  /** XSD types with a CD4Code counterpart; all others become {@code String}. */
  private static final Map<String, String> CD_TYPES = Map.ofEntries(
      Map.entry("xs:boolean", "boolean"),
      Map.entry("xs:int", "int"),
      Map.entry("xs:short", "int"),
      Map.entry("xs:byte", "int"),
      Map.entry("xs:unsignedShort", "int"),
      Map.entry("xs:unsignedByte", "int"),
      Map.entry("xs:integer", "long"),
      Map.entry("xs:long", "long"),
      Map.entry("xs:unsignedInt", "long"),
      Map.entry("xs:unsignedLong", "long"),
      Map.entry("xs:nonNegativeInteger", "long"),
      Map.entry("xs:positiveInteger", "long"),
      Map.entry("xs:nonPositiveInteger", "long"),
      Map.entry("xs:negativeInteger", "long"),
      Map.entry("xs:double", "double"),
      Map.entry("xs:decimal", "double"),
      Map.entry("xs:float", "float"),
      Map.entry("xs:date", "Date"),
      Map.entry("xs:dateTime", "Date"));

  /** XSD types whose CD4Code type is exactly as specific. */
  private static final Set<String> EXACT = Set.of(
      "xs:string", "xs:boolean", "xs:int", "xs:long", "xs:double", "xs:float");

  /** Not instantiable: static methods only. */
  private ValueTypes() {}

  /**
   * CD4Code type for an XSD value type; types without counterpart become {@code String}.
   *
   * @param valueType an XSD type, e.g. {@code xs:int}
   * @return the CD4Code type
   */
  static String cdType(String valueType) {
    return CD_TYPES.getOrDefault(valueType, "String");
  }

  /**
   * Whether {@link #cdType} loses information about the XSD type. The translator then records
   * the original type as stereotype {@code <<valueType="xs:...">>}.
   *
   * @param valueType an XSD type
   * @return true if the CD4Code type is less specific
   */
  static boolean isLossy(String valueType) {
    return !EXACT.contains(valueType);
  }
}
