package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import java.util.List;
import java.util.Optional;

/**
 * Derives the ends of relationships whose ends are placeholders. Submodel templates such as
 * IDTA 02011 (Hierarchical Structures enabling Bills of Material) leave the ends of
 * {@code HasPart}, {@code IsPartOf} and {@code SameAs} open: both point to
 * {@value #PLACEHOLDER}. Such a relationship inside an Entity relates the entities of that
 * subtree, so a placeholder end is derived structurally:
 *
 * <ul>
 *   <li>the first end is the Entity class that owns the relationship;
 *   <li>the second end is the owner's only child Entity class (via composition), otherwise the
 *       owner itself.
 * </ul>
 *
 * <p>The translator marks such associations with {@code <<derivedEnds>>}.
 */
final class PlaceholderEnds {

  /** Suffix of the IDTA reference that marks an intentionally empty value. */
  static final String PLACEHOLDER = "/SMT/General/IntentionallyEmpty";

  /** Stereotype of associations whose ends were derived. */
  static final String STEREOTYPE = "derivedEnds";

  private PlaceholderEnds() {}

  /**
   * Whether a reference is the IDTA placeholder: exactly one key whose value ends with
   * {@value #PLACEHOLDER}.
   *
   * @param reference a reference, may be missing
   * @return true for the placeholder
   */
  static boolean isPlaceholder(JsonNode reference) {
    JsonNode keys = reference.path("keys");
    return keys.size() == 1 && text(keys.get(0), "value").orElse("").endsWith(PLACEHOLDER);
  }

  /**
   * Whether the ends of a relationship can be derived: its owner is an Entity class, at least
   * one end is a placeholder and every other end resolved to a class.
   *
   * @param owner class owning the relationship
   * @param first the {@code first} reference
   * @param firstClass class of {@code first}, if resolved
   * @param second the {@code second} reference
   * @param secondClass class of {@code second}, if resolved
   * @return true if {@link #derive} applies
   */
  static boolean derivable(CdClass owner, JsonNode first, Optional<CdClass> firstClass,
      JsonNode second, Optional<CdClass> secondClass) {
    boolean firstOpen = firstClass.isEmpty();
    boolean secondOpen = secondClass.isEmpty();
    return owner.hasStereotype("entity")
        && (firstOpen || secondOpen)
        && (!firstOpen || isPlaceholder(first))
        && (!secondOpen || isPlaceholder(second));
  }

  /**
   * The class of a placeholder end.
   *
   * @param cd the class diagram, complete with the owner's compositions
   * @param owner Entity class owning the relationship
   * @param firstEnd whether the end is {@code first}
   * @return the owner for {@code first}; for {@code second} the owner's only child Entity
   *     class, otherwise the owner
   */
  static CdClass derive(CdModel cd, CdClass owner, boolean firstEnd) {
    return firstEnd ? owner : childEntity(cd, owner).orElse(owner);
  }

  /**
   * The only Entity class the owner composes, if there is exactly one.
   *
   * @param cd the class diagram
   * @param owner the owning class
   * @return the child Entity class, empty if there is none or more than one
   */
  static Optional<CdClass> childEntity(CdModel cd, CdClass owner) {
    List<CdClass> children = cd.associations().stream()
        .filter(a -> a.composition && a.left.equals(owner) && a.right.hasStereotype("entity"))
        .map((Association a) -> a.right)
        .distinct()
        .toList();
    return children.size() == 1 ? Optional.of(children.get(0)) : Optional.empty();
  }
}
