package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.describe;
import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Translates ReferenceElements, RelationshipElements and AnnotatedRelationshipElements into
 * associations. The {@link ElementTranslator} defers these elements until all classes exist;
 * a reference whose target, or a relationship whose ends, do not resolve to a class stays an
 * attribute or a comment.
 */
final class RelationshipTranslator {

  private final TranslationContext ctx;
  private final CdModel cd;

  /**
   * Creates a relationship translator.
   *
   * @param ctx the translation context
   */
  RelationshipTranslator(TranslationContext ctx) {
    this.ctx = ctx;
    this.cd = ctx.cd();
  }

  /**
   * ReferenceElement: association if the target resolves to a class, else a
   * {@code <<reference>> String} attribute.
   *
   * @param owner the owning class
   * @param occ the occurrence of the owner being translated
   * @param e the reference element
   * @param card its multiplicity
   */
  void reference(CdClass owner, int occ, JsonNode e, Card card) {
    String idShort = text(e, "idShort").orElse(null);
    Optional<CdClass> target = resolve(e.path("value"));
    if (target.isPresent()) {
      String role = owner.reserveMember(memberName(idShort), "ref:" + target.get().key);
      Association a = cd.addAssociation(Association.directed(owner, target.get(), role, card));
      a.seenIn(occ);
      ctx.semanticStereotype(a, semanticId(e));
    } else {
      ctx.attribute(owner, occ, e, idShort, "String", card)
          .addStereotype(Stereotype.of("reference"));
    }
  }

  /**
   * RelationshipElement or AnnotatedRelationshipElement: named association if both ends
   * resolve to classes, else a comment. Placeholder ends are derived from the structure
   * ({@link PlaceholderEnds}) and marked {@code <<derivedEnds>>}.
   *
   * @param owner the class that contains the relationship
   * @param e the relationship element
   */
  void relationship(CdClass owner, JsonNode e) {
    String idShort = text(e, "idShort").orElse(null);
    Optional<CdClass> first = resolve(e.path("first"));
    Optional<CdClass> second = resolve(e.path("second"));
    boolean derived = PlaceholderEnds.derivable(owner, e.path("first"), first,
        e.path("second"), second);
    if (derived) {
      first = Optional.of(first.orElseGet(() -> PlaceholderEnds.derive(cd, owner, true)));
      second = Optional.of(second.orElseGet(() -> PlaceholderEnds.derive(cd, owner, false)));
      cd.warn(owner.name + "." + idShort + ": relationship ends are placeholders, derived as "
          + first.get().name + " -> " + second.get().name);
    }
    if (first.isEmpty() || second.isEmpty()) {
      unresolved(owner, idShort, e);
      return;
    }
    String role = first.get().reserveMember(memberName(idShort), "rel:" + second.get().key);
    String name = cd.associationName(memberName(idShort), first.get(), role, second.get());
    Association a = cd.addAssociation(
        Association.named(name, first.get(), second.get(), role, Card.MANY));
    ctx.semanticStereotype(a, semanticId(e));
    if (derived) {
      a.addStereotype(Stereotype.of(PlaceholderEnds.STEREOTYPE));
    }
    if ("AnnotatedRelationshipElement".equals(modelType(e))
        && !e.path("annotations").isEmpty()) {
      cd.warn(owner.name + "." + idShort + ": annotations of relationship not translated");
    }
  }

  /**
   * Comment and note for a relationship whose ends are missing (optional since metamodel V3.1)
   * or do not resolve to classes.
   */
  private void unresolved(CdClass owner, String idShort, JsonNode e) {
    String missing = String.join(" and ", Stream.of("first", "second")
        .filter(end -> !e.hasNonNull(end)).toList());
    owner.addComment("relationship " + idShort + ": " + describe(e.path("first")) + " -> "
        + describe(e.path("second")) + (missing.isEmpty()
            ? " (end(s) not resolvable to classes)" : " (" + missing + " not stated)"));
    cd.warn(owner.name + "." + idShort + (missing.isEmpty()
        ? ": relationship ends not resolvable to classes, kept as comment"
        : ": relationship without " + missing + " (optional since metamodel V3.1),"
            + " kept as comment"));
  }

  /** Resolves a ModelReference to the class of the referenced shell, submodel or element. */
  private Optional<CdClass> resolve(JsonNode reference) {
    if (!"ModelReference".equals(text(reference, "type").orElse(""))) {
      return Optional.empty();
    }
    String path = null;
    for (JsonNode key : reference.path("keys")) {
      String type = text(key, "type").orElse("");
      String value = text(key, "value").orElse("");
      if ("AssetAdministrationShell".equals(type)) {
        return cd.classByKey(TypeKey.shell(value));
      }
      if (path == null && !"Submodel".equals(type)) {
        return Optional.empty();
      }
      path = path == null ? value : childPath(path, value);
    }
    return path == null ? Optional.empty() : ctx.classAt(path);
  }
}
