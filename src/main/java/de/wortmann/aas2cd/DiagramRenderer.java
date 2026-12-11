package de.wortmann.aas2cd;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.sourceforge.plantuml.FileFormat;
import net.sourceforge.plantuml.FileFormatOption;
import net.sourceforge.plantuml.SourceStringReader;
import net.sourceforge.plantuml.security.SecurityProfile;
import net.sourceforge.plantuml.security.SecurityUtils;

/**
 * Renders PlantUML text as a graphic with the PlantUML library, as SVG or PDF.
 *
 * <p>All formats are rendered the same way:
 * <ul>
 *   <li>layout with PlantUML's built-in Java layout engine (Smetana) instead of Graphviz, so that
 *       no external program has to be installed;</li>
 *   <li>AWT in headless mode;</li>
 *   <li>PlantUML's most restrictive security profile, {@code SANDBOX}: directives such as
 *       {@code !include}, {@code !includeurl}, {@code <img:...>} or {@code %getenv} cannot read
 *       files, URLs or environment variables. This makes it safe to render PlantUML text from
 *       untrusted sources, for example in a web service. The profile applies to the whole
 *       JVM.</li>
 * </ul>
 *
 * <p>PDF output is deterministic: the same PlantUML text gives the same bytes. Its text uses the
 * standard PDF fonts (Helvetica, Courier) without embedding, encoded as WinAnsi; characters
 * outside that encoding (Greek, mathematical symbols, CJK) are missing, and pages may be larger
 * than some viewers display. {@link #pdfNotes} reports both.
 */
public final class DiagramRenderer {

  /**
   * Output formats. The constants refer to no PlantUML class: loading PlantUML's
   * {@code FileFormat} initializes AWT, which must happen only after headless mode is set.
   */
  public enum Format {
    /** Scalable Vector Graphics, UTF-8 text. */
    SVG("<svg"),
    /** PDF 2.0 with vector graphics and text; deterministic (no time stamp, fixed ids). */
    PDF("%PDF-");

    private final String signature;

    Format(String signature) {
      this.signature = signature;
    }

    /** PlantUML's file format; only call after headless mode is set. */
    private FileFormat plantUml() {
      return switch (this) {
        case SVG -> FileFormat.SVG;
        case PDF -> FileFormat.PDF_DETERMINISTIC;
      };
    }

    /** Whether the rendered bytes are a document of this format. */
    private boolean matches(byte[] output) {
      String text = new String(output, StandardCharsets.ISO_8859_1);
      return this == PDF ? text.startsWith(signature) : text.contains(signature);
    }
  }

  /** Pragma that selects the built-in layout engine. */
  static final String SMETANA = "!pragma layout smetana";

  /** System property (or environment variable) from which PlantUML reads its security profile. */
  static final String SECURITY_PROFILE = "PLANTUML_SECURITY_PROFILE";

  /**
   * Largest page edge, in points, that common PDF viewers display: 200 inches (Adobe Acrobat and
   * others). PDF itself sets no such limit.
   */
  public static final double PDF_VIEWER_PAGE_LIMIT = 14_400;

  /** The page size of a PDF as written by PlantUML: {@code /MediaBox[0 0 width height]}. */
  private static final Pattern MEDIA_BOX = Pattern.compile(
      "/MediaBox\\s*\\[\\s*(-?[\\d.]+)\\s+(-?[\\d.]+)\\s+(-?[\\d.]+)\\s+(-?[\\d.]+)\\s*]");

  /** At most this many missing characters are listed in a note. */
  private static final int MAX_LISTED_CHARACTERS = 10;

  /** Not instantiable: static methods only. */
  private DiagramRenderer() {}

  /**
   * Renders a PlantUML diagram.
   *
   * @param plantUml PlantUML text from {@code @startuml} to {@code @enduml}
   * @param format the output format
   * @return the rendered document (for SVG, UTF-8 text)
   * @throws IOException if PlantUML cannot render the diagram in this format, or if PlantUML was
   *     already set up with a less restrictive security profile in this JVM
   */
  public static byte[] render(String plantUml, Format format) throws IOException {
    // PlantUML measures text with AWT; without headless mode, AWT connects to the window server
    // (on macOS it may block indefinitely in environments without a GUI session)
    System.setProperty("java.awt.headless", "true");
    // the system property takes precedence over an environment variable of the same name
    System.setProperty(SECURITY_PROFILE, SecurityProfile.SANDBOX.name());
    SecurityProfile profile = SecurityUtils.getSecurityProfile();
    if (profile != SecurityProfile.SANDBOX) {
      throw new IOException("PlantUML runs with security profile " + profile
          + " instead of SANDBOX; it was set up before aas2cd rendered a diagram");
    }
    String source = plantUml.replaceFirst("@startuml\\n", "@startuml\n" + SMETANA + "\n");
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    new SourceStringReader(source).outputImage(out, new FileFormatOption(format.plantUml()));
    byte[] result = out.toByteArray();
    if (!format.matches(result)) {
      throw new IOException("PlantUML did not produce a " + format + " diagram");
    }
    return result;
  }

  /**
   * Limitations of a rendered PDF that a reader should know: a page edge larger than
   * {@link #PDF_VIEWER_PAGE_LIMIT}, and characters of the diagram that the PDF cannot show
   * because they are not in the WinAnsi encoding of the standard fonts.
   *
   * @param plantUml the PlantUML text the PDF was rendered from
   * @param pdf the PDF rendered by {@link #render} with {@link Format#PDF}
   * @return notes in English, empty if there is nothing to report
   */
  public static List<String> pdfNotes(String plantUml, byte[] pdf) {
    List<String> notes = new ArrayList<>();
    Matcher box = MEDIA_BOX.matcher(new String(pdf, StandardCharsets.ISO_8859_1));
    if (box.find()) {
      double width = Double.parseDouble(box.group(3)) - Double.parseDouble(box.group(1));
      double height = Double.parseDouble(box.group(4)) - Double.parseDouble(box.group(2));
      if (Math.max(width, height) > PDF_VIEWER_PAGE_LIMIT) {
        notes.add(String.format(Locale.ROOT, "PDF page %.0f x %.0f pt exceeds %.0f pt; some "
            + "viewers such as Adobe Acrobat may not display it; SVG has no such limit",
            width, height, PDF_VIEWER_PAGE_LIMIT));
      }
    }
    Set<String> missing = missingCharacters(plantUml);
    if (!missing.isEmpty()) {
      notes.add("PDF cannot show " + missing.size() + " character(s) outside the WinAnsi "
          + "encoding of its standard fonts: " + String.join(" ", missing)
          + "; SVG shows all characters");
    }
    return notes;
  }

  /**
   * The distinct characters of the text that the WinAnsi encoding (Windows-1252) of the standard
   * PDF fonts cannot represent, in order of appearance, at most
   * {@value #MAX_LISTED_CHARACTERS}.
   *
   * @param text the text of a diagram
   * @return the missing characters, each as a string (characters outside the BMP are one entry)
   */
  static Set<String> missingCharacters(String text) {
    CharsetEncoder winAnsi = Charset.forName("windows-1252").newEncoder();
    Set<String> missing = new LinkedHashSet<>();
    text.codePoints().mapToObj(Character::toString)
        .filter(c -> !winAnsi.canEncode(c))
        .forEach(c -> {
          if (missing.size() < MAX_LISTED_CHARACTERS) {
            missing.add(c);
          }
        });
    return missing;
  }
}
