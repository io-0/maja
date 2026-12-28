package net.io_0.maja;

import lombok.Data;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldNameConstants;
import net.io_0.maja.mapping.GenericType;
import net.io_0.maja.mapping.Mapper;
import net.io_0.maja.validation.PropertyConstraint;
import net.io_0.maja.validation.PropertyPredicates;
import net.io_0.maja.validation.PropertyValidator;
import net.io_0.maja.validation.Validation;
import net.io_0.maja.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.io_0.maja.validation.PropertyValidators.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Narrative:
 *   As a README reader
 *
 *   I want the code examples to work as described
 *   so that I can rely on them
 *
 * Keep in step with README.md.
 */
class ReadmeExampleTest {
  @Test
  void readmeQuickStart() {
    Person person = Mapper.fromJson("{\"lastName\":null}", Person.class);

    assertFalse(person.getProperty(Person.Fields.firstName).isAssigned());
    assertTrue(person.getProperty(Person.Fields.lastName).isAssigned());
    assertTrue(person.getProperty(Person.Fields.lastName).isNull());
    assertEquals("{\"lastName\":null}", Mapper.toJson(person));
  }

  @Test
  void readmeReadingAndWriting(@TempDir Path directory) throws IOException {
    Path file = Files.writeString(directory.resolve("person.yaml"), "firstName: Maja");

    Person person = Mapper.fromYaml(Files.readString(file), Person.class);

    assertEquals("Maja", person.getFirstName());
  }

  @Test
  void readmeNullVsAbsent() {
    Person person = new Person().setLastName(null);
    Property<String> lastName = person.getProperty(Person.Fields.lastName);
    List<String> calls = new ArrayList<>();

    lastName.ifAssigned(valueOrNull -> calls.add("update " + valueOrNull));
    lastName.ifAssigned(value -> calls.add("update " + value), () -> calls.add("clear"));
    lastName.ifUnassigned(() -> calls.add("keep"));
    person.unmarkPropertySet(Person.Fields.lastName);
    lastName.ifUnassigned(() -> calls.add("keep"));

    assertEquals(List.of("update null", "clear", "keep"), calls);

    Person named = new Person().setFirstName("Maja").setLastName("Doe");
    named.unmarkPropertySet(Person.Fields.lastName);
    assertEquals("{\"firstName\":\"Maja\"}", Mapper.toJson(named));
  }

  @Test
  void readmeFieldNames() {
    assertEquals("Maja", Mapper.fromJson("{\"first name\":\"Maja\"}", Named.class).getFirstName());
    assertEquals("Maja", Mapper.fromYaml("first name: Maja", Named.class).getFirstName());
    assertEquals("Maja", Mapper.fromMap(Map.of("first name", "Maja"), Named.class).getFirstName());
    assertEquals("[\"light-blue\",\"RED\"]", Mapper.toJson(List.of(Color.LIGHT_BLUE, Color.RED)));
  }

  @Test
  void readmeGenericTypes() {
    Map<String, List<Person>> persons = Mapper.fromJson(
      "{\"a\":[{\"firstName\":\"Maja\"}]}", new GenericType<Map<String, List<Person>>>() {});

    assertEquals("Maja", persons.get("a").get(0).getFirstName());
  }

  @Test
  void readmeDateAndTimeFormats() {
    Entry entry = Mapper.fromJson("{\"createdAt\":\"24.12.2026 18:30 +01:00\"}", Entry.class);

    assertEquals(OffsetDateTime.of(2026, 12, 24, 18, 30, 0, 0, ZoneOffset.ofHours(1)), entry.getCreatedAt());
  }

  @Test
  void readmeDurationFormats() {
    Entry entry = new Entry();
    entry.setTimeout(Duration.ofSeconds(90));

    assertEquals("{\"timeout\":90}", Mapper.toJson(entry));
  }

  @Test
  void readmePolymorphism() {
    String circle = "{\"shape\":{\"type\":\"circle\",\"radius\":2}}";
    String rectangle = "{\"shape\":{\"type\":\"rectangle\",\"width\":3,\"height\":4}}";

    assertInstanceOf(Circle.class, Mapper.fromJson(circle, Drawing.class).getShape());
    assertInstanceOf(Rectangle.class, Mapper.fromJson(rectangle, Drawing.class).getShape());
    assertEquals(circle, Mapper.toJson(Mapper.fromJson(circle, Drawing.class)));

    Mapper.Context context = Mapper.Context.ofInstantiators(
      Mapper.Instantiator.of(Shape.class, ShapeFactory::create)
    );
    assertInstanceOf(Square.class, Mapper.fromJson(circle, context, Drawing.class).getShape());
  }

  @Test
  void readmeMappingProblems() {
    PropertyIssues issues = PropertyIssues.of();

    Mapper.fromMap(Map.of("contentLength", "long"), issues.withPropertyNamePrefix("headers.")::add, Headers.class);
    Mapper.fromMap(Map.of("limit", "many"), issues.withPropertyNamePrefix("queryParams.")::add, QueryParams.class);

    assertTrue(issues.containsPropertyName("headers.contentLength"));
    assertTrue(issues.containsPropertyName("queryParams.limit"));

    Mapper.MappingException exception = assertThrows(Mapper.MappingException.class, () -> Mapper.fromJson(
      "{\"firstNmae\":\"Ann\"}", Mapper.Context.of().withUnknownFieldsReported(), Person.class));
    PropertyIssue unknownField = exception.getPropertyIssues().get(0);
    assertEquals("firstNmae", unknownField.getPropertyName());
    assertEquals("Unknown Field", unknownField.getIssue().getCode());
    assertEquals("no field has this name, did you mean firstName?", unknownField.getIssue().getMessage());
  }

