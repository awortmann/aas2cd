package de.wortmann.aas2cd.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Lightweight intermediate representation of a CD4Code class diagram. The translator fills it,
 * {@link de.wortmann.aas2cd.CdPrinter} renders it as CD4Code text and
 * {@link de.wortmann.aas2cd.PlantUmlPrinter} as PlantUML.
 *
 * <p>Classes and enums share one namespace of type names and are identified by a
 * translator-internal key (a semanticId or an element path), so that several AAS elements can
 * be merged into one type.
 */
public final class CdModel {

  /**
   * A stereotype value {@code <<key>>} or {@code <<key="value">>}.
   *
   * @param key name of the stereotype
   * @param value value of the stereotype, {@code null} for a stereotype without value
   */
  public record Stereotype(String key, String value) {

    /**
     * Stereotype without value.
     *
     * @param key name of the stereotype
     * @return the stereotype {@code <<key>>}
     */
    public static Stereotype of(String key) {
      return new Stereotype(key, null);
    }

    /**
     * Stereotype with value.
     *
     * @param key name of the stereotype
     * @param value value of the stereotype
     * @return the stereotype {@code <<key="value">>}
     */
    public static Stereotype of(String key, String value) {
      return new Stereotype(key, value);
    }
  }

  /** UML multiplicity, restricted to the four cardinalities used by IDTA submodel templates. */
  public enum Card {
    /** Exactly one: {@code 1}. */
    ONE("1"),
    /** At most one: {@code 0..1}. */
    OPTIONAL("0..1"),
    /** Any number: {@code *}. */
    MANY("*"),
    /** At least one: {@code 1..*}. */
    SOME("1..*");

    /** UML notation of the multiplicity. */
    public final String text;

    /** @param text UML notation of the multiplicity */
    Card(String text) {
      this.text = text;
    }

    /**
     * Whether the lower bound is 0.
     *
     * @return true for {@code 0..1} and {@code *}
     */
    public boolean allowsZero() {
      return this == OPTIONAL || this == MANY;
    }

    /**
     * Whether the upper bound is unbounded.
     *
     * @return true for {@code *} and {@code 1..*}
     */
    public boolean allowsMany() {
      return this == MANY || this == SOME;
    }

    /**
     * The multiplicity with the given bounds.
     *
     * @param zero whether the lower bound is 0
     * @param many whether the upper bound is unbounded
     * @return the multiplicity
     */
    static Card of(boolean zero, boolean many) {
      if (many) {
        return zero ? MANY : SOME;
      }
      return zero ? OPTIONAL : ONE;
    }

    /**
     * Least upper bound: the multiplicity that admits both.
     *
     * @param other the other multiplicity
     * @return the widened multiplicity
     */
    public Card widen(Card other) {
      return of(allowsZero() || other.allowsZero(), allowsMany() || other.allowsMany());
    }
  }

  /**
   * CD4Code type for a base type and a multiplicity: {@code T}, {@code Optional<T>} or
   * {@code List<T>}. Primitive types are boxed inside generics.
   *
   * @param baseType the element type
   * @param card the multiplicity
   * @return the CD4Code type
   */
  public static String typeOf(String baseType, Card card) {
    return switch (card) {
      case ONE -> baseType;
      case OPTIONAL -> "Optional<" + boxed(baseType) + ">";
      case MANY, SOME -> "List<" + boxed(baseType) + ">";
    };
  }

  /**
   * Wrapper type of a primitive type, other types unchanged.
   *
   * @param type a CD4Code type
   * @return the type usable as generic argument
   */
  public static String boxed(String type) {
    return switch (type) {
      case "int" -> "Integer";
      case "long" -> "Long";
      case "double" -> "Double";
      case "float" -> "Float";
      case "boolean" -> "Boolean";
      default -> type;
    };
  }

  /** Counts in how many occurrences of its (merged) class a member was found. */
  public abstract static class Member {
    private int seenCount;
    private int lastOccurrence;

    /** Creates a member that was not seen yet. */
    protected Member() {}

    /**
     * Records that the member occurs in the given occurrence of its class; repeated calls with
     * the same occurrence count once.
     *
     * @param occurrence number of the occurrence, starting at 1
     */
    public void seenIn(int occurrence) {
      if (occurrence != lastOccurrence) {
        lastOccurrence = occurrence;
        seenCount++;
      }
    }

