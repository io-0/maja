package net.io_0.maja.mapping.jackson;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdScalarDeserializer;

import java.time.DateTimeException;

class FormattingDeserializer extends StdScalarDeserializer<Object> {
  private final DateTimePattern pattern;

  FormattingDeserializer(DateTimePattern pattern) {
    super(pattern.type());
    this.pattern = pattern;
  }

  @Override
  public Object deserialize(JsonParser p, DeserializationContext ctx) {
    if (!p.currentToken().isScalarValue()) {
      Object substitute = ctx.handleUnexpectedToken(ctx.constructType(pattern.type()), p);
      p.skipChildren();
      return substitute;
    }

    String text = p.getString().trim();
    try {
      return pattern.parse(text);
    } catch (DateTimeException e) {
      return ctx.handleWeirdStringValue(pattern.type(), text, String.format("expected format %s", pattern.pattern()));
    }
  }
}