  @Test
  void readmeValidation() {
    Person person = new Person().setFirstName("Maja").setLastName("Doe");

    Validation<Person> validation = PersonValidator.instance.validate(person);
    assertTrue(validation.isValid());
    assertSame(person, PersonValidator.instance.ensureValidity(person));
    assertThrows(Validator.ValidationException.class, () -> PersonValidator.instance.ensureValidity(new Person()));

    Contact contact = new Contact();
    contact.setNicknames(List.of("M"));
    contact.setFriend(new Person());
    PropertyIssues issues = ContactValidator.instance.validate(contact).getPropertyIssues();
    assertTrue(issues.containsPropertyName("address"));
    assertEquals(3, issues.size());

    PropertyValidator<String> capitalized = PropertyValidator.of(
      PropertyPredicates.unassignedOrNullOr(property -> property.getValue().matches("\\p{Lu}.*")),
      PropertyIssue.Issue.of("Capitalization Violation", "Must start with a capital letter")
    );
    assertFalse(Validator.of(PropertyConstraint.on(Person.Fields.firstName, capitalized))
      .validate(new Person().setFirstName("maja")).isValid());
  }

  @Test
  void readmeObjectValidationWithOwnException() {
    Validator<Person> consistentNames = person -> {
      PropertyIssues issues = PropertyIssues.of();

      if (person.getLastName() != null && person.getFirstName() == null) {
        issues.add(PropertyIssue.of(Person.Fields.firstName, "Required Violation", "Is required when lastName is given"));
      }
      if (person.getFirstName() != null && person.getFirstName().equals(person.getLastName())) {
        issues.add(PropertyIssue.of(Person.Fields.lastName, "Name Violation", "Must differ from firstName"));
      }

      return Validation.of(person, issues);
    };
    Validator<Person> strictPersonValidator = PersonValidator.instance.and(consistentNames);

    BadRequestException exception = assertThrows(BadRequestException.class, () -> strictPersonValidator.ensureValidity(
      new Person().setFirstName("Maja").setLastName("Maja"),
      invalid -> new BadRequestException(invalid.getPropertyIssues())));

    assertTrue(exception.getPropertyIssues().containsPropertyName(Person.Fields.lastName));
  }

  @Test
  void readmeBringingItAllTogether() {
    String json = "{ \"firstName\": \"Maja\" }";
    PropertyIssues mappingIssues = PropertyIssues.of();

    Person person = Mapper.fromJson(json, mappingIssues::add, Person.class);

    Person validPerson = Validator.of(mappingIssues).and(PersonValidator.instance).ensureValidity(person);

    Property<String> firstName = validPerson.getProperty(Person.Fields.firstName);
    Property<String> lastName = validPerson.getProperty(Person.Fields.lastName);

    List<String> prints = new ArrayList<>();
    firstName.ifAssigned(valueOrNull -> prints.add(valueOrNull));
    lastName.ifUnassigned(() -> prints.add("lastName was absent"));
    assertEquals(List.of("Maja", "lastName was absent"), prints);
  }

  @Getter
  @FieldNameConstants
  public static class Person extends PropertyBundle {
    private String firstName;
    private String lastName;

    public Person setFirstName(String value) {
      this.firstName = value;
      markPropertySet(Fields.firstName);
      return this;
    }

    public Person setLastName(String value) {
      this.lastName = value;
      markPropertySet(Fields.lastName);
      return this;
    }
  }

  public interface PersonValidator {
    Validator<Person> instance = Validator.of(
      PropertyConstraint.on(Person.Fields.firstName, required, notNull, minLength(2)),
      PropertyConstraint.on(Person.Fields.lastName, notNull)
    );
  }

  @Getter @Setter
  public static class Named {
    @WithUnconventionalName("first name")
    private String firstName;
  }

  public enum Color {
    @WithUnconventionalName("light-blue") LIGHT_BLUE,
    RED
  }

  @Getter @Setter
  public static class Entry {
    @WithFormat("dd.MM.yyyy HH:mm XXX")
    private OffsetDateTime createdAt;
    @WithFormat("seconds")
    private Duration timeout;
  }

  @Data
  public static class Drawing {
    private Shape shape;
  }

  public interface Shape {
    static Shape from(Map<String, Object> data) {
      return switch ((String) data.get("type")) {
        case "circle" -> Mapper.fromMap(data, Circle.class);
        case "rectangle" -> Mapper.fromMap(data, Rectangle.class);
        default -> throw new IllegalArgumentException("Unknown shape type: " + data.get("type"));
      };
    }
  }

  @Data
  public static class Circle implements Shape {
    private String type;
    private int radius;
  }

  @Data
  public static class Rectangle implements Shape {
    private String type;
    private int width;
    private int height;
  }

  public static class Square implements Shape {
  }

  public static class ShapeFactory {
    public static Shape create(Map<String, Object> data) {
      return new Square();
    }
  }

  @Getter @Setter
  public static class Headers {
    private Integer contentLength;
  }

  @Getter @Setter
  public static class QueryParams {
    private Integer limit;
  }

  @Getter @Setter
  public static class Contact {
    private Named address;
    private List<String> nicknames;
    private Person friend;
  }

  public interface AddressValidator {
    Validator<Named> instance = Validator.of(PropertyConstraint.on("firstName", notNull));
  }

  public interface ContactValidator {
    Validator<Contact> instance = Validator.of(
      PropertyConstraint.on("address", notNull, valid(AddressValidator.instance)),
      PropertyConstraint.on("nicknames", each(notNull, minLength(2))),
      PropertyConstraint.on("friend", valid(lazy(() -> PersonValidator.instance)))
    );
  }

  @Getter
  @RequiredArgsConstructor
  public static class BadRequestException extends RuntimeException {
    private final transient PropertyIssues propertyIssues;
  }
}
