package com.gss.plantmap.service;

import java.util.*;

/**
 * Central lossless merge and reconstruction helper for EcoTrace entities.
 *
 * Guarantees:
 * - Unknown/dynamic fields are preserved in {@code extraData} across partial updates.
 * - Known fields omitted on partial updates are NOT overwritten.
 * - {@code rawSourceMeta.absentFields} distinguishes absent keys from explicit JSON nulls.
 * - {@code rawSourceMeta.rawOverrides} preserves original uncoerced values when a known
 *   column holds a type that cannot be represented losslessly in the typed SQL column.
 */
public final class EntityMapCodec {
  public static final String META_ABSENT_FIELDS = "absentFields";
  public static final String META_RAW_OVERRIDES = "rawOverrides";

  private static final Set<String> INTERNAL_KEYS = Set.of(
      "_id", "mongo_id", "is_deleted", "deleted_at", "deleted_by", "raw_source_meta", "extra_data"
  );

  private EntityMapCodec() {}

  public static Map<String, Object> copyMap(Map<String, Object> source) {
    if (source == null || source.isEmpty()) return new LinkedHashMap<>();
    Map<String, Object> copy = new LinkedHashMap<>();
    source.forEach((k, v) -> copy.put(k, deepCopy(v)));
    return copy;
  }

  public static List<Object> copyList(List<?> source) {
    if (source == null || source.isEmpty()) return new ArrayList<>();
    List<Object> copy = new ArrayList<>(source.size());
    for (Object item : source) {
      copy.add(deepCopy(item));
    }
    return copy;
  }

  public static Object deepCopy(Object value) {
    if (value instanceof Map<?, ?> m) {
      Map<String, Object> copy = new LinkedHashMap<>();
      m.forEach((k, v) -> copy.put(String.valueOf(k), deepCopy(v)));
      return copy;
    }
    if (value instanceof List<?> list) {
      List<Object> copy = new ArrayList<>(list.size());
      for (Object item : list) {
        copy.add(deepCopy(item));
      }
      return copy;
    }
    return value;
  }

