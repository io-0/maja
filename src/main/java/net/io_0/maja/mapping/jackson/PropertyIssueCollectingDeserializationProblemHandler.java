package net.io_0.maja.mapping.jackson;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.deser.ValueInstantiator;
import tools.jackson.dataformat.yaml.YAMLParser;
import lombok.extern.slf4j.Slf4j;
import net.io_0.maja.PropertyIssue;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static java.util.Collections.emptyList;
import static java.util.Objects.nonNull;

/**
 * Instead of stopping deserialization on the first problem this handler collects failure messages as issues.
 * Fields with deserialization problems / exceptions will be set to null, primitive fields to their default value.
 */
@Slf4j
public class PropertyIssueCollectingDeserializationProblemHandler extends DeserializationProblemHandler {
  private static final TypeReference<Map<String, Object>> jsonAsMapType = new TypeReference<>() {};
  private final Consumer<PropertyIssue> propertyIssueConsumer;
  private final boolean unknownFieldsReported;

  public PropertyIssueCollectingDeserializationProblemHandler(Consumer<PropertyIssue> propertyIssueConsumer, boolean unknownFieldsReported) {
    this.propertyIssueConsumer = propertyIssueConsumer;
    this.unknownFieldsReported = unknownFieldsReported;
  }

  @Override
  public boolean handleUnknownProperty(DeserializationContext ctx, JsonParser p, ValueDeserializer<?> deser, Object beanOrClass, String propertyName) {
    if (!unknownFieldsReported) {
      return false;
    }
    Class<?> type = beanOrClass instanceof Class<?> clazz ? clazz : beanOrClass.getClass();
    Collection<Object> knownNames = deser.getKnownPropertyNames();
    List<String> suggestions = nonNull(knownNames) ? NameSuggestions.closestTo(propertyName, type, knownNames) : emptyList();

    addIssue(ctx, "Unknown Field", suggestions.isEmpty()
      ? "no field has this name"
      : String.format("no field has this name, did you mean %s?", String.join(" or ", suggestions)));
    p.skipChildren();
    return true;
  }

  @Override
  public Object handleNullForPrimitives(DeserializationContext ctx, Class<?> targetType, JsonParser p, ValueDeserializer<?> deser, String failureMsg) {
    boolean wholeArrayAffected = targetType.isArray();
    if (wholeArrayAffected) {
      return NOT_HANDLED;
    }
    addIssue(ctx, "Null Value", String.format("null is not allowed for %s", targetType.getSimpleName()));
    return defaultValueOf(targetType);
  }

  @Override
  public Object handleWeirdStringValue(DeserializationContext ctx, Class<?> targetType, String valueToConvert, String failureMsg) {
    return addErrorAndReturnNull(ctx, "Weird String Value", stringifyAndJoinWithComma(valueToConvert, failureMsg));
  }

  @Override
  public Object handleInstantiationProblem(DeserializationContext ctx, Class<?> instClass, Object argument, Throwable t) {
    return addErrorAndReturnNull(ctx, "Instantiation Problem", stringifyAndJoinWithComma(argument, t.getMessage()));
  }

  @Override
  public Object handleWeirdKey(DeserializationContext ctx, Class<?> rawKeyType, String keyValue, String failureMsg) {
    return addErrorAndReturnNull(ctx, "Weird Key", stringifyAndJoinWithComma(keyValue, failureMsg));
  }

  @Override
  public Object handleWeirdNumberValue(DeserializationContext ctx, Class<?> targetType, Number valueToConvert, String failureMsg) {
    return addErrorAndReturnNull(ctx, "Weird Number Value", stringifyAndJoinWithComma(valueToConvert, failureMsg));
  }

  @Override
  public Object handleUnexpectedToken(DeserializationContext ctx, JavaType targetType, JsonToken t, JsonParser p, String failureMsg) {
    if (targetType.isTypeOrSubTypeOf(String.class) && t.isStructStart()) {
      try {
        if (p instanceof YAMLParser) {
          return new Dump(DumpSettings.builder().build()).dumpToString(p.readValueAs(Object.class));
        } else {
          return p.readValueAsTree().toString();
        }
      } catch (JacksonException e) {
        log.debug("Failed to convert json to string", e);
      }
    }
    return addErrorAndReturnNull(ctx, "Unexpected Token", stringifyAndJoinWithComma(t, failureMsg));
  }

