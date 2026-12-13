package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.describe;
import static de.wortmann.aas2cd.AasJson.lastKeyValue;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.OdContext.where;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Links of the object diagram that need all objects: resolvable ReferenceElements and
 * relationships become links with the role of their association, and shells become objects
 * linked to their instance submodels. ModelReferences are resolved by the element path of the
 * referenced element.
 */
final class OdLinks {

  private final OdContext ctx;

  /**
   * Creates the links of one object diagram.
   *
   * @param ctx the state of the object diagram, with all objects registered
   */
  OdLinks(OdContext ctx) {
    this.ctx = ctx;
  }

  /**
   * Link for a resolvable reference, else the reference as text if the class has it so.
   *
   * @param owner the object owning the ReferenceElement
   * @param e the ReferenceElement
   * @param idShort its idShort
   */
  void reference(OdObject owner, JsonNode e, String idShort) {
    Optional<Association> association = ctx.cd().associations().stream()
        .filter(a -> !a.composition && a.left.equals(owner.type)
            && a.rightRole.equals(memberName(idShort)))
        .findFirst();
    if (association.isPresent()) {
      Optional<OdObject> target = resolve(e.path("value"));
      if (target.isPresent()) {
        ctx.od().links.add(new OdLink(false, owner, association.get().rightRole, target.get()));
      } else {
        ctx.od().warn(where(owner, memberName(idShort))
            + ": referenced element is not part of the instances; link omitted");
      }
    } else if (!e.path("value").isMissingNode() && !e.path("value").isNull()) {
      ctx.attribute(owner, e, idShort).ifPresent(a ->
          ctx.set(owner, a, OdLiterals.quoted(describe(e.path("value")))));
    }
  }

  /**
   * Links and values of a list of ReferenceElements, as the class diagram translates it: each
   * item that resolves to an object becomes a link of the association to its class (role
   * {@code <list>} or a numbered variant); the other items become the values of the
   * {@code <<reference>> List<String>} attribute of the list, which may be numbered as well.
   *
   * @param owner the object owning the list
   * @param list the SubmodelElementList
   * @param idShort the idShort of the list
   */
  void referenceList(OdObject owner, JsonNode list, String idShort) {
    String role = memberName(idShort);
    Attribute texts = owner.type.attributes().values().stream()
        .filter(a -> numbered(a.name, role) && a.stereotypes.contains(Stereotype.of("reference")))
        .findFirst().orElse(null);
    List<Value> values = new ArrayList<>();
    for (JsonNode item : list.path("value")) {
      JsonNode reference = item.path("value");
      Optional<OdObject> target = resolve(reference);
      if (target.isPresent()) {
        listLink(owner, role, target.get());
      } else if (texts != null && !reference.isMissingNode() && !reference.isNull()) {
        values.add(OdLiterals.quoted(describe(reference)));
      } else if (!reference.isMissingNode() && !reference.isNull()) {
        ctx.od().warn(where(owner, role)
            + ": referenced element is not part of the instances; link omitted");
      }
    }
    if (!values.isEmpty()) {
      ctx.set(owner, texts, new ListValue(values));
    }
  }

  /** Link from an item of a reference list to its target, by the association to its class. */
  private void listLink(OdObject owner, String role, OdObject target) {
    ctx.cd().associations().stream()
        .filter(a -> !a.composition && a.left.equals(owner.type) && a.right.equals(target.type)
            && numbered(a.rightRole, role))
        .findFirst()
        .ifPresentOrElse(
            a -> ctx.od().links.add(new OdLink(false, owner, a.rightRole, target)),
            () -> ctx.od().warn(where(owner, role) + ": no association to "
                + target.type.name + "; link omitted"));
  }

  /**
   * Whether a member name is the preferred name or one of its numbered variants, as
   * {@link CdClass#reserveMember} gives them when list items of different targets share a name.
   */
  private static boolean numbered(String name, String preferred) {
    return name.matches(Pattern.quote(preferred) + "\\d*");
  }

