package net.io_0.maja;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.util.Objects;

import static net.io_0.maja.internal.PropertyBuildingUtils.findProperty;

@RequiredArgsConstructor
@Getter
public class PojoProperty<T> implements Property<T> {
  private final String name;
  private final T value;

  public static <T> Property<T> from(Object pojo, String propertyName) {
    return findProperty(pojo, propertyName, (javaName, value) -> new PojoProperty<>(propertyName, value.get()));
  }

  @Override
  public boolean isNull() {
    return Objects.isNull(value);
  }

  @Override
  public T getValue() {
    return Objects.requireNonNull(value);
  }

  @Override
  public boolean isAssigned() {
    return true;
  }
}