    /**
     * Number of occurrences of the class in which this member was found.
     *
     * @return the count
     */
    public int seen() {
      return seenCount;
    }
  }

  /**
   * Something that can carry stereotypes, documentation and comment lines. Documentation
   * explains the element (descriptions, definitions); comments are translation notes. Both are
   * printed above the element, documentation first.
   */
  public abstract static class Annotated extends Member {
    /** Stereotypes, printed in front of the element. */
    public final List<Stereotype> stereotypes = new ArrayList<>();
    /** Documentation lines, set once by the first occurrence that has documentation. */
    public final List<String> documentation = new ArrayList<>();
    /** Comment lines (translation notes), printed above the element. */
    public final List<String> comments = new ArrayList<>();

    /** Creates an element without stereotypes and comments. */
    protected Annotated() {}

    /**
     * Adds a stereotype unless an equal one is present.
     *
     * @param s the stereotype
     */
    public void addStereotype(Stereotype s) {
      if (!stereotypes.contains(s)) {
        stereotypes.add(s);
      }
    }

    /**
     * Whether a stereotype with this name is present, with or without value.
     *
     * @param key stereotype name
     * @return true if present
     */
    public boolean hasStereotypeKey(String key) {
      return stereotypes.stream().anyMatch(s -> s.key().equals(key));
    }

    /**
     * Sets the documentation unless the element already has some: when AAS elements are merged,
     * the first occurrence with documentation wins.
     *
     * @param lines documentation lines; ignored if empty
     */
    public void documentIfUndocumented(List<String> lines) {
      if (documentation.isEmpty()) {
        documentation.addAll(lines);
      }
    }

    /**
     * Adds a comment line unless an equal one is present.
     *
     * @param c the comment text without {@code //}
     */
    public void addComment(String c) {
      if (!comments.contains(c)) {
        comments.add(c);
      }
    }
  }

  /**
   * A method parameter.
   *
   * @param name parameter name
   * @param baseType element type
   * @param card multiplicity
   */
  public record Parameter(String name, String baseType, Card card) {

    /**
     * The CD4Code type of the parameter.
     *
     * @return {@code T}, {@code Optional<T>} or {@code List<T>}
     */
    public String type() {
      return typeOf(baseType, card);
    }
  }

  /** A method, translated from an AAS Operation. A null return type means {@code void}. */
  public static final class Method extends Annotated {
    /** Method name. */
    public final String name;
    /** Element type of the result, {@code null} for {@code void}. */
    public final String returnBaseType;
    /** Multiplicity of the result. */
    public final Card returnCard;
    /** Parameters in declaration order. */
    public final List<Parameter> parameters;

    /**
     * Creates a method.
     *
     * @param name method name
     * @param returnBaseType element type of the result, {@code null} for {@code void}
     * @param returnCard multiplicity of the result
     * @param parameters parameters in declaration order
     */
    public Method(String name, String returnBaseType, Card returnCard,
        List<Parameter> parameters) {
      this.name = name;
      this.returnBaseType = returnBaseType;
      this.returnCard = returnCard;
      this.parameters = List.copyOf(parameters);
    }

    /**
     * The CD4Code return type.
     *
     * @return {@code void} or the type of the result
     */
    public String returnType() {
      return returnBaseType == null ? "void" : typeOf(returnBaseType, returnCard);
    }

    /**
     * Signature without stereotypes, used to detect conflicting merged operations.
     *
     * @return e.g. {@code void setSpeed(double rpm)}
     */
    public String signature() {
      return returnType() + " " + name + "(" + parameters.stream()
          .map(p -> p.type() + " " + p.name()).reduce((a, b) -> a + ", " + b).orElse("") + ")";
    }
  }

  /**
   * An attribute. Its CD4Code type is derived from base type and multiplicity when printed.
   *
   * <p>When AAS elements are merged into one class, the attribute changes only in two ways: its
   * multiplicity widens ({@link #widenCard}), and a conflicting element type turns it into
   * {@code String} ({@link #mergeType}). It never narrows.
   */
  public static final class Attribute extends Annotated {
    /** Attribute name. */
    public final String name;
    private String baseType;
    private Card card;

