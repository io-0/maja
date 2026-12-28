package net.io_0.maja.internal.format;

import java.time.Duration;

/**
 * How a field annotated with {@link net.io_0.maja.WithFormat} is read and written.
 */
public sealed interface FieldFormat permits DateTimePattern, DurationUnit {
  static FieldFormat of(Class<?> type, String format) {
    return type == Duration.class ? DurationUnit.of(format) : DateTimePattern.of(type, format);
  }

  Class<?> type();

  String pattern();

  /**
   * @return what a value has to look like, for issue messages
   */
  default String expectation() {
    return "expected format " + pattern();
  }

  /**
   * @return text, or a Long or BigDecimal to write as a number
   */
  Object format(Object value);

  /**
   * @throws java.time.DateTimeException if the text doesn't fit
   */
  Object parse(String text);
}
