# Maja

## About
**Ma**ps **Ja**va Objects to JSON (or YAML or Maps) and back without information loss.
Provides validators to tighten mapping.

Combining those features enables one to implement e.g. [OpenAPI Specification](https://github.com/OAI/OpenAPI-Specification).

**Contents:** [Getting Started](#getting-started) · [Comparison](#maja-or-jjj) · [Reading and Writing](#reading-and-writing) · [Null vs. Absent](#null-vs-absent) · [Field Names](#field-names) · [Generic Types](#generic-types) · [Date and Time Formats](#date-and-time-formats) · [Polymorphism](#polymorphism) · [Mapping Problems](#mapping-problems) · [Validation](#validation) · [Validators](#built-in-property-validators) · [Error Codes](#property-issue-error-codes)

### Information loss?
A property in JSON can have a value (null or otherwise) or be absent/undefined. A property in Java can't be absent/undefined at runtime. There are multiple ways to deal with that in Java. Since Java 8 one could e.g. utilize `Optional` for properties where this difference matters. Maja's approach is to store in a `Set` if a property was set.

Furthermore, JSON naming conventions are not as strict as in Java. Maja's approach to deal with this are `@WithUnconventionalName` Annotations.

## Getting Started
### Installation
Maja requires Java 25. Use Maven or Gradle, e.g. add repository and dependency to `build.gradle`:
```Gradle
repositories {
  ...
  maven { url "https://jitpack.io" }
  ...
}
```
```Gradle
dependencies {
  ...
  implementation "com.github.io-0:maja:1.8.6"
  ...
}
```

### Quick Start
Extend `PropertyBundle` and mark in each setter that the property was set. This example uses fluent setters and Lombok annotations. `@FieldNameConstants` provides constants like `Person.Fields.firstName`, which also help with [validation](#validation):
```Java
@Getter
@FieldNameConstants
public class Person extends PropertyBundle {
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
```
Now `null` and absent stay apart, from reading to writing:
```Java
Person person = Mapper.fromJson("{\"lastName\":null}", Person.class);

person.getProperty(Person.Fields.firstName).isAssigned(); // false, it was absent
person.getProperty(Person.Fields.lastName).isAssigned();  // true
person.getProperty(Person.Fields.lastName).isNull();      // true, it was set to null

Mapper.toJson(person); // {"lastName":null}
```
If you don't need that difference, any POJO with getters and setters works too.

## Maja or JJJ?
Maja aims to make JSON and YAML mapping simple. It's one small API of its own, so your code doesn't depend on the mapper underneath. [Jackson](https://github.com/FasterXML/jackson), [Jakarta Validation](https://beanvalidation.org) and [JsonNullable](https://github.com/OpenAPITools/jackson-databind-nullable) together are one established alternative (with far more people maintaining them).

| | Maja | Jackson + Jakarta Validation + JsonNullable |
|---|---|---|
| Setup | One library, static `Mapper` | Three libraries to combine |
| `null` vs. absent | Plain field types, setters mark what was set | `JsonNullable<T>` wrapper per field |
| Mapping and validation problems | One list, same format | Two steps, two formats |
| Misspelled fields | Can be reported, with "did you mean" | Can be reported, with the known fields |
| Validation rules | Composable Java code | Mostly annotations |
| Framework and tool support | Little | Broad, e.g. Spring and OpenAPI Generator |
| Advanced mapping (streaming, custom serializers) | Not offered | Extensive |

## Usage
### Reading and Writing
All mapping is done by static methods of `Mapper`:

| Format | Read from `String` | Read from `Reader` | Write to `String` | Write to `Writer` |
|---|---|---|---|---|
| JSON | `fromJson` | `readJson` | `toJson` | `writeJson` |
| YAML | `fromYaml` | `readYaml` | `toYaml` | `writeYaml` |
| Map | `fromMap` (from a `Map`) | | `toMap` (to a `Map`) | |

For example, loading a YAML file:
```Java
Person person = Mapper.fromYaml(Files.readString(Path.of("person.yaml")), Person.class);
```

### Null vs. Absent
A `Property` lets you act on each case without checking flags yourself:
```Java
Property<String> lastName = person.getProperty(Person.Fields.lastName);

lastName.ifAssigned(valueOrNull -> update(valueOrNull));  // value or null
lastName.ifAssigned(value -> update(value), () -> clear()); // value and null handled apart
lastName.ifUnassigned(() -> keep());                      // absent
```
Marks can be reset. An unmarked property counts as absent again and is not written, even if it holds a value:
```Java
person.unmarkPropertySet(Person.Fields.lastName);
```
This relies on setters calling `markPropertySet`, so write them by hand. Lombok's `@Setter`, `@Builder` and `@AllArgsConstructor` don't mark anything.

### Field Names
Names in JSON, YAML and `Map`s are matched with Java field names, ignoring the case of the first letter. Where a name can't be expressed in Java, use `@WithUnconventionalName`:
```Java
@WithUnconventionalName("first name")
private String firstName;
```
It works on enum constants too:
```Java
public enum Color {
  @WithUnconventionalName("light-blue") LIGHT_BLUE,
  RED
}
```

### Generic Types
Simple generic types can be listed, e.g. `Mapper.fromJson(json, List.class, Person.class)`. Nested ones need a `GenericType`, which works to any depth:
```Java
Map<String, List<Person>> persons = Mapper.fromJson(json, new GenericType<Map<String, List<Person>>>() {});
```
Use concrete types there, as a type variable like `T` from a generic method is not resolved.

### Date and Time Formats
Dates and times are ISO 8601 by default, a field can use its own pattern instead:
```Java
@WithFormat("dd.MM.yyyy HH:mm XXX")
private OffsetDateTime createdAt; // "24.12.2026 18:30 +01:00"
```
It works for `LocalDate`, `LocalDateTime`, `LocalTime`, `OffsetDateTime`, `ZonedDateTime` and `Instant` fields, not for collections of them.
The last three need the offset in the pattern.

### Polymorphism
A field may hold different classes behind a common interface, so Maja needs to be told which one to create:
```Java
@Data
public class Drawing {
  private Shape shape; // {"shape":{"type":"circle","radius":2}} or {"shape":{"type":"rectangle","width":3,"height":4}}
}
```
You decide, with a factory method that gets the object's data as a `Map`. Here `Circle` and `Rectangle` are POJOs implementing `Shape`, each with a `type` field so it is kept when writing (`PropertyBundle`s work the same way):
```Java
public interface Shape {
  static Shape from(Map<String, Object> data) {
    return switch ((String) data.get("type")) {
      case "circle" -> Mapper.fromMap(data, Circle.class);
      case "rectangle" -> Mapper.fromMap(data, Rectangle.class);
      default -> throw new IllegalArgumentException("Unknown shape type: " + data.get("type"));
    };
  }
}
```
Maja finds it by its signature, so the name is up to you. It looks for a static or default method of the interface that takes a `Map<String, Object>` and returns the interface type.

If you can't or don't want to change the interface, pass an `Instantiator` instead:
```Java
Mapper.Context context = Mapper.Context.ofInstantiators(
  Mapper.Instantiator.of(Shape.class, ShapeFactory::create)
);
Drawing drawing = Mapper.fromJson(json, context, Drawing.class);
```

### Mapping Problems
If something can't be mapped, a `MappingException` is thrown, its `getPropertyIssues()` lists what went wrong per property.
Alternatively, pass an issue collector. Mapping then carries on, leaving failed fields empty:
```Java
PropertyIssues issues = PropertyIssues.of();
Person person = Mapper.fromJson(json, issues::add, Person.class);
```

When several inputs report into the same list, e.g. the headers and query parameters of a request, a prefix tells them apart:
```Java
Headers headers = Mapper.fromMap(headerMap, issues.withPropertyNamePrefix("headers.")::add, Headers.class);
QueryParams params = Mapper.fromMap(paramMap, issues.withPropertyNamePrefix("queryParams.")::add, QueryParams.class);
// issues are named like headers.contentLength or queryParams.limit
```

Fields unknown to the target type are ignored, unless you ask for them, e.g. to catch misspellings:
```Java
Mapper.fromJson("{\"firstNmae\":\"Ann\"}", Mapper.Context.of().withUnknownFieldsReported(), Person.class);
// firstNmae: Unknown Field, no field has this name, did you mean firstName?
```
Types built by an `Instantiator` or factory method are not checked.

A `Context` combines these options, e.g. `Mapper.Context.ofPropertyIssueConsumer(issues::add).withUnknownFieldsReported()`.

### Validation
To further tighten the mapping, validators can be defined per property:
```Java
import static net.io_0.maja.validation.PropertyValidators.*; // required, notNull, minLength, ...

public interface PersonValidator {
  Validator<Person> instance = Validator.of(
    PropertyConstraint.on(Person.Fields.firstName, required, notNull, minLength(2)),
    PropertyConstraint.on(Person.Fields.lastName, notNull)
  );
}
```
`validate` returns a `Validation` to inspect, `ensureValidity` returns the object or throws a `Validator.ValidationException`:
```Java
Validation<Person> validation = PersonValidator.instance.validate(person);
validation.isValid();
validation.getPropertyIssues();

Person validPerson = PersonValidator.instance.ensureValidity(person);
```
Nested objects are validated with `valid`, the elements of collections and maps with `each`:
```Java
PropertyConstraint.on("address", notNull, valid(AddressValidator.instance)),
PropertyConstraint.on("nicknames", each(notNull, minLength(2)))
```
For recursive structures wrap the validator in `lazy`, e.g. `valid(lazy(() -> PersonValidator.instance))`.

Own rules can check a single property:
```Java
PropertyValidator<String> capitalized = PropertyValidator.of(
  PropertyPredicates.unassignedOrNullOr(property -> property.getValue().matches("\\p{Lu}.*")),
  PropertyIssue.Issue.of("Capitalization Violation", "Must start with a capital letter")
);
```
Or the whole object, when fields depend on each other. Collect an issue per broken rule, so all of them are reported at once:
```Java
Validator<Person> consistentNames = person -> {
  PropertyIssues issues = PropertyIssues.of();

  if (person.getLastName() != null && person.getFirstName() == null) {
    issues.add(PropertyIssue.of(Person.Fields.firstName, "Required Violation", "Is required when lastName is given"));
  }
  if (person.getFirstName() != null && person.getFirstName().equals(person.getLastName())) {
    issues.add(PropertyIssue.of(Person.Fields.lastName, "Name Violation", "Must differ from firstName"));
  }

  return Validation.of(person, issues); // valid if there are no issues
};

Validator<Person> strictPersonValidator = PersonValidator.instance.and(consistentNames);
```

A web service usually wants its own exception, e.g. one answered with "400 Bad Request". `ensureValidity` takes a function creating it:
```Java
Person validPerson = strictPersonValidator.ensureValidity(person,
  invalid -> new BadRequestException(invalid.getPropertyIssues())); // your class
```
See [Built In Property Validators](#built-in-property-validators) for what is available out of the box.

### Bringing It All Together
Mapping issues can be fed into validation, which then throws one exception containing all problems:
```Java
String json = "{ \"firstName\": \"Maja\" }";
PropertyIssues mappingIssues = PropertyIssues.of();

Person person = Mapper.fromJson(json, mappingIssues::add, Person.class);

Person validPerson = Validator.of(mappingIssues).and(PersonValidator.instance).ensureValidity(person);

Property<String> firstName = validPerson.getProperty(Person.Fields.firstName);
Property<String> lastName = validPerson.getProperty(Person.Fields.lastName);

firstName.ifAssigned(valueOrNull -> System.out.println(valueOrNull)); // prints 'Maja'
lastName.ifUnassigned(() -> System.out.println("lastName was absent")); // prints 'lastName was absent'
```
For further examples check the [tests](src/test/java/net/io_0/maja).

## Built In Property Validators
They are found in `PropertyValidators`. Most only act if a non null value is present. If this is not desired, combine the validator with `required`, `notNull` or both. For POJOs every property counts as present, so `required` needs a `PropertyBundle`.

### All Types
  * notNull
  * required
  * valid (for validator stacking)
  * lazy (for validator stacking)

### String Types
  * pattern
  * passwordFormat
  * binaryFormat
  * byteFormat
  * emailFormat
  * hostnameFormat
  * ipV4Format
  * ipV6Format
  * maxLength
  * minLength
  * urlFormat

### Integer, Long, Float, Double, BigDecimal Types
  * exclusiveMaximum
  * exclusiveMinimum
  * maximum
  * minimum
  * multipleOf

### Collection and Map Types
  * maxItems
  * minItems
  * each (for validator stacking)

## Property Issue Error Codes
### From Mapping
  * Weird String Value
  * Instantiation Problem
  * Weird Key
  * Weird Number Value
  * Unexpected Token
  * Missing Instantiator
  * Null Value
  * Unknown Field, only with `withUnknownFieldsReported()`

### From Validation
  * Not Null Violation
  * Required Violation
  * Pattern Violation, '%value%'
  * Password Format Violation
  * Binary Format Violation
  * Byte Format Violation
  * Email Format Violation
  * Hostname Format Violation
  * IP V4 Format Violation
  * IP V6 Format Violation
  * Url Format Violation
  * Max Length Violation, %value%
  * Min Length Violation, %value%
  * Exclusive Maximum Violation, %value%
  * Exclusive Minimum Violation, %value%
  * Maximum Violation, %value%
  * Minimum Violation, %value%
  * Multiple Of Violation, %value%
  * Max Items Violation, %value%
  * Min Items Violation, %value%