  /**
   * Link for a relationship whose ends are both objects of the diagram. The role is the
   * relationship's member name or, if that name was taken in the first end's class, one of its
   * numbered variants; the exact name is preferred.
   *
   * @param e the RelationshipElement or AnnotatedRelationshipElement
   * @param idShort its idShort, the role of the association
   */
  void relationship(JsonNode e, String idShort) {
    Optional<OdObject> first = resolve(e.path("first"));
    Optional<OdObject> second = resolve(e.path("second"));
    if (first.isEmpty() || second.isEmpty()) {
      return;
    }
    String role = memberName(idShort);
    ctx.cd().associations().stream()
        .filter(a -> !a.composition && a.left.equals(first.get().type)
            && a.right.equals(second.get().type) && numbered(a.rightRole, role))
        .min(Comparator.comparingInt(a -> a.rightRole.length()))
        .ifPresentOrElse(
            a -> ctx.od().links.add(new OdLink(false, first.get(), a.rightRole, second.get())),
            () -> ctx.od().warn(idShort + ": no association " + memberName(idShort) + " from "
                + first.get().type.name + " to " + second.get().type.name + "; link omitted"));
  }

  /** Global and specific asset ids and the thumbnail path of a shell object. */
  private void assetValues(OdObject shell, JsonNode info) {
    Map<String, Attribute> attributes = shell.type.attributes();
    text(info, "globalAssetId")
        .ifPresent(v -> Optional.ofNullable(attributes.get("globalAssetId"))
            .ifPresent(a -> ctx.set(shell, a, OdLiterals.quoted(v))));
    if (!info.path("specificAssetIds").isEmpty()) {
      Optional.ofNullable(attributes.get("specificAssetIds")).ifPresent(a -> ctx.set(shell, a,
          OdLiterals.stringMap(AasJson.specificAssetIds(info.path("specificAssetIds")))));
    }
    text(info.path("defaultThumbnail"), "path")
        .ifPresent(v -> Optional.ofNullable(attributes.get("defaultThumbnail"))
            .ifPresent(a -> ctx.set(shell, a, OdLiterals.quoted(v))));
  }

  /**
   * Shell: object linked to the objects of its instance submodels. The references are resolved
   * within the shell's own environment, because instances may reuse the id of their template
   * (as the IDTA example instances do); a shell of a template gets no object.
   * The object carries the asset ids and the thumbnail path.
   *
   * @param aas the shell
   * @param environment the environment that contains it
   */
  void shell(JsonNode aas, JsonNode environment) {
    Optional<CdClass> type = ctx.cd().classByKey(TypeKey.shell(text(aas, "id").orElse("?")));
    Set<String> instanceIds = new HashSet<>();
    environment.path("submodels").forEach(sm -> {
      if (InstanceValues.isInstanceWithValues(sm)) {
        text(sm, "id").ifPresent(instanceIds::add);
      }
    });
    List<OdObject> submodels = new ArrayList<>();
    for (JsonNode ref : aas.path("submodels")) {
      lastKeyValue(ref).filter(instanceIds::contains).flatMap(ctx::objectAt)
          .ifPresent(submodels::add);
    }
    if (type.isEmpty() || submodels.isEmpty()) {
      return;
    }
    OdObject shell = ctx.object(text(aas, "idShort").orElse("shell"), type.get());
    assetValues(shell, aas.path("assetInformation"));
    for (OdObject sm : submodels) {
      ctx.cd().associations().stream()
          .filter(a -> !a.composition && a.left.equals(type.get()) && a.right.equals(sm.type))
          .findFirst()
          .ifPresent(a -> ctx.od().links.add(new OdLink(false, shell, a.rightRole, sm)));
    }
  }

  /** The object for the element a ModelReference points to. */
  private Optional<OdObject> resolve(JsonNode reference) {
    if (!"ModelReference".equals(text(reference, "type").orElse(""))) {
      return Optional.empty();
    }
    String path = null;
    for (JsonNode key : reference.path("keys")) {
      String value = text(key, "value").orElse("");
      path = path == null ? value : childPath(path, value);
    }
    return path == null ? Optional.empty() : ctx.objectAt(path);
  }
}
