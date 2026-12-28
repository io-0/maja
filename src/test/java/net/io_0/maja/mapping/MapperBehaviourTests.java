package net.io_0.maja.mapping;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import net.io_0.maja.PropertyIssue;
import net.io_0.maja.PropertyIssues;
import net.io_0.maja.WithFormat;
import net.io_0.maja.WithUnconventionalName;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Month;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Narrative:
 *   As a mapper API consumer
 *
 *   I want mapping to behave the same, whatever is used internally
 *   so that upgrades don't break my application
 */
class MapperBehaviourTests {
  @Test
  void enumsAreMappedByConstantName() {
    Model model = Mapper.fromJson("{\"color\":\"RED\"}", Model.class);

    assertEquals(Color.RED, model.getColor());
    assertEquals("[\"RED\"]", Mapper.toJson(List.of(Color.RED)));
  }

  @Test
  void annotationsOfTheUnderlyingMapperAreIgnored() {
    Annotated annotated = Mapper.fromJson("{\"mail\":\"a@b.c\",\"secret\":\"s\"}", Annotated.class);

    assertEquals("a@b.c", annotated.getMail());
    assertEquals("s", annotated.getSecret());
    assertEquals("{\"mail\":\"a@b.c\",\"secret\":\"s\"}", Mapper.toJson(annotated));
  }

  @Test
  void recordsAreReadAndWritten() {
    Point point = Mapper.fromJson("{\"x\":1,\"label\":\"origin\"}", Point.class);

    assertEquals(new Point(1, "origin"), point);
    assertEquals("{\"x\":1,\"label\":\"origin\"}", Mapper.toJson(point));
  }

  @Test
  void propertiesKeepTheirDeclarationOrder() {
    assertEquals("{\"zebra\":1,\"apple\":2}", Mapper.toJson(new Unsorted()));
  }

  @Test
  void nullForPrimitiveIsReportedAsIssue() {
    PropertyIssues issues = PropertyIssues.of();

    Model model = Mapper.fromJson("{\"number\":null}", issues::add, Model.class);

    assertEquals(0, model.getNumber());
    assertEquals(1, issues.size());
    PropertyIssue issue = issues.iterator().next();
    assertEquals("number", issue.getPropertyName());
    assertEquals("Null Value", issue.getIssue().getCode());
    assertThrows(Mapper.MappingException.class, () -> Mapper.fromMap(Collections.singletonMap("number", null), Model.class));
  }

  @Test
  void contentAfterTheDocumentIsIgnored() {
    assertEquals(1, Mapper.fromJson("{\"number\":1} trailing", Model.class).getNumber());
  }

  @Test
  void finalFieldsAreFilled() {
    assertEquals("a", Mapper.fromJson("{\"name\":\"a\"}", FinalField.class).getName());
  }

  @Test
  void collectionsWithOnlyAGetterAreFilled() {
    assertEquals(List.of("a"), Mapper.fromJson("{\"tags\":[\"a\"]}", GetterOnly.class).getTags());
  }

  @Test
  void monthNumbersStartAtOne() {
    assertEquals(Month.JANUARY, Mapper.fromJson("{\"month\":1}", Model.class).getMonth());
  }

  @Test
  void nestedGenericTypesAreMapped() {
    Map<String, List<Model>> models = Mapper.fromJson("{\"a\":[{\"number\":1}]}", new GenericType<Map<String, List<Model>>>() {});

    assertEquals(1, models.get("a").get(0).getNumber());
  }

  @Test
  void mappingExceptionProvidesTheIssues() {
    Mapper.MappingException exception = assertThrows(
      Mapper.MappingException.class, () -> Mapper.fromJson("{\"color\":\"BLUE\"}", Model.class)
    );

    assertTrue(exception.getPropertyIssues().containsPropertyName("color"));
  }

  @Test
  void mappingExceptionMessagesDontExposeTheImplementation() {
    Mapper.MappingException exception = assertThrows(Mapper.MappingException.class, () -> Mapper.fromJson("{\"number\":", Model.class));

    assertFalse(exception.getMessage().toLowerCase().contains("jackson"), exception.getMessage());
    assertTrue(exception.getMessage().contains("at line 1, column"), exception.getMessage());
  }

