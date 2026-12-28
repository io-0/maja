package net.io_0.maja;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.With;

import static java.lang.String.format;

@Value
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class PropertyIssue {
  String propertyName;
  Issue issue;

  public static PropertyIssue of(String propertyName, Issue issue) {
    return new PropertyIssue(propertyName, issue);
  }

  public static PropertyIssue of(String propertyName, String code, String message) {
    return new PropertyIssue(propertyName, Issue.of(code, message));
  }

  public PropertyIssue withMessage(String message) {
    return new PropertyIssue(propertyName, issue.withMessage(message));
  }

  public PropertyIssue withPropertyNamePrefix(String prefix) {
    return new PropertyIssue(prefix + propertyName, issue);
  }

  @Value
  @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
  public static class Issue {
    String code;
    @With String message;

    public static Issue of(String code, String message) {
      return new Issue(code, message);
    }

    @Override
    public String toString() {
      return format("Issue(code=%s, message=%s)", code, message);
    }
  }
}
