package net.io_0.maja.mapping.jackson;

import net.io_0.maja.PropertyBuildingUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static java.util.Collections.emptyList;
import static java.util.Objects.nonNull;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

/**
 * Finds the field names someone most likely meant when misspelling one.
 */
interface NameSuggestions {
  static List<String> closestTo(String unknownName, Class<?> type, Collection<?> knownJavaNames) {
    int maxDistance = unknownName.length() <= 4 ? 1 : 2;

    TreeMap<Integer, List<String>> namesByDistance = knownJavaNames.stream()
      .map(Object::toString)
      .map(javaName -> PropertyBuildingUtils.javaNameToAnnotatedName(type, javaName).orElse(javaName))
      .filter(name -> Math.abs(name.length() - unknownName.length()) <= maxDistance)
      .collect(groupingBy(name -> distance(unknownName.toLowerCase(), name.toLowerCase()), TreeMap::new, toList()));

    Map.Entry<Integer, List<String>> closest = namesByDistance.firstEntry();
    return nonNull(closest) && closest.getKey() <= maxDistance ? closest.getValue() : emptyList();
  }

  /**
   * Damerau-Levenshtein distance: inserted, deleted, replaced and swapped neighbouring letters each count as one edit.
   */
  private static int distance(String a, String b) {
    int[][] distances = new int[a.length() + 1][b.length() + 1];
    for (int i = 0; i <= a.length(); i++) {
      distances[i][0] = i;
    }
    for (int j = 0; j <= b.length(); j++) {
      distances[0][j] = j;
    }

    for (int i = 1; i <= a.length(); i++) {
      for (int j = 1; j <= b.length(); j++) {
        int replacement = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
        distances[i][j] = Math.min(
          Math.min(distances[i - 1][j] + 1, distances[i][j - 1] + 1),
          distances[i - 1][j - 1] + replacement
        );
        if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
          distances[i][j] = Math.min(distances[i][j], distances[i - 2][j - 2] + 1);
        }
      }
    }
    return distances[a.length()][b.length()];
  }
}
