package net.io_0.maja.mapping;

import lombok.AccessLevel;
import lombok.Getter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

/**
 * Describes a nested generic type, which a class literal can't express, e.g.
 * {@code new GenericType<Map<String, List<Person>>>() {}}
 *
 * @param <T> type to map to
 */
public abstract class GenericType<T> {
  @Getter(AccessLevel.PACKAGE)
  private final Type type;

  protected GenericType() {
    type = ((ParameterizedType) getClass().getGenericSuperclass()).getActualTypeArguments()[0];
  }
}
