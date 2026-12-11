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
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
   * Link for a relationship whose ends are both objects of the diagram.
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
    ctx.cd().associations().stream()
        .filter(a -> !a.composition && a.left.equals(first.get().type)
            && a.right.equals(second.get().type) && a.rightRole.equals(memberName(idShort)))
        .findFirst()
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
