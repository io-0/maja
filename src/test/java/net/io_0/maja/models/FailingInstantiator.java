package net.io_0.maja.models;

import java.util.Map;

public interface FailingInstantiator {
  static FailingInstantiator getInstance(Map<String, Object> data) {
    throw new IllegalStateException("factory broke");
  }
}
