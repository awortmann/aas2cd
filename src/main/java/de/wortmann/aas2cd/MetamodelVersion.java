package de.wortmann.aas2cd;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recognizes input written for the metamodel V1.0 or V2.0, which aas2cd does not read.
 *
 * <p>aas2cd reads the metamodel V3.0 and V3.1. Older serializations differ in structure, so
 * reading them as V3 would yield a nearly empty diagram with misleading notes (JSON) or an
 * unrelated parser error (XML). This class detects them by features that V3 does not have:
 *
 * <ul>
 *   <li>XML: the namespace {@code http://www.admin-shell.io/aas/1/0} or {@code …/aas/2/0}.</li>
 *   <li>JSON: a top-level {@code assets} array, an {@code identification} instead of an
 *       {@code id}, or a {@code modelType} object such as {@code {"name": "Submodel"}}.</li>
 * </ul>
 */
final class MetamodelVersion {

  /** Namespace of the XML serialization of V1.0 and V2.0, with the major version. */
  private static final Pattern OLD_NAMESPACE =
      Pattern.compile("admin-shell\\.io/aas/([12])/0\\b");

  /** Bytes of an XML document searched for the namespace; it is declared at the root. */
  private static final int XML_HEAD = 4096;

  /** Top-level arrays of identifiables in a JSON environment. */
  private static final List<String> IDENTIFIABLES =
      List.of("assetAdministrationShells", "submodels", "conceptDescriptions");

  /** Not instantiable: static methods only. */
  private MetamodelVersion() {}

  /** Input written for a metamodel older than V3.0. */
  static final class UnsupportedVersionException extends IOException {
    /** Serialization version of this exception class. */
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception for a file and the version it was written for.
     *
     * @param fileName file name, for the message
     * @param version the metamodel version, e.g. {@code V2.0}
     */
    UnsupportedVersionException(String fileName, String version) {
      super(fileName + ": metamodel " + version + " is not supported; aas2cd reads V3.0 and "
          + "V3.1 (convert the file, e.g. with the AASX Package Explorer)");
    }
  }

  /**
   * Rejects an XML document that declares the namespace of V1.0 or V2.0.
   *
   * @param fileName file name, for the message
   * @param content the XML document
   * @throws UnsupportedVersionException if it is written for V1.0 or V2.0
   */
  static void checkXml(String fileName, byte[] content) throws UnsupportedVersionException {
    String head = new String(content, 0, Math.min(content.length, XML_HEAD),
        StandardCharsets.UTF_8);
    Matcher m = OLD_NAMESPACE.matcher(head);
    if (m.find()) {
      throw new UnsupportedVersionException(fileName, "V" + m.group(1) + ".0");
    }
  }

  /**
   * Rejects a JSON environment in the serialization of V2.0 or older.
   *
   * @param fileName file name, for the message
   * @param environment the JSON environment
   * @throws UnsupportedVersionException if it has features of V2.0 or older
   */
  static void checkJson(String fileName, JsonNode environment)
      throws UnsupportedVersionException {
    if (oldJsonFeature(environment).isPresent()) {
      throw new UnsupportedVersionException(fileName, "V2.0 or older");
    }
  }

  /**
   * The first feature of a V2.0 (or older) JSON environment, as a short description.
   *
   * @param environment the JSON environment
   * @return the feature, empty for a V3 environment
   */
  static Optional<String> oldJsonFeature(JsonNode environment) {
    if (environment.path("assets").isArray()) {
      return Optional.of("assets");
    }
    for (String section : IDENTIFIABLES) {
      for (JsonNode identifiable : environment.path(section)) {
        if (identifiable.has("identification")) {
          return Optional.of(section + ": identification");
        }
        if (identifiable.path("modelType").isObject()) {
          return Optional.of(section + ": modelType object");
        }
      }
    }
    return Optional.empty();
  }
}
