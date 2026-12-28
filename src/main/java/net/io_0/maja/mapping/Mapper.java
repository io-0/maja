package net.io_0.maja.mapping;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.TokenStreamLocation;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.*;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.cfg.MapperBuilder;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.type.TypeFactory;
import tools.jackson.databind.util.TokenBuffer;
import tools.jackson.dataformat.yaml.YAMLMapper;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.io_0.maja.PropertyIssue;
import net.io_0.maja.PropertyIssues;
import net.io_0.maja.internal.jackson.FirstCharCaseIgnoredPropertyNamingStrategy;
import net.io_0.maja.internal.jackson.PropertyBundleBeanSerializerModifier;
import net.io_0.maja.internal.jackson.PropertyIssueCollectingDeserializationProblemHandler;
import net.io_0.maja.internal.jackson.WithFormatAnnotationIntrospector;
import net.io_0.maja.internal.jackson.WithUnconventionalNameAnnotationIntrospector;

import java.io.Reader;
import java.io.Writer;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static java.util.Collections.emptyList;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public class Mapper {
  private static final TypeFactory typeFactory = TypeFactory.createDefaultInstance();
  private static final ObjectMapper jsonReader = buildObjectMapper(jsonMapperBuilder(), prepForReading(emptyList()));
  private static final ObjectMapper yamlReader = buildObjectMapper(YAMLMapper.builder(), prepForReading(emptyList()));
  private static final ObjectMapper jsonWriter = buildObjectMapper(jsonMapperBuilder(), Mapper::prepForWriting);
  private static final ObjectMapper yamlWriter = buildObjectMapper(YAMLMapper.builder(), Mapper::prepForWriting);
  private static final ObjectMapper mapSourceWriter = buildObjectMapper(jsonMapperBuilder(), builder -> builder.enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS));

  public static <T> T fromJson(String json, Class<T> type, Class<?>... subTypes) {
    return fromJson(json, Context.of(), type, subTypes);
  }

  public static <T> T fromJson(String json, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return fromJson(json, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T fromJson(String json, Context context, Class<T> type, Class<?>... subTypes) {
    return read(context, Mapper::contextualJsonReader, typeOf(type, subTypes), r -> r.readValue(json));
  }

  public static <T> T fromJson(String json, GenericType<T> type) {
    return fromJson(json, Context.of(), type);
  }

  public static <T> T fromJson(String json, Consumer<PropertyIssue> propertyIssueConsumer, GenericType<T> type) {
    return fromJson(json, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type);
  }

  public static <T> T fromJson(String json, Context context, GenericType<T> type) {
    return read(context, Mapper::contextualJsonReader, typeOf(type), r -> r.readValue(json));
  }

  public static <T> T readJson(Reader reader, Class<T> type, Class<?>... subTypes) {
    return readJson(reader, Context.of(), type, subTypes);
  }

  public static <T> T readJson(Reader reader, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return readJson(reader, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T readJson(Reader reader, Context context, Class<T> type, Class<?>... subTypes) {
    return read(context, Mapper::contextualJsonReader, typeOf(type, subTypes), r -> r.readValue(reader));
  }

  public static <T> T readJson(Reader reader, GenericType<T> type) {
    return readJson(reader, Context.of(), type);
  }

  public static <T> T readJson(Reader reader, Consumer<PropertyIssue> propertyIssueConsumer, GenericType<T> type) {
    return readJson(reader, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type);
  }

  public static <T> T readJson(Reader reader, Context context, GenericType<T> type) {
    return read(context, Mapper::contextualJsonReader, typeOf(type), r -> r.readValue(reader));
  }

  public static <T> T fromYaml(String yaml, Class<T> type, Class<?>... subTypes) {
    return fromYaml(yaml, Context.of(), type, subTypes);
  }

  public static <T> T fromYaml(String yaml, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return fromYaml(yaml, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T fromYaml(String yaml, Context context, Class<T> type, Class<?>... subTypes) {
    return read(context, Mapper::contextualYamlReader, typeOf(type, subTypes), r -> r.readValue(yaml));
  }

  public static <T> T fromYaml(String yaml, GenericType<T> type) {
    return fromYaml(yaml, Context.of(), type);
  }

  public static <T> T fromYaml(String yaml, Consumer<PropertyIssue> propertyIssueConsumer, GenericType<T> type) {
    return fromYaml(yaml, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type);
  }

  public static <T> T fromYaml(String yaml, Context context, GenericType<T> type) {
    return read(context, Mapper::contextualYamlReader, typeOf(type), r -> r.readValue(yaml));
  }

  public static <T> T readYaml(Reader reader, Class<T> type, Class<?>... subTypes) {
    return readYaml(reader, Context.of(), type, subTypes);
  }

  public static <T> T readYaml(Reader reader, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return readYaml(reader, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T readYaml(Reader reader, Context context, Class<T> type, Class<?>... subTypes) {
    return read(context, Mapper::contextualYamlReader, typeOf(type, subTypes), r -> r.readValue(reader));
  }

  public static <T> T readYaml(Reader reader, GenericType<T> type) {
    return readYaml(reader, Context.of(), type);
  }

  public static <T> T readYaml(Reader reader, Consumer<PropertyIssue> propertyIssueConsumer, GenericType<T> type) {
    return readYaml(reader, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type);
  }

  public static <T> T readYaml(Reader reader, Context context, GenericType<T> type) {
    return read(context, Mapper::contextualYamlReader, typeOf(type), r -> r.readValue(reader));
  }

  public static <T> T fromMap(Map<String, ?> map, Class<T> type, Class<?>... subTypes) {
    return fromMap(map, Context.of(), type, subTypes);
  }

  public static <T> T fromMap(Map<String, ?> map, Consumer<PropertyIssue> propertyIssueConsumer, Class<T> type, Class<?>... subTypes) {
    return fromMap(map, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type, subTypes);
  }

  public static <T> T fromMap(Map<String, ?> map, Context context, Class<T> type, Class<?>... subTypes) {
    return convertMap(map, context, typeOf(type, subTypes));
  }

  public static <T> T fromMap(Map<String, ?> map, GenericType<T> type) {
    return fromMap(map, Context.of(), type);
  }

  public static <T> T fromMap(Map<String, ?> map, Consumer<PropertyIssue> propertyIssueConsumer, GenericType<T> type) {
    return fromMap(map, Context.ofPropertyIssueConsumer(propertyIssueConsumer), type);
  }

  public static <T> T fromMap(Map<String, ?> map, Context context, GenericType<T> type) {
    return convertMap(map, context, typeOf(type));
  }

  public static String toJson(Object obj) {
    return mapWithObjectMapper(jsonWriter, oM -> oM.writeValueAsString(obj));
  }

  public static void writeJson(Writer writer, Object obj) {
    mapWithObjectMapper(jsonWriter, oM -> { oM.writeValue(writer, obj); return null; });
  }

  public static String toYaml(Object obj) {
    return mapWithObjectMapper(yamlWriter, oM -> oM.writeValueAsString(obj));
  }

  public static void writeYaml(Writer writer, Object obj) {
    mapWithObjectMapper(yamlWriter, oM -> { oM.writeValue(writer, obj); return null; });
  }

  public static Map<String, Object> toMap(Object obj) {
    return mapWithObjectMapper(jsonWriter, oM -> oM.convertValue(obj, new TypeReference<>() {}));
  }

  @Builder(toBuilder = true)
  public static class Context {
    private final Consumer<PropertyIssue> propertyIssueConsumer;
    @Builder.Default
    private final List<Instantiator> instantiators = emptyList();
    private final boolean unknownFieldsReported;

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

    /**
     * @return context that reports fields without a counterpart in the target type as issues, instead of ignoring them
     */
    public Context withUnknownFieldsReported() {
      return toBuilder().unknownFieldsReported(true).build();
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
        public Object deserialize(JsonParser p, DeserializationContext ctx) {
          return i.constructor.apply(p.readValueAs(new TypeReference<>() {
          }));
        }
      }));
      return sm;
    }
  }

  @Getter
  public static class MappingException extends RuntimeException {
    private final PropertyIssues propertyIssues;

    public MappingException(Throwable cause) {
      super(messageOf(cause), cause);
      this.propertyIssues = PropertyIssues.of();
    }

    public MappingException(PropertyIssues propertyIssues) {
      super(propertyIssues.toString());
      this.propertyIssues = propertyIssues;
    }

    /**
     * @param cause problem, possibly from Jackson
     * @return its message without Jackson's exception class or source description, e.g. "Unexpected end-of-input at line 1, column 2"
     */
    private static String messageOf(Throwable cause) {
      if (cause instanceof JacksonException e && nonNull(e.getOriginalMessage())) {
        TokenStreamLocation location = e.getLocation();
        return removeLineBreaks(e.getOriginalMessage()) + (nonNull(location) && location.getLineNr() > 0
          ? String.format(" at line %d, column %d", location.getLineNr(), location.getColumnNr())
          : "");
      }
      return nonNull(cause.getMessage()) ? cause.getMessage() : cause.getClass().getSimpleName();
    }

    private static String removeLineBreaks(String text) {
      return text.replaceAll("\\R+", " ");
    }
  }

  private static <T> T read(Context context, Function<Context, ObjectMapper> objectMapper, Supplier<JavaType> type, Function<ObjectReader, T> readValue) {
    return throwMappingExceptionIfIssuesAndNoIssueConsumer(context, ctx ->
      mapWithObjectMapper(objectMapper.apply(ctx), oM ->
        readValue.apply(issueCollectingReader(oM, ctx, type.get()))
      )
    );
  }

  private static <T> T convertMap(Map<String, ?> map, Context context, Supplier<JavaType> type) {
    return read(context, Mapper::contextualJsonReader, type, reader -> {
      TokenBuffer tokens = TokenBuffer.forGeneration();
      mapSourceWriter.writeValue(tokens, map);
      return reader.readValue(tokens);
    });
  }

  private static Supplier<JavaType> typeOf(Class<?> type, Class<?>[] subTypes) {
    return () -> typeFactory.constructParametricType(type, subTypes);
  }

  private static Supplier<JavaType> typeOf(GenericType<?> type) {
    return () -> typeFactory.constructType(type.getType());
  }

  private static Consumer<MapperBuilder<?, ?>> prepForReading(List<Instantiator> instantiators) {
    return builder -> {
      builder
        .addModule(Instantiator.toModule(instantiators))
        .disable(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES); // ignore unknown fields
    };
  }

  private static void prepForWriting(MapperBuilder<?, ?> builder) {
    builder
      .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
      .changeDefaultPropertyInclusion(value -> value.withValueInclusion(JsonInclude.Include.NON_ABSENT))
      .addModule(new SimpleModule().setSerializerModifier(new PropertyBundleBeanSerializerModifier()));
  }

  private static ObjectMapper contextualJsonReader(Context ctx) {
    return ctx.instantiators.isEmpty() ? jsonReader :
      buildObjectMapper(jsonMapperBuilder(), prepForReading(ctx.instantiators));
  }

  private static ObjectMapper contextualYamlReader(Context ctx) {
    return ctx.instantiators.isEmpty() ? yamlReader :
      buildObjectMapper(YAMLMapper.builder(), prepForReading(ctx.instantiators));
  }

  private static ObjectReader issueCollectingReader(ObjectMapper m, Context ctx, JavaType type) {
    return m.readerFor(type)
      .withHandler(new PropertyIssueCollectingDeserializationProblemHandler(ctx.propertyIssueConsumer, ctx.unknownFieldsReported));
  }

  private static JsonMapper.Builder jsonMapperBuilder() {
    return JsonMapper.builder().disable(JsonWriteFeature.ESCAPE_FORWARD_SLASHES);
  }

  private static ObjectMapper buildObjectMapper(MapperBuilder<?, ?> builder, Consumer<MapperBuilder<?, ?>> prep) {
    builder
      .enable(DateTimeFeature.ONE_BASED_MONTHS, DateTimeFeature.WRITE_UTC_AS_OFFSET)
      .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
      .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
      .disable(EnumFeature.READ_ENUMS_USING_TO_STRING, EnumFeature.WRITE_ENUMS_USING_TO_STRING)
      .enable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
      .enable(MapperFeature.ALLOW_FINAL_FIELDS_AS_MUTATORS, MapperFeature.USE_GETTERS_AS_SETTERS)
      .disable(
        MapperFeature.DEFAULT_VIEW_INCLUSION,
        MapperFeature.DETECT_PARAMETER_NAMES,
        MapperFeature.FIX_FIELD_NAME_UPPER_CASE_PREFIX,
        MapperFeature.SORT_PROPERTIES_ALPHABETICALLY
      )
      .enable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
      .annotationIntrospector(AnnotationIntrospector.pair(
        new WithUnconventionalNameAnnotationIntrospector(),
        new WithFormatAnnotationIntrospector()
      ))
      .propertyNamingStrategy(new FirstCharCaseIgnoredPropertyNamingStrategy());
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
      throw new MappingException(propertyIssues);
    return t;
  }
}