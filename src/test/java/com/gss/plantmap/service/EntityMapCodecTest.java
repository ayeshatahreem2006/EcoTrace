package com.gss.plantmap.service;

import com.gss.plantmap.model.Campus;
import com.gss.plantmap.model.Observation;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class EntityMapCodecTest {

  @Test
  void preservesNestedUnknownFieldsArraysAndExplicitNullsOnInsertAndPartialUpdate() {
    Observation obs = new Observation();
    Map<String, Object> initial = new LinkedHashMap<>();
    initial.put("id", "obs-1");
    initial.put("campusId", "camp-1");
    initial.put("count", 5);
    initial.put("unusedLegacyTag", "block-7");
    initial.put("explicitNullField", null);
    initial.put("nestedMeta", Map.of("source", "legacy-app", "flags", List.of("verified", 2, true)));

    obs.applyMap(initial, true);

    Map<String, Object> afterInsert = obs.toMap();
    assertEquals("obs-1", afterInsert.get("id"));
    assertEquals(5, afterInsert.get("count"));
    assertEquals("block-7", afterInsert.get("unusedLegacyTag"));
    assertTrue(afterInsert.containsKey("explicitNullField"));
    assertNull(afterInsert.get("explicitNullField"));
    assertFalse(afterInsert.containsKey("remarks"));
    assertEquals(Map.of("source", "legacy-app", "flags", List.of("verified", 2, true)), afterInsert.get("nestedMeta"));

    Map<String, Object> partialUpdate = new LinkedHashMap<>();
    partialUpdate.put("id", "obs-1");
    partialUpdate.put("remarks", "Updated note");
    obs.applyMap(partialUpdate, false);

    Map<String, Object> afterUpdate = obs.toMap();
    assertEquals(5, afterUpdate.get("count"));
    assertEquals("Updated note", afterUpdate.get("remarks"));
    assertEquals("block-7", afterUpdate.get("unusedLegacyTag"));
    assertTrue(afterUpdate.containsKey("explicitNullField"));
    assertNull(afterUpdate.get("explicitNullField"));
    assertEquals(Map.of("source", "legacy-app", "flags", List.of("verified", 2, true)), afterUpdate.get("nestedMeta"));
  }

  @Test
  void preservesUncoercedRawOverrideAndClearsWhenClientProvidesNewValidValue() {
    Observation obs = new Observation();
    Map<String, Object> legacy = new LinkedHashMap<>();
    legacy.put("id", "obs-raw-1");
    legacy.put("campusId", "camp-1");
    legacy.put("count", "five");

    obs.applyMap(legacy, true);
    assertNull(obs.getCount());
    assertEquals("five", obs.toMap().get("count"));

    Map<String, Object> fix = new LinkedHashMap<>();
    fix.put("id", "obs-raw-1");
    fix.put("count", 7);
    obs.applyMap(fix, false);
    assertEquals(7, obs.getCount());
    assertEquals(7, obs.toMap().get("count"));
  }

  @Test
  void stripsTransientCampusKeysFromExtraData() {
    Campus campus = new Campus();
    Map<String, Object> incoming = new LinkedHashMap<>();
    incoming.put("id", "camp-1");
    incoming.put("campusName", "Main Campus");
    incoming.put("areaCount", 99);
    incoming.put("observationCount", 123);
    incoming.put("totalPlantCount", 456L);
    incoming.put("isOwner", true);
    incoming.put("_dirty", true);
    incoming.put("customLegacyProp", "keep-me");

    campus.applyMap(incoming, true);
    assertEquals(Map.of("customLegacyProp", "keep-me"), campus.getExtraData());
    Map<String, Object> out = campus.toMap();
    assertFalse(out.containsKey("areaCount"));
    assertFalse(out.containsKey("isOwner"));
    assertFalse(out.containsKey("_dirty"));
    assertEquals("keep-me", out.get("customLegacyProp"));
  }
}
