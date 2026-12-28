package net.io_0.maja.internal;

import net.io_0.maja.Property;
import net.io_0.maja.WithUnconventionalName;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import static java.lang.String.format;
import static java.util.Objects.nonNull;
import static net.io_0.maja.internal.StringUtils.*;

public interface PropertyBuildingUtils {
  /**
   * Find a property by its name in the document, or its Java name.
   *
   * @param create gets the Java name the property was found by and a reader for its value
   */
  static <T> Property<T> findProperty(Object model, String name, BiFunction<String, Supplier<T>, Property<T>> create) {
    return annotatedNameToJavaName(model, name)
      .flatMap(javaName -> lookUp(model, javaName, create))
      .or(() -> lookUp(model, name, create))
      .orElseThrow(() -> new IllegalArgumentException(
        format("Property with name '%s' not found on %s", name, model.getClass().getSimpleName())
      ));
  }

  private static <T> Optional<Property<T>> lookUp(Object model, String javaName, BiFunction<String, Supplier<T>, Property<T>> create) {
    return getterOf(model, javaName).map(getter -> create.apply(javaName, () -> read(model, javaName, getter)));
  }

  private static Optional<Method> getterOf(Object model, String javaName) {
    try {
      for (PropertyDescriptor pd : Introspector.getBeanInfo(model.getClass()).getPropertyDescriptors()) {
        if (nonNull(pd.getReadMethod()) && ignoreFirstCharCaseEquals(javaName, pd.getName())) {
          return Optional.of(pd.getReadMethod());
        }
      }
    } catch (IntrospectionException e) {
      throw new IllegalArgumentException(
        format("Couldn't access property with name '%s' on %s", javaName, model.getClass().getSimpleName()), e
      );
    }
    return Optional.empty();
  }

  @SuppressWarnings("unchecked")
  private static <T> T read(Object model, String javaName, Method getter) {
    try {
      return (T) getter.invoke(model);
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new IllegalArgumentException(
        format("Couldn't access property with name '%s' on %s", javaName, model.getClass().getSimpleName()), e
      );
    }
  }

  static Optional<String> annotatedNameToJavaName(Object model, String annotatedName) {
    for (Class<?> type = model.getClass(); nonNull(type); type = type.getSuperclass()) {
      for (Field field : type.getDeclaredFields()) {
        if (field.isAnnotationPresent(WithUnconventionalName.class) &&
          annotatedName.equals(field.getAnnotation(WithUnconventionalName.class).value())) {
          return Optional.of(field.getName());
        }
      }
    }
    return Optional.empty();
  }

  static Optional<String> javaNameToAnnotatedName(Class<?> modelType, String javaName) {
    for (Class<?> type = modelType; nonNull(type); type = type.getSuperclass()) {
      for (Field field : type.getDeclaredFields()) {
        if (field.getName().equals(javaName) && field.isAnnotationPresent(WithUnconventionalName.class)) {
          return Optional.of(field.getAnnotation(WithUnconventionalName.class).value());
        }
      }
    }
    return Optional.empty();
  }
}
