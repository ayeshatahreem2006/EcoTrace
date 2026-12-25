package com.gss.plantmap.service;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SyncServiceTest {
  @Test void syncMergesCampusAndObservationData() {
    DocumentStoreService store=Mockito.mock(DocumentStoreService.class);
    Mockito.when(store.tombstones()).thenReturn(new HashSet<>());
    Mockito.when(store.list(Mockito.anyString(), Mockito.anyMap())).thenReturn(List.of());
    SyncService service=new SyncService(store);
    Map<String,Object> body=new HashMap<>();
    body.put("campusId","c1");
    body.put("campuses",List.of(Map.of("id","c1","campusName","GSSSIETW")));
    body.put("plantMaster",List.of()); body.put("areas",List.of(Map.of("id","a1","name","Garden")));
    body.put("observations",List.of(Map.of("id","o1","count",1,"latitude",12.3,"longitude",76.6)));
    body.put("auditLogs",List.of()); body.put("deleted",Map.of());
    Map<String,Object> out=service.sync(body);
    assertTrue(out.containsKey("campuses"));
    Mockito.verify(store).upsertMany(Mockito.eq("campuses"), Mockito.anyList());
    Mockito.verify(store).upsertMany(Mockito.eq("observations"), Mockito.anyList());
  }
}
