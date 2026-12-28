package net.io_0.maja.internal.format;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Locale;

/**
 * A unit a Duration is written in as a number instead of ISO 8601. ISO 8601 is still read.
 */
enum DurationUnit implements FieldFormat {
  SECONDS {
    @Override
    public Object format(Object value) {
      Duration duration = (Duration) value;
      BigDecimal seconds = BigDecimal.valueOf(duration.getSeconds()).add(BigDecimal.valueOf(duration.getNano(), 9)).stripTrailingZeros();
      return seconds.scale() < 0 ? seconds.setScale(0) : seconds;
    }

    @Override
    Duration fromNumber(BigDecimal number) {
      return Duration.ofSeconds(number.toBigInteger().longValueExact(), number.remainder(BigDecimal.ONE).movePointRight(9).intValue());
    }
  },
  MILLIS {
    @Override
    public Object format(Object value) {
      return ((Duration) value).toMillis();
    }

    @Override
    Duration fromNumber(BigDecimal number) {
      return Duration.ofMillis(number.longValueExact());
    }
  };

  static DurationUnit of(String unit) {
    return Arrays.stream(values())
      .filter(durationUnit -> durationUnit.pattern().equals(unit))
      .findFirst()
      .orElseThrow(() -> new IllegalArgumentException(String.format("@WithFormat on Duration supports seconds or millis, not %s", unit)));
  }

  abstract Duration fromNumber(BigDecimal number);

  @Override
  public Class<?> type() {
    return Duration.class;
  }

  @Override
  public String pattern() {
    return name().toLowerCase(Locale.ROOT);
  }

  @Override
  public String expectation() {
    return String.format("expected %s or ISO 8601", pattern());
  }

  @Override
  public Object parse(String text) {
    try {
      return Duration.parse(text);
    } catch (DateTimeParseException notIso) {
      try {
        return fromNumber(new BigDecimal(text));
      } catch (NumberFormatException | ArithmeticException notNumber) {
        throw notIso;
      }
    }
  }
}