    /**
     * Creates an attribute; add it to its class with {@link CdClass#addAttribute}.
     *
     * @param name attribute name
     * @param baseType element type
     * @param card multiplicity
     */
    public Attribute(String name, String baseType, Card card) {
      this.name = Objects.requireNonNull(name, "name");
      this.baseType = Objects.requireNonNull(baseType, "baseType");
      this.card = Objects.requireNonNull(card, "card");
    }

    /**
     * The element type.
     *
     * @return e.g. {@code double} or a class name
     */
    public String baseType() {
      return baseType;
    }

    /**
     * The multiplicity.
     *
     * @return the multiplicity
     */
    public Card card() {
      return card;
    }

    /**
     * Widens the multiplicity to cover {@code other} as well; it never narrows.
     *
     * @param other the multiplicity of a further occurrence
     */
    public void widenCard(Card other) {
      card = card.widen(Objects.requireNonNull(other, "other"));
    }

    /**
     * Merges the element type of a further occurrence: an equal type is kept, a different one
     * turns the attribute into {@code String}, which can hold the values of both.
     *
     * @param other the element type of the further occurrence
     * @return true if the types conflicted (the caller reports it)
     */
    public boolean mergeType(String other) {
      if (baseType.equals(other)) {
        return false;
      }
      baseType = "String";
      return true;
    }

    /**
     * The CD4Code type of the attribute.
     *
     * @return {@code T}, {@code Optional<T>} or {@code List<T>}
     */
    public String type() {
      return typeOf(baseType, card);
    }
  }

  /** A class. */
  public static final class CdClass extends Annotated {
    /** Prefix of the identity of attributes in {@link #reserveMember}. */
    public static final String ATTRIBUTE_IDENTITY = "attr:";
    /** Identity used to merge AAS elements into this class. */
    public final TypeKey key;
    /** Class name, unique among all type names of the diagram. */
    public final String name;
    private final Map<String, Attribute> attributes = new LinkedHashMap<>();
    private final Map<String, Attribute> attributesView = Collections.unmodifiableMap(attributes);
    /** Methods by name; AAS idShorts are unique per container, so there is no overloading. */
    private final Map<String, Method> methods = new LinkedHashMap<>();
    private final Map<String, Method> methodsView = Collections.unmodifiableMap(methods);
    private int occurrences;
    /** Member names (attributes and outgoing roles) mapped to an identity, to detect clashes. */
    private final Map<String, String> members = new LinkedHashMap<>();

    /**
     * Creates a class; use {@link CdModel#createClass}.
     *
     * @param key identity of the class
     * @param name class name
     */
    CdClass(TypeKey key, String name) {
      this.key = key;
      this.name = name;
    }

    /**
     * Starts the translation of a further AAS element merged into this class.
     *
     * @return the number of this occurrence, starting at 1
     */
    public int nextOccurrence() {
      occurrences++;
      return occurrences;
    }

    /**
     * Number of AAS elements (occurrences) merged into this class so far.
     *
     * @return the count; it only grows
     */
    public int occurrences() {
      return occurrences;
    }

    /**
     * The attributes by name, in the order they were added.
     *
     * @return a read-only view; add attributes with {@link #addAttribute}
     */
    public Map<String, Attribute> attributes() {
      return attributesView;
    }

    /**
     * Adds an attribute whose name was reserved for an attribute with {@link #reserveMember}
     * (identity {@code attr:...}), so that it cannot clash with a role.
     *
     * @param a the attribute
     * @return the attribute
     * @throws IllegalArgumentException if the name is not reserved for an attribute or the class
     *     has an attribute of that name already
     */
    public Attribute addAttribute(Attribute a) {
      String identity = members.get(a.name);
      if (identity == null || !identity.startsWith(ATTRIBUTE_IDENTITY)) {
        throw new IllegalArgumentException("name " + a.name + " of " + name
            + " is not reserved for an attribute");
      }
      if (attributes.putIfAbsent(a.name, a) != null) {
        throw new IllegalArgumentException("attribute " + a.name + " exists in " + name);
      }
      return a;
    }

