package net.io_0.maja.mapping;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.core.JsonParser;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.*;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.cfg.MapperBuilder;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.dataformat.yaml.YAMLMapper;
import lombok.Builder;
import lombok.NoArgsConstructor;
import net.io_0.maja.PropertyIssue;
import net.io_0.maja.PropertyIssues;
import net.io_0.maja.mapping.jackson.FirstCharCaseIgnoredPropertyNamingStrategy;
import net.io_0.maja.mapping.jackson.PropertyBundleBeanSerializerModifier;
import net.io_0.maja.mapping.jackson.PropertyIssueCollectingDeserializationProblemHandler;
import net.io_0.maja.mapping.jackson.WithUnconventionalNameAnnotationIntrospector;

import java.io.Reader;
import java.io.Writer;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public class Mapper {
  private static final ObjectMapper jsonWriter = buildObjectMapper(JsonMapper.builderWithJackson2Defaults(), Mapper::prepForWriting);
  private static final ObjectMapper yamlWriter = buildObjectMapper(YAMLMapper.builder().configureForJackson2(), Mapper::prepForWriting);

  public static <T> T fromJson(String json, Class<T> type, Class<?>... subTypes) {
    return fromJson(json, Context.of(), type, subTypes);
  }

  public static <T> T fromJson(String json, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return fromJson(json, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T fromJson(String json, Context context, Class<T> type, Class<?>... subTypes) {
    return throwMappingExceptionIfIssuesAndNoIssueConsumer(context, ctx ->
      mapWithJsonObjectMapper(prepForJsonOrYamlMapping(ctx), oM ->
        oM.readValue(json, oM.getTypeFactory().constructParametricType(type, subTypes))
      )
    );
  }

  public static <T> T readJson(Reader reader, Class<T> type, Class<?>... subTypes) {
    return readJson(reader, Context.of(), type, subTypes);
  }

  public static <T> T readJson(Reader reader, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return readJson(reader, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T readJson(Reader reader, Context context, Class<T> type, Class<?>... subTypes) {
    return throwMappingExceptionIfIssuesAndNoIssueConsumer(context, ctx ->
      mapWithJsonObjectMapper(prepForJsonOrYamlMapping(ctx), oM ->
        oM.readValue(reader, oM.getTypeFactory().constructParametricType(type, subTypes))
      )
    );
  }

  public static <T> T fromYaml(String yaml, Class<T> type, Class<?>... subTypes) {
    return fromYaml(yaml, Context.of(), type, subTypes);
  }

  public static <T> T fromYaml(String yaml, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return fromYaml(yaml, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T fromYaml(String yaml, Context context, Class<T> type, Class<?>... subTypes) {
    return throwMappingExceptionIfIssuesAndNoIssueConsumer(context, ctx ->
      mapWithYamlObjectMapper(prepForJsonOrYamlMapping(ctx), oM ->
        oM.readValue(yaml, oM.getTypeFactory().constructParametricType(type, subTypes))
      )
    );
  }

  public static <T> T readYaml(Reader reader, Class<T> type, Class<?>... subTypes) {
    return readYaml(reader, Context.of(), type, subTypes);
  }

  public static <T> T readYaml(Reader reader, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return readYaml(reader, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T readYaml(Reader reader, Context context, Class<T> type, Class<?>... subTypes) {
    return throwMappingExceptionIfIssuesAndNoIssueConsumer(context, ctx ->
      mapWithYamlObjectMapper(prepForJsonOrYamlMapping(ctx), oM ->
        oM.readValue(reader, oM.getTypeFactory().constructParametricType(type, subTypes))
      )
    );
  }

  public static <T> T fromMap(Map<String, ?> map, Class<T> type, Class<?>... subTypes) {
    return fromMap(map, Context.of(), type, subTypes);
  }

  public static <T> T fromMap(Map<String, ?> map, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return fromMap(map, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T fromMap(Map<String, ?> map, Context context, Class<T> type, Class<?>... subTypes) {
    return throwMappingExceptionIfIssuesAndNoIssueConsumer(context, ctx ->
      mapWithYamlObjectMapper(prepForJsonOrYamlMapping(ctx), oM ->
        oM.convertValue(map, oM.getTypeFactory().constructParametricType(type, subTypes))
      )
    );
  }

  public static <T> String toJson(T obj) {
    return mapWithObjectMapper(jsonWriter, oM -> oM.writeValueAsString(obj));
  }

  public static <T> void writeJson(Writer writer, T obj) {
    mapWithObjectMapper(jsonWriter, oM -> { oM.writeValue(writer, obj); return null; });
  }

  public static <T> String toYaml(T obj) {
    return mapWithObjectMapper(yamlWriter, oM -> oM.writeValueAsString(obj));
  }

  public static <T> void writeYaml(Writer writer, T obj) {
    mapWithObjectMapper(yamlWriter, oM -> { oM.writeValue(writer, obj); return null; });
  }

  public static <T> Map<String, Object> toMap(T obj) {
    return mapWithObjectMapper(jsonWriter, oM -> oM.convertValue(obj, new TypeReference<>() {}));
  }

  @Builder(toBuilder = true)
  public static class Context {
    private final Consumer<PropertyIssue> propertyIssueConsumer;
    private final List<Instantiator> instantiators;

    public static Context of() {
      return builder().build();
    }

    public static Context ofPropertyIssueConsumer(Consumer<PropertyIssue> pIC) {
      return builder().propertyIssueConsumer(pIC).build();
    }

    public static Context ofInstantiators(Instantiator... instantiators) {
      return builder().instantiators(Arrays.asList(instantiators)).build();
    }

    public Context withPropertyIssueConsumer(Consumer<PropertyIssue> pIC) {
      return toBuilder().propertyIssueConsumer(pIC).build();
    }
  }

  public static class Instantiator {
    private final Class<?> target;
    private final Function<Map<String, Object>, ?> constructor;

    private <T> Instantiator(Class<T> target, Function<Map<String, Object>, ? extends T> constructor) {
      this.target = target;
      this.constructor = constructor;
    }

    public static <T> Instantiator of(Class<T> target, Function<Map<String, Object>, ? extends T> constructor) {
      return new Instantiator(target, constructor);
    }

    @SuppressWarnings("unchecked")
    private static SimpleModule toModule(List<Instantiator> instantiators) {
      SimpleModule sm = new SimpleModule();
      instantiators.forEach(i -> sm.addDeserializer(i.target, new ValueDeserializer() {
        @Override
        public Object deserialize(JsonParser p, DeserializationContext ctxt) {
          return i.constructor.apply(p.readValueAs(new TypeReference<Map<String, Object>>() {}));
        }
      }));
      return sm;
    }
  }

  public static class MappingException extends RuntimeException {
    public MappingException(Throwable cause) {
      super(cause);
    }
  }

  private static Consumer<MapperBuilder<?, ?>> prepForJsonOrYamlMapping(Context ctx) {
    return builder -> {
      if (nonNull(ctx.instantiators)) {
        builder.addModule(Instantiator.toModule(ctx.instantiators));
      }
      builder
        .disable(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES) // ignore unknown fields
        .addHandler(new PropertyIssueCollectingDeserializationProblemHandler(ctx.propertyIssueConsumer));
    };
  }

  private static void prepForWriting(MapperBuilder<?, ?> builder) {
    builder
      .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
      .changeDefaultPropertyInclusion(value -> value.withValueInclusion(JsonInclude.Include.NON_ABSENT))
      .addModule(new SimpleModule().setSerializerModifier(new PropertyBundleBeanSerializerModifier()));
  }

  private static <T> T mapWithJsonObjectMapper(Consumer<MapperBuilder<?, ?>> prep, Function<ObjectMapper, T> cb) {
    return mapWithObjectMapper(buildObjectMapper(JsonMapper.builderWithJackson2Defaults(), prep), cb);
  }

  private static <T> T mapWithYamlObjectMapper(Consumer<MapperBuilder<?, ?>> prep, Function<ObjectMapper, T> cb) {
    return mapWithObjectMapper(buildObjectMapper(YAMLMapper.builder().configureForJackson2(), prep), cb);
  }

  private static ObjectMapper buildObjectMapper(MapperBuilder<?, ?> builder, Consumer<MapperBuilder<?, ?>> prep) {
    builder
      .annotationIntrospector(new WithUnconventionalNameAnnotationIntrospector())
      .disable(MapperFeature.DEFAULT_VIEW_INCLUSION)
      .propertyNamingStrategy(new FirstCharCaseIgnoredPropertyNamingStrategy());  // circumventJacksonBeanNamingConventionProblems
    prep.accept(builder);
    return builder.build();
  }

  private static <T> T mapWithObjectMapper(ObjectMapper m, Function<ObjectMapper, T> cb) {
    try {
      return cb.apply(m);
    } catch (Exception e) {
      throw new MappingException(e);
    }
  }

  private static <T> T throwMappingExceptionIfIssuesAndNoIssueConsumer(Context context, Function<Context, T> cb) {
    return isNull(context.propertyIssueConsumer) ?
      throwMappingExceptionIfIssues(pIC -> cb.apply(context.withPropertyIssueConsumer(pIC))) :
      cb.apply(context);
  }

  private static <T> T throwMappingExceptionIfIssues(Function<Consumer<PropertyIssue>, T> cb) {
    PropertyIssues propertyIssues = PropertyIssues.of();
    T t = cb.apply(propertyIssues::add);
    if (!propertyIssues.isEmpty())
      throw new MappingException(new IllegalStateException(propertyIssues.toString()));
    return t;
  }
}