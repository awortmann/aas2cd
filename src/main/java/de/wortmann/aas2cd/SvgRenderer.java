package de.wortmann.aas2cd;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Renders PlantUML text as SVG; shorthand for {@link DiagramRenderer#render} with
 * {@link DiagramRenderer.Format#SVG}, with the same layout engine and security profile
 * ({@code SANDBOX}: {@code !include} and similar directives read no files, URLs or environment
 * variables).
 */
public final class SvgRenderer {

  /** Not instantiable: static methods only. */
  private SvgRenderer() {}

  /**
   * Renders a PlantUML diagram as SVG.
   *
   * @param plantUml PlantUML text from {@code @startuml} to {@code @enduml}
   * @return the SVG document
   * @throws IOException if PlantUML cannot render the diagram, or if PlantUML was already set up
   *     with a less restrictive security profile in this JVM
   */
  public static String render(String plantUml) throws IOException {
    return new String(DiagramRenderer.render(plantUml, DiagramRenderer.Format.SVG),
        StandardCharsets.UTF_8);
  }
}
