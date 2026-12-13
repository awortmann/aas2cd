package de.wortmann.aas2cd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.aasx.AASXDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.core.SerializationException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonSerializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.xml.XmlDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Reads AAS V3.0 environments from JSON, XML or AASX into the JSON tree that the
 * {@link AasToCdTranslator} works on.
 *
 * <p>JSON is read directly. XML and AASX are read with Eclipse AAS4J into the AAS metamodel and
 * then serialized to the standardized JSON format, so that all formats share one translation.
 *
 * <p>Loading this class sets the zip-bomb limits of Apache POI for the whole process
 * ({@link #MIN_INFLATE_RATIO}, {@link #MAX_ENTRY_SIZE}).
 */
public final class AasLoader {

  /** Supported serialization formats. */
  public enum Format {
    /** JSON serialization ({@code .json}). */
    JSON,
    /** XML serialization ({@code .xml}). */
    XML,
    /** AASX package, an OPC container with XML or JSON part ({@code .aasx}). */
    AASX;

    /**
     * Detects the format from the file extension, else from the content.
     *
     * @param fileName file name, used for its extension
     * @param content file content
     * @return the format
     * @throws IOException if the format cannot be determined
     */
    static Format detect(String fileName, byte[] content) throws IOException {
      String lower = fileName.toLowerCase(Locale.ROOT);
      if (lower.endsWith(".aasx")) {
        return AASX;
      }
      if (lower.endsWith(".xml")) {
        return XML;
      }
      if (lower.endsWith(".json")) {
        return JSON;
      }
      if (content.length >= 2 && content[0] == 'P' && content[1] == 'K') {
        return AASX; // ZIP container (Open Packaging Conventions)
      }
      String head = new String(content, 0, Math.min(content.length, 512), StandardCharsets.UTF_8)
          .replace("﻿", "").stripLeading();
      if (head.startsWith("<")) {
        return XML;
      }
      if (head.startsWith("{")) {
        return JSON;
      }
      throw new IOException(fileName + ": unknown format (expected .json, .xml or .aasx)");
    }
  }

  private static final ObjectMapper JSON = new ObjectMapper();

  /**
   * Smallest ratio of compressed to expanded size that an entry of an AASX package may have.
   * Apache POI rejects below 0.01 by default as zip bomb; AASX packages exceed that with
   * ordinary content, e.g. a PNG of the IDTA Digital Nameplate example that expands from 27 KB
   * to 3 MB (0.009). 0.001 still rejects files of zeros, which reach about 0.00097.
   */
  static final double MIN_INFLATE_RATIO = 0.001;

  /**
   * Largest expanded size of one entry of an AASX package (256 MiB). Together with the ratio
   * it bounds the memory a package can claim; POI's default allows 4 GiB.
   */
  static final long MAX_ENTRY_SIZE = 256L * 1024 * 1024;

  static {
    // process-wide settings of POI, which AAS4J uses to open AASX packages
    ZipSecureFile.setMinInflateRatio(MIN_INFLATE_RATIO);
    ZipSecureFile.setMaxEntrySize(MAX_ENTRY_SIZE);
  }

  /** Not instantiable: static methods only. */
  private AasLoader() {}

  /**
   * Loads the AAS environment stored in {@code file}.
   *
   * @param file a .json, .xml or .aasx file
   * @return the environment as JSON tree
   * @throws IOException if the file cannot be read or is no valid AAS environment
   */
  public static JsonNode load(Path file) throws IOException {
    byte[] content = Files.readAllBytes(file);
    return load(file.getFileName().toString(), content);
  }

  /**
   * Loads an AAS environment from {@code content}; {@code fileName} selects the format.
   *
   * @param fileName file name, used for its extension and in messages
   * @param content file content
   * @return the environment as JSON tree
   * @throws IOException if the content is no valid AAS environment
   */
  public static JsonNode load(String fileName, byte[] content) throws IOException {
    Format format = Format.detect(fileName, content);
    try {
      return switch (format) {
        case JSON -> readJson(fileName, content);
        case XML -> readXml(fileName, content);
        case AASX -> {
          try (InputStream in = new ByteArrayInputStream(content)) {
            byte[] part = new AASXDeserializer(in).getResourceString()
                .getBytes(StandardCharsets.UTF_8);
            yield Format.detect("environment", part) == Format.XML
                ? readXml(fileName, part) : readJson(fileName, part);
          }
        }
      };
    } catch (MetamodelVersion.UnsupportedVersionException e) {
      throw e;
    } catch (IOException e) {
      // inside AASX packages, report like AAS4J did: first line only, without parser location
      String message = format == Format.AASX ? rootMessage(e) : e.getMessage();
      throw new IOException(fileName + ": cannot read " + format + ": " + message, e);
    } catch (Exception e) {
      // AAS4J reports malformed content with DeserializationException and POI exceptions
      throw new IOException(fileName + ": cannot read " + format + ": " + rootMessage(e), e);
    }
  }

  /** Reads an XML environment with AAS4J, after restoring metamodel defaults it would lose. */
  private static JsonNode readXml(String fileName, byte[] content) throws Exception {
    MetamodelVersion.checkXml(fileName, content);
    return toJson(new XmlDeserializer().read(XmlDefaults.withOrderRelevant(stripBom(content))));
  }

  /** Reads a JSON environment; rejects one serialized for the metamodel V2.0 or older. */
  private static JsonNode readJson(String fileName, byte[] content) throws IOException {
    JsonNode environment = JSON.readTree(content);
    MetamodelVersion.checkJson(fileName, environment);
    return environment;
  }

  /**
   * Serializes an AAS4J environment to the standardized JSON tree.
   *
   * <p>AAS4J 3 builds its trees with Jackson 3 ({@code tools.jackson}), while aas2cd works
   * with Jackson 2. The environment therefore passes through its JSON text.
   */
  private static JsonNode toJson(Environment environment)
      throws SerializationException, IOException {
    return JSON.readTree(new JsonSerializer().write(environment));
  }

  /**
   * The content without a UTF-8 byte order mark, which some AAS tools write and the XML
   * parser rejects.
   *
   * @param content the file content
   * @return a stream of the content after the mark, if any
   */
  static InputStream stripBom(byte[] content) {
    int offset = content.length >= 3 && (content[0] & 0xFF) == 0xEF
        && (content[1] & 0xFF) == 0xBB && (content[2] & 0xFF) == 0xBF ? 3 : 0;
    return new ByteArrayInputStream(content, offset, content.length - offset);
  }

  /** First line of the message of the innermost cause, for readable error messages. */
  private static String rootMessage(Throwable e) {
    Throwable t = e;
    while (t.getCause() != null && t.getCause() != t) {
      t = t.getCause();
    }
    String m = t.getMessage();
    return m == null ? t.getClass().getSimpleName() : m.lines().findFirst().orElse(m);
  }
}
