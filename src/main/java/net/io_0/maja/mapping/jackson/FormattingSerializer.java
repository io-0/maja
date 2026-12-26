package net.io_0.maja.mapping.jackson;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdScalarSerializer;

class FormattingSerializer extends StdScalarSerializer<Object> {
  private final DateTimePattern pattern;

  FormattingSerializer(DateTimePattern pattern) {
    super(Object.class);
    this.pattern = pattern;
  }

  @Override
  public void serialize(Object value, JsonGenerator gen, SerializationContext ctx) {
    gen.writeString(pattern.format(value));
  }
}
