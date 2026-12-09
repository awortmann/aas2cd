package de.wortmann.aas2cd.model;

/**
 * Identity of a class or enum in a {@link CdModel}. AAS elements with the same key are merged
 * into one type. The factory methods give each kind of identity its own namespace, so that,
 * e.g., a semanticId can never collide with an element path.
 *
 * @param value the key in textual form, e.g. {@code sem:urn:example:cd:Axis}
 */
public record TypeKey(String value) {

  /**
   * Key of a type identified by its semanticId.
   *
   * @param semanticId the semanticId
   * @return {@code sem:<semanticId>}
   */
  public static TypeKey semantic(String semanticId) {
    return new TypeKey("sem:" + semanticId);
  }

  /**
   * Key of a type identified by the path of an element (used without semanticId).
   *
   * @param path the element path, e.g. {@code urn:sm|Axes|0}
   * @return {@code path:<path>}
   */
  public static TypeKey path(String path) {
    return new TypeKey("path:" + path);
  }

  /**
   * Key of the class of an asset administration shell.
   *
   * @param id the id of the shell
   * @return {@code aas:<id>}
   */
  public static TypeKey shell(String id) {
    return new TypeKey("aas:" + id);
  }

  /**
   * Key of the class of a submodel without semanticId.
   *
   * @param id the id of the submodel
   * @return {@code submodel:<id>}
   */
  public static TypeKey submodel(String id) {
    return new TypeKey("submodel:" + id);
  }

  /**
   * Key of a type the translator adds itself, such as {@code MultiLanguageText}.
   *
   * @param name name of the built-in type
   * @return {@code builtin:<name>}
   */
  public static TypeKey builtin(String name) {
    return new TypeKey("builtin:" + name);
  }

  /**
   * Key of the result class of an operation.
   *
   * @param owner key of the class containing the operation
   * @param operation idShort of the operation
   * @return {@code result:<owner>.<operation>}
   */
  public static TypeKey operationResult(TypeKey owner, String operation) {
    return new TypeKey("result:" + owner.value + "." + operation);
  }

  /**
   * Key of the enum of a property, derived from the key the property would have as type.
   *
   * @param property key of the property (semanticId or path)
   * @return {@code enum:<property>}
   */
  public static TypeKey enumOf(TypeKey property) {
    return new TypeKey("enum:" + property.value);
  }

  @Override
  public String toString() {
    return value;
  }
}
