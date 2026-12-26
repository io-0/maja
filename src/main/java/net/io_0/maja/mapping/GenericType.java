package net.io_0.maja.mapping;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

/**
 * Describes a nested generic type, which a class literal can't express, e.g.
 * {@code new GenericType<Map<String, List<Person>>>() {}}
 *
 * @param <T> type to map to
 */
public abstract class GenericType<T> {
  private final Type type;

  protected GenericType() {
    type = ((ParameterizedType) getClass().getGenericSuperclass()).getActualTypeArguments()[0];
  }

  Type getType() {
    return type;
  }
}
