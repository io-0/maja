package net.io_0.maja.internal.jackson;

import net.io_0.maja.internal.format.FieldFormat;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdScalarSerializer;

import java.math.BigDecimal;

class FormattingSerializer extends StdScalarSerializer<Object> {
  private final FieldFormat format;

  FormattingSerializer(FieldFormat format) {
    super(Object.class);
    this.format = format;
  }

  @Override
  public void serialize(Object value, JsonGenerator gen, SerializationContext ctx) {
    switch (format.format(value)) {
      case Long number -> gen.writeNumber(number);
      case BigDecimal number -> gen.writeNumber(number);
      case Object text -> gen.writeString(text.toString());
    }
  }
}