    /**
     * Reserves the name and adds a new attribute, for attributes the translator defines itself.
     *
     * @param attributeName the attribute name, used unchanged
     * @param baseType element type
     * @param card multiplicity
     * @return the attribute
     * @throws IllegalArgumentException if the name is taken by another member
     */
    public Attribute addAttribute(String attributeName, String baseType, Card card) {
      String identity = ATTRIBUTE_IDENTITY + attributeName;
      String owner = members.get(attributeName);
      if (owner != null && !owner.equals(identity)) {
        throw new IllegalArgumentException("name " + attributeName + " of " + name
            + " is taken by " + owner);
      }
      reserveMember(attributeName, identity);
      return addAttribute(new Attribute(attributeName, baseType, card));
    }

    /**
     * The methods by name, in the order they were added.
     *
     * @return a read-only view; add methods with {@link #addMethod}
     */
    public Map<String, Method> methods() {
      return methodsView;
    }

    /**
     * Adds a method unless the class has one of that name already; the first one is kept.
     *
     * @param m the method
     * @return the method that was there before, or empty if {@code m} was added
     */
    public Optional<Method> addMethod(Method m) {
      return Optional.ofNullable(methods.putIfAbsent(m.name, m));
    }

    /**
     * Reserves a member name for the given identity. Returns the name to use: the preferred one
     * if it is free or already owned by the same identity, otherwise a numbered variant.
     *
     * @param preferred preferred member name
     * @param identity what the member represents, e.g. {@code attr:SerialNumber}
     * @return the reserved name
     */
    public String reserveMember(String preferred, String identity) {
      String candidate = preferred;
      for (int i = 2; members.containsKey(candidate) && !members.get(candidate).equals(identity);
          i++) {
        candidate = preferred + i;
      }
      members.put(candidate, identity);
      return candidate;
    }

    /**
     * Whether the class has a stereotype without value of the given name.
     *
     * @param key stereotype name
     * @return true if {@code <<key>>} is present
     */
    public boolean hasStereotype(String key) {
      return stereotypes.contains(Stereotype.of(key));
    }
  }

  /** An enumeration, translated from a value list or {@code FormChoices}. */
  public static final class CdEnum extends Annotated {
    /** Identity used to merge value lists into this enum. */
    public final TypeKey key;
    /** Enum name, unique among all type names of the diagram. */
    public final String name;
    private final Map<String, String> constants = new LinkedHashMap<>();
    private final Map<String, String> constantsView = Collections.unmodifiableMap(constants);

    /**
     * Creates an enum; use {@link CdModel#createEnum}.
     *
     * @param key identity of the enum
     * @param name enum name
     */
    CdEnum(TypeKey key, String name) {
      this.key = key;
      this.name = name;
    }

    /**
     * Constant names mapped to the original AAS values, in declaration order.
     *
     * @return a read-only view; add constants with {@link #addConstant}
     */
    public Map<String, String> constants() {
      return constantsView;
    }

    /**
     * Adds a constant.
     *
     * @param constant the constant name, an identifier
     * @param value the original AAS value
     * @throws IllegalArgumentException if the name is no identifier or the enum has it already
     */
    public void addConstant(String constant, String value) {
      if (!constant.matches("[A-Za-z_][A-Za-z0-9_]*")) {
        throw new IllegalArgumentException("constant " + constant + " is no identifier");
      }
      if (constants.putIfAbsent(constant, Objects.requireNonNull(value, "value")) != null) {
        throw new IllegalArgumentException("constant " + constant + " exists in " + name);
      }
    }
  }

  /**
   * A binary association or composition, navigable from left to right. Create it with
   * {@link #composition}, {@link #directed} or {@link #named}.
   */
  public static final class Association extends Annotated {
    /** Whether this is a composition (left is the whole). */
    public final boolean composition;
    /** Association name, {@code null} if unnamed. */
    public final String name;
    /** Source class. */
    public final CdClass left;
    /** Target class. */
    public final CdClass right;
    /** Role name of the target. */
    public final String rightRole;
    private Card leftCard;
    private Card rightCard;
    private boolean ordered;

    private Association(boolean composition, String name, CdClass left, CdClass right,
        String rightRole, Card rightCard) {
      this.composition = composition;
      this.name = name;
      this.left = left;
      this.leftCard = composition ? Card.ONE : Card.MANY;
      this.right = right;
      this.rightRole = rightRole;
      this.rightCard = Objects.requireNonNull(rightCard, "rightCard");
    }

