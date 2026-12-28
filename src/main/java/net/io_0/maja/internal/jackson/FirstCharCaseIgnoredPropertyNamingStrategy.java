package net.io_0.maja.internal.jackson;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.AnnotatedMethod;
import java.util.Optional;

import static net.io_0.maja.internal.StringUtils.*;

/**
 * Jackson has "problems" with names like 'aSpecialName' because of the bean naming conventions it applies.
 * This naming strategy tries to find the field with lower or upper case first character.
 * It relies on standard bean naming, which is always active since Jackson 3.
 */
public class FirstCharCaseIgnoredPropertyNamingStrategy extends PropertyNamingStrategies.NamingBase {
  @Override
  public String nameForGetterMethod(MapperConfig<?> config, AnnotatedMethod method, String defaultName) {
    return translate(defaultName, method.getDeclaringClass());
  }

  @Override
  public String nameForSetterMethod(MapperConfig<?> config, AnnotatedMethod method, String defaultName) {
    return translate(defaultName, method.getDeclaringClass());
  }

  @Override
  public String translate(String input) {
    return input;
  }

  private String translate(String name, Class<?> type) {
    return toFieldName(name, type)
      .or(() -> toFieldName(firstCharToLowerCase(name), type))
      .or(() -> toFieldName(firstCharToUpperCase(name), type))
      .orElse(null);
  }

  private Optional<String> toFieldName(String name, Class<?> type) {
    try {
      type.getDeclaredField(name);
      return Optional.of(name);
    } catch (NoSuchFieldException e) {
      return Optional.empty();
    }
  }
}
