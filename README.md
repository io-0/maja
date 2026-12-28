# Maja

## About
**Ma**ps **Ja**va objects to JSON, YAML or `Map`s and back without losing information, and validates them with plain Java code.

JSON/YAML and Java don't fit perfectly. A property in JSON/YAML can have a value, be `null` or be absent, a field in Java can't be absent. And JSON/YAML names can be anything, like `"e-mail"` or `"first name"`, Java names can't. Maja bridges that gap by remembering which properties were set, and with `@WithUnconventionalName` for names Java can't express.

### Why Maja?
- **Simple and ready wherever you are.** One static `Mapper`, no setup and no framework needed, e.g. `Mapper.toJson(person)` works in a `main` method, a test or a web service alike. That's why options live on your types, e.g. `@WithFormat` on a field, rather than in a mapper configuration you'd have to pass around.
- **`null` and absent stay apart, with plain types.** `{"name":null}` and `{}` mean different things, e.g. in an update request "clear the name" versus "leave it as it is". Other approaches wrap every field, e.g. in `Optional` or `JsonNullable`, which makes models noisy and every access an unwrap. Maja keeps fields as they are, a `String` stays a `String`, and simply remembers in a `Set` which properties were set. The price is a setter that marks it (I recommend fluent ones anyway, they chain like a builder). Don't need the difference? Plain POJOs and `Record` work too.
- **All problems at once, per field.** Mapping doesn't stop at the first problem. Mapping and validation report into the same list, each issue with the field's name, a stable code and a readable message, e.g. `age -> Weird String Value ('abc' is not a valid Integer)`. Just what an error response needs.
- **Validation is plain Java.** Rules are small functions you combine and test like any other code, including rules where fields depend on each other, which annotations struggle with.
- **One small API of its own.** Maja uses Jackson underneath but doesn't expose it, so it can move to something better one day without your code noticing. The price is fewer escape hatches, see [Anything Else](#anything-else).

Together this makes Maja a good fit for implementing APIs, e.g. ones described with the [OpenAPI Specification](https://github.com/OAI/OpenAPI-Specification).

**Contents:** [Getting Started](#getting-started) · [Comparison](#maja-or-jjj) · [Reading and Writing](#reading-and-writing) · [Null vs. Absent](#null-vs-absent) · [Field Names](#field-names) · [Generic Types](#generic-types) · [Date and Time Formats](#date-and-time-formats) · [Polymorphism](#polymorphism) · [Anything Else](#anything-else) · [Mapping Problems](#mapping-problems) · [Validation](#validation) · [Validators](#built-in-property-validators) · [Error Codes](#property-issue-error-codes)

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
  implementation "com.github.io-0:maja:2.0.0"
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
If you don't need that difference, any POJO with getters and setters or any record works too.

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
| Advanced mapping (streaming, custom serializers) | Not offered, but see [Anything Else](#anything-else) | Extensive |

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

Durations are ISO 8601 too, or a number with `@WithFormat("seconds")` or `@WithFormat("millis")`:
```Java
@WithFormat("seconds")
private Duration timeout; // 90 instead of "PT1M30S"
```
Seconds are written as the shortest exact number, like `90`, `90.5` or `-1.5`.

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

### Anything Else
Maja keeps the library it uses underneath to itself, so that library's annotations, like Jackson's `@JsonProperty` or `@JsonIgnore`, are ignored. Use `@WithUnconventionalName` for names.

Where Maja can't map something the way you need, take it as a `Map` and map it yourself. A `Map<String, Object>` field holds any JSON object as it is, with nested values as `Map`, `List`, `String`, `Number`, `Boolean` or `null`:
```Java
private Map<String, Object> settings; // whatever the client sends

Settings settings = Mapper.fromMap(request.getSettings(), Settings.class); // later, once you know what it is
```

### Mapping Problems
If something can't be mapped, a `MappingException` is thrown, its `getPropertyIssues()` lists what went wrong per property.
Alternatively, pass an issue collector. Mapping then carries on, leaving failed fields empty (`null`, or the default for primitives like `0` and `false`):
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
A `Validation` is either `Valid` or `Invalid`, so it can be switched over without a default branch:
```Java
switch (PersonValidator.instance.validate(person)) {
  case Validation.Valid<Person> valid -> save(person);
  case Validation.Invalid<Person> invalid -> report(invalid.getPropertyIssues());
}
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