  @Test
  void issueMessagesDescribeWhatWasExpected() {
    PropertyIssues issues = PropertyIssues.of();

    Model model = Mapper.fromJson("{\"color\":\"BLUE\",\"number\":\"a\"}", issues::add, Model.class);
    Mapper.fromJson("{\"day\":\"31.02.2026\"}", issues::add, Formatted.class);
    Mapper.fromJson("{\"millis\":1.5}", issues::add, Timeouts.class);

    assertEquals(
      Map.of(
        "color", "'BLUE' is not one of RED",
        "number", "'a' is not a valid Integer",
        "day", "'31.02.2026' is not a valid LocalDate, expected format dd.MM.yyyy",
        "millis", "'1.5' is not a valid Duration, expected millis or ISO 8601"
      ),
      issues.stream().collect(Collectors.toMap(PropertyIssue::getPropertyName, issue -> issue.getIssue().getMessage()))
    );
    assertEquals(0, model.getNumber());
  }

  @Test
  void formattedFieldsAreReadAndWrittenWithTheirPattern() {
    String json = "{\"day\":\"24.12.2026\",\"createdAt\":\"24.12.2026 18:30 +01:00\",\"instant\":\"24.12.2026 18:30 +01:00\",\"opening\":\"18.30\"}";

    Formatted formatted = Mapper.fromJson(json, Formatted.class);

    assertEquals(LocalDate.of(2026, 12, 24), formatted.getDay());
    assertEquals(OffsetDateTime.of(2026, 12, 24, 18, 30, 0, 0, ZoneOffset.ofHours(1)), formatted.getCreatedAt());
    assertEquals(Instant.parse("2026-12-24T17:30:00Z"), formatted.getInstant());
    assertEquals(LocalTime.of(18, 30), formatted.getOpening());
    assertEquals(json.replace("\"instant\":\"24.12.2026 18:30 +01:00\"", "\"instant\":\"24.12.2026 17:30 Z\""), Mapper.toJson(formatted));
  }

  @Test
  void valuesNotMatchingThePatternAreReportedAsIssues() {
    PropertyIssues issues = PropertyIssues.of();

    Formatted formatted = Mapper.fromJson("{\"day\":\"31.02.2026\",\"createdAt\":\"24.12.2026 18:30\"}", issues::add, Formatted.class);

    assertNull(formatted.getDay());
    assertNull(formatted.getCreatedAt());
    assertTrue(issues.containsPropertyName("day"));
    assertTrue(issues.containsPropertyName("createdAt"));
  }

  @Test
  void patternsNotFittingTheFieldTypeFail() {
    assertThrows(Mapper.MappingException.class, () -> Mapper.fromJson("{\"day\":\"24.12.2026 18:30\"}", MissingOffset.class));
  }

  @Test
  void unknownFieldsAreReportedWithSuggestionsOnRequest() {
    PropertyIssues issues = PropertyIssues.of();
    Mapper.Context context = Mapper.Context.ofPropertyIssueConsumer(issues::add).withUnknownFieldsReported();

    Model model = Mapper.fromJson("{\"nubmer\":{\"a\":1},\"colr\":\"RED\",\"xyz\":1,\"month\":1}", context, Model.class);

    assertEquals(Month.JANUARY, model.getMonth());
    assertEquals(
      Map.of(
        "nubmer", "no field has this name, did you mean number?",
        "colr", "no field has this name, did you mean color?",
        "xyz", "no field has this name"
      ),
      issues.stream().collect(Collectors.toMap(PropertyIssue::getPropertyName, issue -> issue.getIssue().getMessage()))
    );
  }

  @Test
  void suggestionsUseTheNamesExpectedInTheDocument() {
    Mapper.Context context = Mapper.Context.of().withUnknownFieldsReported();

    Mapper.MappingException exception = assertThrows(
      Mapper.MappingException.class, () -> Mapper.fromMap(Map.of("e-mial", "a@b.c"), context, Contact.class)
    );

    assertEquals(
      "no field has this name, did you mean e-mail?",
      exception.getPropertyIssues().iterator().next().getIssue().getMessage()
    );
  }

  @Test
  void unknownFieldsAreIgnoredByDefault() {
    assertEquals(1, Mapper.fromJson("{\"nubmer\":2,\"number\":1}", Model.class).getNumber());
  }

  @Test
  void durationsAreWrittenAsIso() {
    assertEquals("{\"duration\":\"PT1M30S\"}", Mapper.toJson(Map.of("duration", Duration.ofSeconds(90))));
  }

