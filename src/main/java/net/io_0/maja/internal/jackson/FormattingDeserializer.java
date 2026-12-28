package net.io_0.maja.internal.jackson;

import net.io_0.maja.internal.format.FieldFormat;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdScalarDeserializer;

import java.time.DateTimeException;

class FormattingDeserializer extends StdScalarDeserializer<Object> {
  private final FieldFormat format;

  FormattingDeserializer(FieldFormat format) {
    super(format.type());
    this.format = format;
  }

  @Override
  public Object deserialize(JsonParser p, DeserializationContext ctx) {
    if (!p.currentToken().isScalarValue()) {
      Object substitute = ctx.handleUnexpectedToken(ctx.constructType(format.type()), p);
      p.skipChildren();
      return substitute;
    }

    String text = p.getString().trim();
    try {
      return format.parse(text);
    } catch (DateTimeException e) {
      ctx.setAttribute(PropertyIssueCollectingDeserializationProblemHandler.EXPECTATION, format.expectation());
      return ctx.handleWeirdStringValue(format.type(), text, format.expectation());
    }
  }
}