    /**
     * Multiplicity at the source: {@code 1} for compositions, {@code *} otherwise; it widens
     * only when equal associations are merged ({@link CdModel#addAssociation}).
     *
     * @return the multiplicity
     */
    public Card leftCard() {
      return leftCard;
    }

    /**
     * Multiplicity at the target.
     *
     * @return the multiplicity
     */
    public Card rightCard() {
      return rightCard;
    }

    /**
     * Widens the multiplicity at the target to cover {@code other} as well; it never narrows.
     *
     * @param other the multiplicity to cover
     */
    public void widenRightCard(Card other) {
      rightCard = rightCard.widen(Objects.requireNonNull(other, "other"));
    }

    /**
     * Whether the target end is ordered ({@code {ordered}}).
     *
     * @return true if ordered
     */
    public boolean ordered() {
      return ordered;
    }

    /**
     * Sets whether the target end is ordered. Only a role with several targets can be ordered;
     * as multiplicities only widen, it stays so.
     *
     * @param ordered true for {@code {ordered}}
     * @throws IllegalStateException if {@code ordered} is true and the role has at most one
     *     target
     */
    public void setOrdered(boolean ordered) {
      if (ordered && !rightCard.allowsMany()) {
        throw new IllegalStateException("role " + rightRole + " [" + rightCard.text
            + "] has at most one target and cannot be ordered");
      }
      this.ordered = ordered;
    }

    /**
     * Composition {@code composition Whole -> (role) Part [card]}.
     *
     * @param whole the containing class
     * @param part the contained class
     * @param role role name of the part
     * @param card multiplicity of the part
     * @return the composition
     */
    public static Association composition(CdClass whole, CdClass part, String role, Card card) {
      return new Association(true, null, whole, part, role, card);
    }

    /**
     * Unnamed association {@code association [*] Source -> (role) Target [card]}.
     *
     * @param source the referencing class
     * @param target the referenced class
     * @param role role name of the target
     * @param card multiplicity of the target
     * @return the association
     */
    public static Association directed(CdClass source, CdClass target, String role, Card card) {
      return new Association(false, null, source, target, role, card);
    }

    /**
     * Named association {@code association name [*] Source -> (role) Target [card]}.
     *
     * @param name association name
     * @param source the first class
     * @param target the second class
     * @param role role name of the target
     * @param card multiplicity of the target
     * @return the association
     */
    public static Association named(String name, CdClass source, CdClass target, String role,
        Card card) {
      return new Association(false, name, source, target, role, card);
    }
  }

  /** Name of the class diagram. */
  public final String name;
  private String packageName;
  /** Names of the input files, for the header comment. */
  public final List<String> sources = new ArrayList<>();
  /** Notes about lossy or unusual translations, for the header comment and stderr. */
  public final List<String> warnings = new ArrayList<>();
  private final Map<TypeKey, CdClass> classesByKey = new LinkedHashMap<>();
  private final Map<TypeKey, CdEnum> enumsByKey = new LinkedHashMap<>();
  private final Map<String, Object> typesByName = new LinkedHashMap<>();
  private final Map<String, Association> associationsById = new LinkedHashMap<>();

  /**
   * Creates an empty class diagram.
   *
   * @param name name of the class diagram
   */
  public CdModel(String name) {
    this.name = name;
  }

  /**
   * The package of the class diagram.
   *
   * @return the package, {@code null} for none (also if it was set blank)
   */
  public String packageName() {
    return packageName == null || packageName.isBlank() ? null : packageName;
  }

  /**
   * Sets the package of the class diagram.
   *
   * @param packageName the package; {@code null} or blank for none
   */
  public void setPackageName(String packageName) {
    this.packageName = packageName;
  }

  /**
   * The class with the given key.
   *
   * @param key identity of the class
   * @return the class, if present
   */
  public Optional<CdClass> classByKey(TypeKey key) {
    return Optional.ofNullable(classesByKey.get(key));
  }

  /**
   * The class with the given name.
   *
   * @param name class name
   * @return the class, if present (empty also if the name denotes an enum)
   */
  public Optional<CdClass> classByName(String name) {
    return typesByName.get(name) instanceof CdClass c ? Optional.of(c) : Optional.empty();
  }

