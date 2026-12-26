package net.io_0.maja;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Field;
import java.util.Optional;
import java.util.function.Function;

import static java.lang.String.format;
import static java.util.Objects.nonNull;
import static net.io_0.maja.StringUtils.*;

public interface PropertyBuildingUtils {
  static <T> Optional<Property<T>> extractProperty(Object model, String propertyName, Function<PropertyDescriptor, Property<T>> constructor) {
    try {
      for (PropertyDescriptor pd : Introspector.getBeanInfo(model.getClass()).getPropertyDescriptors()) {
        if (nonNull(pd.getReadMethod()) && ignoreFirstCharCaseEquals(propertyName, pd.getName())) {
          return Optional.of(constructor.apply(pd));
        }
      }
    } catch (IntrospectionException e) {
      throw new IllegalArgumentException(
        format("Couldn't access property with name '%s' on %s", propertyName, model.getClass().getSimpleName()), e
      );
    }
    return Optional.empty();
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