  @Test
  void durationsAreReadFromIsoOrSeconds() {
    assertEquals(Duration.ofSeconds(90), Mapper.fromJson("{\"timeout\":\"PT1M30S\"}", Timeouts.class).getTimeout());
    assertEquals(Duration.ofSeconds(90), Mapper.fromJson("{\"timeout\":90}", Timeouts.class).getTimeout());
  }

  @Test
  void durationsAreReadAndWrittenInTheirUnit() {
    String json = "{\"seconds\":90.5,\"negativeSeconds\":-1.5,\"millis\":90500}";

    Timeouts timeouts = Mapper.fromJson(json, Timeouts.class);

    assertEquals(Duration.ofMillis(90500), timeouts.getSeconds());
    assertEquals(Duration.ofMillis(-1500), timeouts.getNegativeSeconds());
    assertEquals(Duration.ofMillis(90500), timeouts.getMillis());
    assertEquals(json, Mapper.toJson(timeouts));
  }

  @Test
  void durationsInAUnitAreStillReadFromIso() {
    Timeouts timeouts = Mapper.fromMap(Map.of("seconds", "PT1M30S", "millis", Duration.ofSeconds(90)), Timeouts.class);

    assertEquals(Duration.ofSeconds(90), timeouts.getSeconds());
    assertEquals(Duration.ofSeconds(90), timeouts.getMillis());
  }

  @Test
  void durationsNotMatchingTheirUnitAreReportedAsIssues() {
    PropertyIssues issues = PropertyIssues.of();

    Timeouts timeouts = Mapper.fromJson("{\"millis\":1.5}", issues::add, Timeouts.class);

    assertNull(timeouts.getMillis());
    assertTrue(issues.containsPropertyName("millis"));
  }

  @Test
  void unsupportedDurationUnitsFail() {
    assertThrows(Mapper.MappingException.class, () -> Mapper.fromJson("{\"timeout\":1}", UnknownUnit.class));
  }

  @Test
  void utcDatesAreWrittenWithNumericOffset() {
    assertEquals("[\"1970-01-01T00:00:00.000+00:00\"]", Mapper.toJson(List.of(new Date(0))));
  }

  @Test
  void slashesAreNotEscaped() {
    assertEquals("{\"path\":\"a/b\"}", Mapper.toJson(Map.of("path", "a/b")));
  }

  @Test
  void objectsWithoutPropertiesCannotBeWritten() {
    Empty empty = new Empty();

    assertThrows(Mapper.MappingException.class, () -> Mapper.toJson(empty));
  }

  public enum Color {
    RED;

    @Override
    public String toString() {
      return "Crimson";
    }
  }

  @Getter @Setter
  public static class Model {
    private Color color;
    private int number;
    private Month month;
  }

  @Getter @Setter
  public static class Formatted {
    @WithFormat("dd.MM.yyyy")
    private LocalDate day;
    @WithFormat("dd.MM.yyyy HH:mm XXX")
    private OffsetDateTime createdAt;
    @WithFormat("dd.MM.yyyy HH:mm XXX")
    private Instant instant;
    @WithFormat("HH.mm")
    private LocalTime opening;
  }

  @Getter @Setter
  public static class MissingOffset {
    @WithFormat("dd.MM.yyyy HH:mm")
    private OffsetDateTime day;
  }

  @Getter @Setter
  public static class Timeouts {
    private Duration timeout;
    @WithFormat("seconds")
    private Duration seconds;
    @WithFormat("seconds")
    private Duration negativeSeconds;
    @WithFormat("millis")
    private Duration millis;
  }

  @Getter @Setter
  public static class UnknownUnit {
    @WithFormat("minutes")
    private Duration timeout;
  }

  public record Point(int x, String label) {}

  @Getter @Setter
  public static class Annotated {
    @JsonProperty("email")
    private String mail;
    @JsonIgnore
    private String secret;
  }

  @Getter @Setter
  public static class Contact {
    @WithUnconventionalName("e-mail")
    private String email;
  }

  @Getter
  public static class Unsorted {
    private final int zebra = 1;
    private final int apple = 2;
  }

  @Getter
  @NoArgsConstructor(force = true)
  public static class FinalField {
    private final String name;
  }

  public static class GetterOnly {
    private final List<String> values = new ArrayList<>();

    public List<String> getTags() {
      return values;
    }
  }

  public static class Empty {
  }
}