  @Override
  public Object handleMissingInstantiator(DeserializationContext ctx, Class<?> instClass, ValueInstantiator instantiator, JsonParser p, String msg) {
    String message = stringifyAndJoinWithComma(instantiator, msg);
    Optional<Method> factoryMethod = instClass.isInterface() ? findFactoryMethod(instClass) : Optional.empty();
    if (factoryMethod.isPresent()) {
      try {
        Object instance = invokeFactoryMethod(factoryMethod.get(), instClass, p);
        if (nonNull(instance)) {
          return instance;
        }
      } catch (Exception e) {
        Throwable cause = e instanceof InvocationTargetException ? e.getCause() : e;
        message = stringifyAndJoinWithComma(message, cause);
      }
    }
    return addErrorAndReturnNull(ctx, "Missing Instantiator", message);
  }

  /**
   * Find a default or static method that accepts Map&lt;String, Object&gt; and returns the interface type.
   *
   * @param interfaceClass interface to instantiate
   * @return factory method if the interface has one
   */
  private static Optional<Method> findFactoryMethod(Class<?> interfaceClass) {
    return Stream.of(interfaceClass.getMethods())
      .filter(method ->
        (method.isDefault() || Modifier.isStatic(method.getModifiers())) &&
        method.getReturnType().equals(interfaceClass) &&
        method.getParameters().length == 1 &&
        jsonAsMapType.getType().equals(method.getParameters()[0].getParameterizedType())
      )
      .findAny();
  }

  private static Object invokeFactoryMethod(Method method, Class<?> interfaceClass, JsonParser p) throws ReflectiveOperationException {
    Map<String, Object> data = p.readValueAs(jsonAsMapType);
    return method.invoke(createInstanceToCallDefaultMethodOn(interfaceClass), data);
  }

  /**
   * A default method can only be invoked on an instance, but there is none yet because the factory method is meant to create it.
   * This provides a temporary stand-in implementing the interface.
   *
   * @param interfaceClass interface declaring the default method
   * @return proxy that runs default methods, abstract methods fail
   */
  private static Object createInstanceToCallDefaultMethodOn(Class<?> interfaceClass) {
    Object objectMethodsTarget = new Object();
    return Proxy.newProxyInstance(interfaceClass.getClassLoader(), new Class<?>[] {interfaceClass},
      (proxy, method, args) -> method.getDeclaringClass() == Object.class
        ? method.invoke(objectMethodsTarget, args)
        : InvocationHandler.invokeDefault(proxy, method, args));
  }

  private static Object defaultValueOf(Class<?> primitiveType) {
    return Array.get(Array.newInstance(primitiveType, 1), 0);
  }

  /**
   * Json path e.g. "/zoo/1/colorEnum" to simple attribute name e.g. "zoo.1.colorEnum"
   *
   * @param parser parser to extract json path from
   * @return simplified path
   */
  private static String extractAttributeName(JsonParser parser) {
    String path = parser.streamReadContext().pathAsPointer().toString();
    return path.isEmpty() ? "*" : path.substring(1).replace("/", ".");
  }

  private static String removeLineBreaks(String string) {
    return string.replaceAll("\\R+", "");
  }

  /**
   * Add error to map in context
   *
   * @param ctx context to get error map from and field name
   * @param code code to add as error code
   * @param message message to add as error message
   */
  private void addIssue(DeserializationContext ctx, String code, String message) {
    propertyIssueConsumer.accept(PropertyIssue.of(extractAttributeName(ctx.getParser()), code, removeLineBreaks(message)));
  }

  private Object addErrorAndReturnNull(DeserializationContext ctx, String code, String message) {
    addIssue(ctx, code, message);
    return null;
  }

  private static String stringifyAndJoinWithComma(Object a, Object b) {
    return String.format("%s, %s", a, b);
  }
}