  /**
   * The enum with the given key.
   *
   * @param key identity of the enum
   * @return the enum, if present
   */
  public Optional<CdEnum> enumByKey(TypeKey key) {
    return Optional.ofNullable(enumsByKey.get(key));
  }

  /**
   * Whether a class or enum with this name exists.
   *
   * @param name type name
   * @return true if the name is taken
   */
  public boolean isTypeNameTaken(String name) {
    return typesByName.containsKey(name);
  }

  /**
   * Creates a class.
   *
   * @param key identity of the class, must be new
   * @param name class name, must not be taken
   * @return the new class
   */
  public CdClass createClass(TypeKey key, String name) {
    requireFree(key, name, classesByKey);
    CdClass c = new CdClass(key, name);
    classesByKey.put(key, c);
    typesByName.put(name, c);
    return c;
  }

  /**
   * Creates an enum.
   *
   * @param key identity of the enum, must be new
   * @param name enum name, must not be taken
   * @return the new enum
   */
  public CdEnum createEnum(TypeKey key, String name) {
    requireFree(key, name, enumsByKey);
    CdEnum e = new CdEnum(key, name);
    enumsByKey.put(key, e);
    typesByName.put(name, e);
    return e;
  }

  /** Fails if a type with this key or name exists. */
  private void requireFree(TypeKey key, String name, Map<TypeKey, ?> byKey) {
    if (byKey.containsKey(key) || typesByName.containsKey(name)) {
      throw new IllegalStateException("type key or name already in use: " + key + " / " + name);
    }
  }

  /**
   * All classes in creation order.
   *
   * @return the classes
   */
  public Collection<CdClass> classes() {
    return classesByKey.values();
  }

  /**
   * All enums in creation order.
   *
   * @return the enums
   */
  public Collection<CdEnum> enums() {
    return enumsByKey.values();
  }

  /**
   * All associations in creation order.
   *
   * @return the associations
   */
  public Collection<Association> associations() {
    return associationsById.values();
  }

  /**
   * Adds an association, or widens the multiplicities of an existing one with the same left
   * class, role and right class. Multiplicities only widen.
   *
   * @param a the association
   * @return the stored association
   * @throws IllegalArgumentException if the existing association is of the other kind
   *     (composition versus association): one role cannot be both
   */
  public Association addAssociation(Association a) {
    String id = associationId(a.left, a.rightRole, a.right);
    Association existing = associationsById.get(id);
    if (existing == null) {
      associationsById.put(id, a);
      return a;
    }
    if (existing.composition != a.composition) {
      throw new IllegalArgumentException("role " + a.rightRole + " of " + a.left.name
          + " is a " + (existing.composition ? "composition" : "association") + " already");
    }
    existing.widenRightCard(a.rightCard);
    existing.leftCard = existing.leftCard.widen(a.leftCard);
    return existing;
  }

  /**
   * A name for a named association that is unique in the diagram, as CD4Code requires. The
   * association that {@link #addAssociation} would merge with keeps its name; a name used by
   * another association is qualified with the source class ({@code hasPart} becomes
   * {@code entryNodeHasPart}) and, if still taken, numbered.
   *
   * @param name the preferred name
   * @param left source class
   * @param rightRole role of the target end
   * @param right target class
   * @return the name to construct the association with
   */
  public String associationName(String name, CdClass left, String rightRole, CdClass right) {
    Association existing = associationsById.get(associationId(left, rightRole, right));
    if (existing != null && existing.name != null) {
      return existing.name;
    }
    Set<String> used = new HashSet<>();
    associationsById.values().forEach(a -> used.add(a.name));
    if (!used.contains(name)) {
      return name;
    }
    String qualified = Character.toLowerCase(left.name.charAt(0)) + left.name.substring(1)
        + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    String candidate = qualified;
    for (int i = 2; used.contains(candidate); i++) {
      candidate = qualified + i;
    }
    return candidate;
  }

  private static String associationId(CdClass left, String rightRole, CdClass right) {
    return left.key + "->" + rightRole + ":" + right.key;
  }

  /**
   * Records a translation note once.
   *
   * @param message the note
   */
  public void warn(String message) {
    if (!warnings.contains(message)) {
      warnings.add(message);
    }
  }
}
