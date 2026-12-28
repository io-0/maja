package net.io_0.maja;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Reads and writes a date or time field with the given pattern instead of ISO 8601.
 * Supported are LocalDate, LocalDateTime, LocalTime, OffsetDateTime, ZonedDateTime and Instant.
 * The pattern has to contain everything needed to build the field type, e.g. an offset for OffsetDateTime.
 * For pattern letters see {@link java.time.format.DateTimeFormatter}, month and day names are English.
 * <p>
 * A Duration field takes a unit instead, {@code seconds} or {@code millis}, and is written as a number in it.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface WithFormat {
  String value();
}