  public static Set<String> getAbsentFields(Map<String, Object> rawSourceMeta) {
    if (rawSourceMeta == null) return new LinkedHashSet<>();
    Object raw = rawSourceMeta.get(META_ABSENT_FIELDS);
    if (raw instanceof Collection<?> col) {
      Set<String> set = new LinkedHashSet<>();
      for (Object o : col) {
        if (o != null) set.add(String.valueOf(o));
      }
      return set;
    }
    return new LinkedHashSet<>();
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> getRawOverrides(Map<String, Object> rawSourceMeta) {
    if (rawSourceMeta == null) return new LinkedHashMap<>();
    Object raw = rawSourceMeta.get(META_RAW_OVERRIDES);
    if (raw instanceof Map<?, ?> m) {
      return copyMap((Map<String, Object>) m);
    }
    return new LinkedHashMap<>();
  }

  public record MergeResult(Map<String, Object> extraData, Map<String, Object> rawSourceMeta) {}

  public static MergeResult mergeMetadata(
      Map<String, Object> incoming,
      Map<String, Object> existingExtra,
      Map<String, Object> existingMeta,
      Set<String> knownKeys,
      Set<String> transientKeys,
      boolean isNew) {
    Map<String, Object> extra = isNew ? new LinkedHashMap<>() : copyMap(existingExtra);
    Map<String, Object> meta = isNew ? new LinkedHashMap<>() : copyMap(existingMeta);
    Set<String> absent = isNew ? new LinkedHashSet<>() : getAbsentFields(meta);
    Map<String, Object> overrides = isNew ? new LinkedHashMap<>() : getRawOverrides(meta);

    if (isNew) {
      for (String key : knownKeys) {
        if (incoming == null || !incoming.containsKey(key)) {
          absent.add(key);
        }
      }
    } else if (incoming != null) {
      for (String key : knownKeys) {
        if (incoming.containsKey(key)) {
          absent.remove(key);
          overrides.remove(key);
        }
      }
    }

    if (incoming != null) {
      for (Map.Entry<String, Object> entry : incoming.entrySet()) {
        String key = entry.getKey();
        if (key == null || INTERNAL_KEYS.contains(key)) continue;
        if (transientKeys != null && transientKeys.contains(key)) continue;
        if (knownKeys.contains(key)) continue;
        extra.put(key, deepCopy(entry.getValue()));
      }
    }

    if (absent.isEmpty()) {
      meta.remove(META_ABSENT_FIELDS);
    } else {
      meta.put(META_ABSENT_FIELDS, new ArrayList<>(absent));
    }

    if (overrides.isEmpty()) {
      meta.remove(META_RAW_OVERRIDES);
    } else {
      meta.put(META_RAW_OVERRIDES, overrides);
    }

    return new MergeResult(extra, meta);
  }

  public static void recordRawOverride(Map<String, Object> meta, String key, Object rawValue) {
    Map<String, Object> overrides = getRawOverrides(meta);
    overrides.put(key, deepCopy(rawValue));
    meta.put(META_RAW_OVERRIDES, overrides);
  }

  public static Map<String, Object> reconstruct(
      Map<String, Object> extraData,
      Map<String, Object> rawSourceMeta,
      Map<String, Object> typedFields) {
    Map<String, Object> out = copyMap(extraData);
    Set<String> absent = getAbsentFields(rawSourceMeta);
    Map<String, Object> overrides = getRawOverrides(rawSourceMeta);

    if (typedFields != null) {
      typedFields.forEach((k, v) -> {
        if (!absent.contains(k)) {
          out.put(k, deepCopy(v));
        }
      });
    }

    overrides.forEach((k, v) -> out.put(k, deepCopy(v)));
    return out;
  }

  public static void clearAbsent(Map<String, Object> meta, String key) {
    Set<String> absent = getAbsentFields(meta);
    if (absent.remove(key)) {
      if (absent.isEmpty()) meta.remove(META_ABSENT_FIELDS);
      else meta.put(META_ABSENT_FIELDS, new ArrayList<>(absent));
    }
  }

  public static String asString(Object value, String key, Map<String, Object> meta) {
    if (value == null) return null;
    if (value instanceof String s) return s;
    recordRawOverride(meta, key, value);
    return String.valueOf(value);
  }

  public static Integer asInteger(Object value, String key, Map<String, Object> meta) {
    if (value == null) return null;
    if (value instanceof Integer i) return i;
    if (value instanceof Number n) {
      double d = n.doubleValue();
      if (Double.isFinite(d) && d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
        if (!(value instanceof Long)) return n.intValue();
        recordRawOverride(meta, key, value);
        return n.intValue();
      }
      recordRawOverride(meta, key, value);
      return null;
    }
    if (value instanceof String s) {
      recordRawOverride(meta, key, value);
      try {
        return Integer.parseInt(s.trim());
      } catch (NumberFormatException ignored) {
        return null;
      }
    }
    recordRawOverride(meta, key, value);
    return null;
  }

  public static Long asLong(Object value, String key, Map<String, Object> meta) {
    if (value == null) return null;
    if (value instanceof Long l) return l;
    if (value instanceof Integer i) return i.longValue();
    if (value instanceof Number n) {
      double d = n.doubleValue();
      if (Double.isFinite(d) && d == Math.rint(d)) {
        recordRawOverride(meta, key, value);
        return n.longValue();
      }
      recordRawOverride(meta, key, value);
      return null;
    }
    if (value instanceof String s) {
      recordRawOverride(meta, key, value);
      try {
        return Long.parseLong(s.trim());
      } catch (NumberFormatException ignored) {
        return null;
      }
    }
    recordRawOverride(meta, key, value);
    return null;
  }

  public static Double asDouble(Object value, String key, Map<String, Object> meta) {
    if (value == null) return null;
    if (value instanceof Double d) {
      if (!Double.isFinite(d)) {
        recordRawOverride(meta, key, String.valueOf(d));
        return null;
      }
      return d;
    }
    if (value instanceof Number n) {
      double d = n.doubleValue();
      if (!Double.isFinite(d)) {
        recordRawOverride(meta, key, String.valueOf(d));
        return null;
      }
      return d;
    }
    if (value instanceof String s) {
      recordRawOverride(meta, key, value);
      try {
        double d = Double.parseDouble(s.trim());
        return Double.isFinite(d) ? d : null;
      } catch (NumberFormatException ignored) {
        return null;
      }
    }
    recordRawOverride(meta, key, value);
    return null;
  }

  public static Boolean asBoolean(Object value, String key, Map<String, Object> meta) {
    if (value == null) return null;
    if (value instanceof Boolean b) return b;
    recordRawOverride(meta, key, value);
    if (value instanceof String s) {
      if ("true".equalsIgnoreCase(s.trim())) return true;
      if ("false".equalsIgnoreCase(s.trim())) return false;
    }
    return null;
  }

  public static List<Object> asList(Object value, String key, Map<String, Object> meta) {
    if (value == null) return new ArrayList<>();
    if (value instanceof List<?> list) return copyList(list);
    recordRawOverride(meta, key, value);
    return new ArrayList<>();
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> asObjectMap(Object value, String key, Map<String, Object> meta) {
    if (value == null) return new LinkedHashMap<>();
    if (value instanceof Map<?, ?> m) return copyMap((Map<String, Object>) m);
    recordRawOverride(meta, key, value);
    return new LinkedHashMap<>();
  }
}
