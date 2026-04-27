package net.io_0.maja.mapping.jackson;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.deser.ValueInstantiator;
import tools.jackson.dataformat.yaml.YAMLParser;
import lombok.extern.slf4j.Slf4j;
import net.io_0.maja.PropertyIssue;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Instead of stopping deserialization on the first problem this handler collects failure messages as issues.
 * Fields with deserialization problems / exceptions will be set to null.
 */
@Slf4j
public class PropertyIssueCollectingDeserializationProblemHandler extends DeserializationProblemHandler {
  private static final TypeReference<Map<String, Object>> jsonAsMapType = new TypeReference<>() {};
  private final Consumer<PropertyIssue> propertyIssueConsumer;

  public PropertyIssueCollectingDeserializationProblemHandler(Consumer<PropertyIssue> propertyIssueConsumer) {
    this.propertyIssueConsumer = propertyIssueConsumer;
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
    if (instClass.isInterface()) {
      Optional<?> instance = getInstance(instClass, p);
      if (instance.isPresent()) {
        return instance.get();
      }
    }
    return addErrorAndReturnNull(ctx, "Missing Instantiator", stringifyAndJoinWithComma(instantiator, msg));
  }

  /**
   * Instantiate interface if it contains a default or static method that accepts Map&lt;String, Object&gt; and returns the interface type.
   *
   * @param interfaceClass interface to instantiate
   * @param p json parser
   * @return instantiation if possible
   */
  @SuppressWarnings("unchecked")
  private static <T> Optional<T> getInstance(Class<T> interfaceClass, JsonParser p) {
    return Stream.of(interfaceClass.getMethods())
      .filter(method ->
        (method.isDefault() || Modifier.isStatic(method.getModifiers())) &&
        method.getReturnType().equals(interfaceClass) &&
        method.getParameters().length == 1 &&
        jsonAsMapType.getType().equals(method.getParameters()[0].getParameterizedType())
      )
      .findAny()
      .map(method -> {
        try {
          Map<String, Object> data = p.readValueAs(jsonAsMapType);
          return (T) method.invoke(createInstanceToCallDefaultMethodOn(interfaceClass), data);
        } catch (Exception e) {
          return null;
        }
      });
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
   * Add error to map in context and return null as value substitute
   *
   * @param ctx context to get error map from and field name
   * @param code code to add as error code
   * @param message message to add as error message
   * @return null, as value substitute
   */
  private Object addErrorAndReturnNull(DeserializationContext ctx, String code, String message) {
    propertyIssueConsumer.accept(PropertyIssue.of(extractAttributeName(ctx.getParser()), code, removeLineBreaks(message)));
    return null;
  }

  private static String stringifyAndJoinWithComma(Object a, Object b) {
    return String.format("%s, %s", a, b);
  }
}
