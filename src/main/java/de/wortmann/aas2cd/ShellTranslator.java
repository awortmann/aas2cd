package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.lastKeyValue;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.Qualifiers.cardinality;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.Optional;

/**
 * Translates asset administration shells into classes. A shell becomes a class {@code <<aas>>}
 * with its asset kind and asset type as stereotypes, the asset ids and the default thumbnail as
 * attributes, and an association to each of its submodels. Shells are translated after all
 * submodels, so that the submodel classes exist.
 */
final class ShellTranslator {

  /** Type of specific asset ids: name to value. Shells and entities use it. */
  static final String SPECIFIC_ASSET_IDS = "Map<String, String>";

  private final TranslationContext ctx;
  private final CdModel cd;

  /**
   * Creates a shell translator.
   *
   * @param ctx the translation context
   */
  ShellTranslator(TranslationContext ctx) {
    this.ctx = ctx;
    this.cd = ctx.cd();
  }

  /**
   * Shell: class with associations to its submodels; asset type as stereotype, asset ids and
   * thumbnail as attributes. A referenced submodel that is not part of the input is reported
   * and kept as comment.
   *
   * @param aas the asset administration shell
   */
  void shell(JsonNode aas) {
    String name = text(aas, "idShort").orElse("Shell");
    CdClass shell = ctx.classFor(TypeKey.shell(text(aas, "id").orElse("?")), name, null);
    shell.addStereotype(Stereotype.of("aas"));
    JsonNode info = aas.path("assetInformation");
    text(info, "assetKind").ifPresent(k -> shell.addStereotype(Stereotype.of("assetKind", k)));
    text(info, "assetType").ifPresent(t -> shell.addStereotype(Stereotype.of("assetType", t)));
    assetAttributes(shell, info);
    for (JsonNode ref : aas.path("submodels")) {
      submodelAssociation(shell, name, ref);
    }
  }

  /**
   * Attributes of a shell for the asset information it states: {@code globalAssetId},
   * {@code specificAssetIds} (name to value) and {@code defaultThumbnail} ({@code <<file>>},
   * with its content type).
   */
  private void assetAttributes(CdClass shell, JsonNode info) {
    int occ = shell.nextOccurrence();
    if (text(info, "globalAssetId").isPresent()) {
      ctx.attribute(shell, occ, null, "globalAssetId", "String", Card.ONE);
    }
    if (!info.path("specificAssetIds").isEmpty()) {
      ctx.attribute(shell, occ, null, "specificAssetIds", SPECIFIC_ASSET_IDS, Card.ONE);
    }
    JsonNode thumbnail = info.path("defaultThumbnail");
    if (text(thumbnail, "path").isPresent()) {
      Attribute a = ctx.attribute(shell, occ, null, "defaultThumbnail", "String", Card.ONE);
      a.addStereotype(Stereotype.of("file"));
      text(thumbnail, "contentType")
          .ifPresent(t -> a.addStereotype(Stereotype.of("contentType", t)));
    }
  }

  /**
   * Association from a shell to the class of a submodel it references, with the cardinality
   * qualifier of the submodel (default 1).
   */
  private void submodelAssociation(CdClass shell, String name, JsonNode ref) {
    String smId = lastKeyValue(ref).orElse(null);
    JsonNode sm = smId == null ? null : ctx.submodelsById().get(smId);
    Optional<CdClass> target = smId == null ? Optional.empty() : ctx.classAt(smId);
    if (sm == null || target.isEmpty()) {
      cd.warn("Shell " + name + ": referenced submodel " + smId + " is not part of the input");
      shell.addComment("submodel " + smId + " (not part of the input)");
      return;
    }
    String role = shell.reserveMember(
        memberName(text(sm, "idShort").orElse(target.get().name)), "assoc:" + target.get().key);
    cd.addAssociation(
        Association.directed(shell, target.get(), role, cardinality(sm, Card.ONE)));
  }
}
