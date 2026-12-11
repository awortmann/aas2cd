package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.sourceforge.plantuml.security.SecurityProfile;
import net.sourceforge.plantuml.security.SecurityUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U17: unit tests of {@link SvgRenderer}, the SVG rendering of PlantUML text, including its
 * restrictive security profile.
 */
@DisplayName("U17: SvgRenderer")
class SvgRendererTest {

  /** Wraps a diagram body into {@code @startuml} and {@code @enduml}. */
  private static String diagram(String body) {
    return "@startuml\n" + body + "\n@enduml\n";
  }

  /** A plain class diagram is rendered as SVG with the built-in layout engine. */
  @Test
  @DisplayName("rendert ein Diagramm als SVG")
  void rendersSvg() throws IOException {
    String svg = SvgRenderer.render(diagram("class Drill\nclass Tool\nDrill *-- Tool"));
    assertTrue(svg.contains("<svg"), "SVG document");
    assertTrue(svg.contains("Drill") && svg.contains("Tool"), "both classes");
  }

  /** After rendering, PlantUML runs with the SANDBOX profile in this JVM. */
  @Test
  @DisplayName("setzt das Sicherheitsprofil SANDBOX")
  void sandboxProfile() throws IOException {
    SvgRenderer.render(diagram("class A"));
    assertEquals(SecurityProfile.SANDBOX, SecurityUtils.getSecurityProfile());
  }

  /** {@code !include} of a local file does not read the file. */
  @Test
  @DisplayName("!include liest keine Datei")
  void includeBlocked() throws IOException {
    Path dir = Files.createDirectories(Path.of("target", "u17-svg-renderer"));
    Path secret = Files.writeString(dir.resolve("secret.puml"), "class SecretFromFile\n");
    String svg = SvgRenderer.render(diagram("!include " + secret.toAbsolutePath() + "\nclass A"));
    assertFalse(svg.contains("SecretFromFile"), "content of the included file must not appear");
  }

  /** {@code %getenv} reads neither system properties nor environment variables. */
  @Test
  @DisplayName("%getenv liest keine Umgebung")
  void getenvBlocked() throws IOException {
    System.setProperty("AAS2CD_TEST_SECRET", "PropertySecret42");
    try {
      String svg = SvgRenderer.render(diagram("class A\nnote right of A : "
          + "%getenv(\"AAS2CD_TEST_SECRET\") %getenv(\"HOME\")"));
      assertFalse(svg.contains("PropertySecret42"), "system property must not appear");
      assertFalse(svg.contains(System.getProperty("user.home")), "home directory must not appear");
    } finally {
      System.clearProperty("AAS2CD_TEST_SECRET");
    }
  }
}
