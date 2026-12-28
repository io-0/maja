package net.io_0.maja;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import static net.io_0.maja.internal.PropertyBuildingUtils.findProperty;

/**
 * Helps remember what properties were set trough setter.
 * Can only work if all properties are set via setter and each setter calls markPropertySet.
 * This means one can't use e.g. lombok @Setter, @AllArgsConstructor, or @Builder
 */
public abstract class PropertyBundle {
  private final Set<String> setProperties = new HashSet<>();

  /**
   * Marks a property as set, meant to be called within setter
   */
  public void markPropertySet(String name) {
    setProperties.add(name);
  }

  public void unmarkPropertySet(String name) {
    setProperties.remove(name);
  }

  public boolean isPropertySet(String name) {
    return setProperties.contains(name);
  }

  /**
   * Get property representation
   *
   * @param name property name
   * @return property
   */
  public <T> Property<T> getProperty(String name) {
    return findProperty(this, name, (javaName, value) -> new Property<T>() {
      @Override
      public String getName() {
        return name;
      }

      @Override
      public T getValue() {
        return Objects.requireNonNull(value.get());
      }

      @Override
      public boolean isAssigned() {
        return isPropertySet(javaName);
      }

      @Override
      public boolean isNull() {
        return Objects.isNull(value.get());
      }
    });
  }
}
