package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.OdContext.where;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Values of SubmodelElementLists that become attribute values: lists of data elements and lists
 * of lists. Values are written in the innermost type of the attribute; collections and entities
 * in nested lists become named objects inside the list value.
 */
final class OdListValues {

  /** Fills an object for a collection or entity with the values of its elements. */
  @FunctionalInterface
  interface StructuredFiller {
    /**
     * Fills the object.
     *
     * @param o the object
     * @param element the collection or entity
     * @param path its element path
     */
    void fill(OdObject o, JsonNode element, String path);
  }

  private final OdContext ctx;
  private final StructuredFiller filler;

  /**
   * Creates the list values of one object diagram.
   *
   * @param ctx the state of the object diagram
   * @param filler fills objects for collections and entities in nested lists
   */
  OdListValues(OdContext ctx, StructuredFiller filler) {
    this.ctx = ctx;
    this.filler = filler;
  }

  /**
   * Values of the items of a list of data elements, or of a list of lists. Collections and
   * entities in nested lists become objects named after their idShort (allowed since metamodel
   * V3.1) or, without one, {@code <attribute>_<i>_<j>}, typed by the
   * innermost type of the attribute; they are registered under their element path, so that
   * references and relationships can link them.
   *
   * @param owner the object whose attribute receives the value
   * @param a the attribute
   * @param items the items of the list
   * @param path element path of the list
   * @param nameBase name prefix for objects in the list
   * @return the list value
   */
  ListValue of(OdObject owner, Attribute a, JsonNode items, String path, String nameBase) {
    List<Value> values = new ArrayList<>();
    for (int i = 0; i < items.size(); i++) {
      JsonNode item = items.get(i);
      switch (modelType(item)) {
        case "Property", "File" -> text(item, "value")
            .ifPresent(v -> values.add(ctx.literal(owner, a, v)));
        case "MultiLanguageProperty" -> {
          if (ctx.fits(owner, a, true)) {
            values.add(ctx.multiLanguageText(item.path("value")));
          }
        }
        case "SubmodelElementList" -> values.add(of(owner, a, item.path("value"),
            childPath(path, i), nameBase + "_" + i));
        case "SubmodelElementCollection", "Entity" -> itemObject(owner, a, item,
            childPath(path, i), text(item, "idShort").map(Naming::memberName)
                .orElse(nameBase + "_" + i))
            .ifPresent(values::add);
        default -> ctx.od().warn(where(owner, a.name) + ": list item of type "
            + modelType(item) + " omitted");
      }
    }
    return new ListValue(values);
  }

  /** A named object for a collection or entity in a nested list, with its own values. */
  private Optional<Value> itemObject(OdObject owner, Attribute a, JsonNode item, String path,
      String name) {
    String typeName = OdLiterals.leafType(a);
    Optional<CdClass> type = ctx.cd().classByName(typeName);
    if (type.isEmpty()) {
      ctx.od().warn(where(owner, a.name) + ": type " + typeName + " is no class; "
          + modelType(item) + " omitted");
      return Optional.empty();
    }
    OdObject o = new OdObject(ctx.uniqueName(name), type.get());
    ctx.register(path, o);
    filler.fill(o, item, path);
    return Optional.of(new ObjectValue(o));
  }
}
