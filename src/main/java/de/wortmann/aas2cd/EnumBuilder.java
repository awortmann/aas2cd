package de.wortmann.aas2cd;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.List;
import java.util.Optional;

/**
 * Turns the allowed values of a property into an enum: the IEC 61360 value list of its concept,
 * else a {@code FormChoices} qualifier. Boolean properties keep their type. Enums are merged
 * like classes (by semanticId); their constants are the union of all values.
 */
final class EnumBuilder {

  /** Allowed values and where they come from (for the comment above the enum). */
  private record ValueList(List<String> values, String source) {}

  private final TranslationContext ctx;

  /**
   * Creates an enum builder.
   *
   * @param ctx the translation context
   */
  EnumBuilder(TranslationContext ctx) {
    this.ctx = ctx;
  }

  /**
   * The enum for a property, if it has allowed values.
   *
   * @param property the Property element
   * @param idShort its idShort, which names the enum
   * @param valueType its XSD value type
   * @param path its element path, identifying the enum without semanticId
   * @param ownerName name of the owning class, used on name clashes
   * @return the enum, or empty if the property has no allowed values or is boolean
   */
  Optional<CdEnum> enumFor(JsonNode property, String idShort, String valueType, String path,
      String ownerName) {
    Optional<ValueList> values = "xs:boolean".equals(valueType)
        ? Optional.empty() : valueList(property);
    if (values.isEmpty()) {
      return Optional.empty();
    }
    TypeKey key = TypeKey.enumOf(ctx.typeKey(property, TypeKey.path(path)));
    Optional<CdEnum> existing = ctx.cd().enumByKey(key);
    CdEnum en = existing.orElseGet(
        () -> ctx.cd().createEnum(key, ctx.uniqueTypeName(idShort, ownerName)));
    if (existing.isEmpty()) {
      en.addComment("values of " + idShort + " (" + values.get().source() + ")");
    }
    values.get().values().forEach(v -> addConstant(en, v));
    return Optional.of(en);
  }

  /**
   * The IEC 61360 value list of the property's concept, else its FormChoices, else the
   * alternatives of its {@code SMT/AllowedValue}.
   */
  private Optional<ValueList> valueList(JsonNode property) {
    List<String> fromConcept = ctx.concepts().of(property).valueList();
    if (!fromConcept.isEmpty()) {
      return Optional.of(new ValueList(fromConcept, "IEC 61360 value list"));
    }
    return Qualifiers.formChoices(property).map(v -> new ValueList(v, "FormChoices"))
        .or(() -> Qualifiers.allowedValueAlternatives(property)
            .map(v -> new ValueList(v, "SMT/AllowedValue")));
  }

  /**
   * Adds a value as UPPER_SNAKE_CASE constant, numbered on collisions; the original value is
   * kept as comment if it differs from the constant.
   */
  private static void addConstant(CdEnum en, String value) {
    if (en.constants().containsValue(value)) {
      return;
    }
    String base = Naming.enumConstant(value);
    String constant = base;
    for (int i = 2; en.constants().containsKey(constant); i++) {
      constant = base + "_" + i;
    }
    en.addConstant(constant, value);
    if (!constant.equals(value)) {
      en.addComment(constant + " = \"" + value + "\"");
    }
  }
}
