package net.io_0.maja.internal.jackson;

import net.io_0.maja.WithFormat;
import net.io_0.maja.internal.format.FieldFormat;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.deser.std.StdScalarDeserializer;
import tools.jackson.databind.introspect.Annotated;
import tools.jackson.databind.introspect.NopAnnotationIntrospector;
import tools.jackson.databind.ser.std.StdScalarSerializer;

import static java.util.Objects.nonNull;

public class WithFormatAnnotationIntrospector extends NopAnnotationIntrospector {
  @Override
  public Object findSerializer(MapperConfig<?> config, Annotated annotated) {
    WithFormat format = annotated.getAnnotation(WithFormat.class);
    return nonNull(format) ? new TypeAwaitingSerializer(format.value()) : null;
  }

  @Override
  public Object findDeserializer(MapperConfig<?> config, Annotated annotated) {
    WithFormat format = annotated.getAnnotation(WithFormat.class);
    return nonNull(format) ? new TypeAwaitingDeserializer(format.value()) : null;
  }

  /**
   * Only knows the pattern. Jackson tells the field type afterwards and gets the actual serializer in return.
   */
  private static class TypeAwaitingSerializer extends StdScalarSerializer<Object> {
    private final String pattern;

    TypeAwaitingSerializer(String pattern) {
      super(Object.class);
      this.pattern = pattern;
    }

    @Override
    public ValueSerializer<?> createContextual(SerializationContext ctx, BeanProperty property) {
      return new FormattingSerializer(FieldFormat.of(property.getType().getRawClass(), pattern));
    }

    @Override
    public void serialize(Object value, JsonGenerator gen, SerializationContext ctx) {
      throw new IllegalStateException("field type is unknown");
    }
  }

  /**
   * Deserializing counterpart of {@link TypeAwaitingSerializer}.
   */
  private static class TypeAwaitingDeserializer extends StdScalarDeserializer<Object> {
    private final String pattern;

    TypeAwaitingDeserializer(String pattern) {
      super(Object.class);
      this.pattern = pattern;
    }

    @Override
    public ValueDeserializer<?> createContextual(DeserializationContext ctx, BeanProperty property) {
      return new FormattingDeserializer(FieldFormat.of(property.getType().getRawClass(), pattern));
    }

    @Override
    public Object deserialize(JsonParser p, DeserializationContext ctx) {
      throw new IllegalStateException("field type is unknown");
    }
  }
}
