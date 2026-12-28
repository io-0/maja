package net.io_0.maja.internal.format;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalQuery;
import java.util.Locale;
import java.util.Map;

/**
 * A pattern bound to the date or time type it reads and writes.
 */
record DateTimePattern(Class<?> type, String pattern, DateTimeFormatter formatter) implements FieldFormat {
  private static final Map<Class<?>, TemporalQuery<TemporalAccessor>> supportedTypes = Map.of(
    LocalDate.class, LocalDate::from,
    LocalDateTime.class, LocalDateTime::from,
    LocalTime.class, LocalTime::from,
    OffsetDateTime.class, OffsetDateTime::from,
    ZonedDateTime.class, ZonedDateTime::from,
    Instant.class, Instant::from
  );
  private static final int commonEraAsStrictResolvingNeedsOne = 1;

  static DateTimePattern of(Class<?> type, String pattern) {
    if (!supportedTypes.containsKey(type)) {
      throw new IllegalArgumentException(String.format("@WithFormat doesn't support %s", type.getSimpleName()));
    }

    DateTimeFormatter formatter = new DateTimeFormatterBuilder()
      .appendPattern(pattern)
      .parseDefaulting(ChronoField.ERA, commonEraAsStrictResolvingNeedsOne)
      .toFormatter(Locale.ENGLISH)
      .withResolverStyle(ResolverStyle.STRICT);
    if (type == Instant.class) {
      formatter = formatter.withZone(ZoneOffset.UTC);
    }

    DateTimePattern dateTimePattern = new DateTimePattern(type, pattern, formatter);
    dateTimePattern.verifyPatternFitsType();
    return dateTimePattern;
  }

  @Override
  public Object format(Object value) {
    return formatter.format((TemporalAccessor) value);
  }

  @Override
  public Object parse(String text) {
    return formatter.parse(text, supportedTypes.get(type));
  }

  private void verifyPatternFitsType() {
    TemporalQuery<TemporalAccessor> query = supportedTypes.get(type);
    TemporalAccessor sample = query.queryFrom(ZonedDateTime.of(2000, 12, 24, 13, 45, 0, 0, ZoneOffset.UTC));
    try {
      DateTimeFormatter withoutAssumedZone = formatter.withZone(null);
      TemporalAccessor printable = sample instanceof Instant instant ? instant.atOffset(ZoneOffset.UTC) : sample;
      withoutAssumedZone.parse(withoutAssumedZone.format(printable), query);
    } catch (DateTimeException e) {
      throw new IllegalArgumentException(String.format("Pattern %s doesn't fit %s", pattern, type.getSimpleName()), e);
    }
  }
}
