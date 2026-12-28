package net.io_0.maja.internal.jackson;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;
import net.io_0.maja.PropertyBundle;
import java.util.List;

import static java.util.Objects.isNull;
import static net.io_0.maja.internal.PropertyBuildingUtils.annotatedNameToJavaName;

/**
 * We want to be able to explicitly set null as value for a property but we don't want all properties serialized that were initialised with null.
 * It enables us to work with null e.g. RFC 7386 - JSON Merge Patch.
 * This modifier only works if PropertyBundle.class is extended, setters use it and the serialization skips properties with null values.
 * The first condition defines us that we serialize null if a property was actively set to null via setter.
 * The second one can be archived for instance with the serializationInclusion(JsonInclude.Include.NON_ABSENT) configuration.
 */
public class PropertyBundleBeanSerializerModifier extends ValueSerializerModifier {
  @Override
  public List<BeanPropertyWriter> changeProperties(SerializationConfig config, BeanDescription.Supplier beanDesc, List<BeanPropertyWriter> beanProperties) {
    if (extendsPropertyBundle(beanDesc.getBeanClass())) {
      for (int i = 0; i < beanProperties.size(); i++) {
        BeanPropertyWriter beanPropertyWriter = beanProperties.get(i);

        // wrap original BeanPropertyWriter
        BeanPropertyWriter writer = new PropertyBundleBeanPropertyWriter(beanPropertyWriter, beanPropertyWriter.getName());
        beanProperties.set(i, writer);
      }
    }

    return super.changeProperties(config, beanDesc, beanProperties);
  }

  private static boolean extendsPropertyBundle(Class<?> type) {
    return PropertyBundle.class.isAssignableFrom(type);
  }

  static private class PropertyBundleBeanPropertyWriter extends BeanPropertyWriter {
    private PropertyBundleBeanPropertyWriter(BeanPropertyWriter base, String newSimpleName) {
      super(base, base.getFullName().withSimpleName(newSimpleName));
    }

    @Override
    public void serializeAsProperty(Object bean, JsonGenerator gen, SerializationContext ctx) throws Exception {
      if (extendsPropertyBundle(bean.getClass())) {
        PropertyBundle model = (PropertyBundle) bean;

        if (model.isPropertySet(getName()) || annotatedNameToJavaName(model, getName()).map(model::isPropertySet).orElse(false)) {
          // write null despite any settings if property was set to null via setter
          if (isNull(get(bean))) {
            gen.writeNullProperty(getName());
            return;
          }
        } else {
          // never write unset properties
          return;
        }
      }

      super.serializeAsProperty(bean, gen, ctx);
    }
  }
}
