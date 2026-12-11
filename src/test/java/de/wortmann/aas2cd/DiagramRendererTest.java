package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.DiagramRenderer.Format;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U18: unit tests of {@link DiagramRenderer}, the rendering of PlantUML text as SVG and PDF with
 * the restrictive security profile, and the notes on the limitations of PDF output.
 */
@DisplayName("U18: DiagramRenderer")
class DiagramRendererTest {

  /** A small class diagram. */
  private static final String DIAGRAM =
      "@startuml\nclass Drill\nclass Tool\nDrill *-- Tool\n@enduml\n";

  /** The bytes as Latin-1 text, in which PDF syntax and WinAnsi strings are readable. */
  private static String latin1(byte[] bytes) {
    return new String(bytes, StandardCharsets.ISO_8859_1);
  }

  /** SVG: the same document as {@link SvgRenderer#render}. */
  @Test
  @DisplayName("SVG wie SvgRenderer")
  void svg() throws IOException {
    String svg = new String(DiagramRenderer.render(DIAGRAM, Format.SVG), StandardCharsets.UTF_8);
    assertTrue(svg.contains("<svg") && svg.contains("Drill"), "SVG with the class");
    assertEquals(SvgRenderer.render(DIAGRAM), svg);
  }

  /** PDF: a PDF document with the class names as text, the same bytes on every run. */
  @Test
  @DisplayName("PDF mit Text, deterministisch")
  void pdf() throws IOException {
    byte[] pdf = DiagramRenderer.render(DIAGRAM, Format.PDF);
    assertTrue(latin1(pdf).startsWith("%PDF-"), "PDF header");
    assertTrue(latin1(pdf).contains("(Drill)") && latin1(pdf).contains("(Tool)"),
        "class names as text");
    assertArrayEquals(pdf, DiagramRenderer.render(DIAGRAM, Format.PDF), "deterministic");
    assertEquals(List.of(), DiagramRenderer.pdfNotes(DIAGRAM, pdf));
  }

  /** The security profile also applies to PDF: {@code !include} reads no local file. */
  @Test
  @DisplayName("PDF: !include liest keine Datei")
  void pdfIncludeBlocked() throws IOException {
    Path dir = Files.createDirectories(Path.of("target", "u18-diagram-renderer"));
    Path secret = Files.writeString(dir.resolve("secret.puml"), "class SecretFromFile\n");
    byte[] pdf = DiagramRenderer.render("@startuml\n!include " + secret.toAbsolutePath()
        + "\nclass A\n@enduml\n", Format.PDF);
    assertFalse(latin1(pdf).contains("SecretFromFile"), "content of the included file");
  }

  /** A page edge above 14400 pt is reported, one at the limit is not. */
  @Test
  @DisplayName("Hinweis auf große Seiten")
  void largePage() {
    byte[] large = "%PDF-2.0\n<</Type/Page/MediaBox[0 0 92611 2452.45]>>".getBytes(
        StandardCharsets.ISO_8859_1);
    assertEquals(List.of("PDF page 92611 x 2452 pt exceeds 14400 pt; some viewers such as "
        + "Adobe Acrobat may not display it; SVG has no such limit"),
        DiagramRenderer.pdfNotes("@startuml\n@enduml\n", large));
    byte[] limit = "%PDF-2.0\n<</MediaBox [0 0 14400 14400]>>".getBytes(
        StandardCharsets.ISO_8859_1);
    assertEquals(List.of(), DiagramRenderer.pdfNotes("@startuml\n@enduml\n", limit));
  }

  /**
   * Characters outside WinAnsi are reported (distinct, in order, at most ten); Latin-1 and the
   * Windows-1252 extras such as the euro sign and typographic quotes are not.
   */
  @Test
  @DisplayName("Hinweis auf fehlende Zeichen")
  void missingCharacters() throws IOException {
    String text = "@startuml\nclass A {\n  a : String = \"Größe µm ² ½ °C € „x“ – …\"\n"
        + "  b : String = \"Ω α ∑ → Ω 中文\"\n}\n@enduml\n";
    byte[] pdf = DiagramRenderer.render(text, Format.PDF);
    assertEquals(List.of("PDF cannot show 6 character(s) outside the WinAnsi encoding of its "
        + "standard fonts: Ω α ∑ → 中 文; SVG shows all characters"),
        DiagramRenderer.pdfNotes(text, pdf));
    assertTrue(latin1(pdf).contains("Größe"), "Latin-1 text stays text");
    assertEquals(10, DiagramRenderer.missingCharacters("αβγδεζηθικλμ").size(), "at most ten");
  }
}
