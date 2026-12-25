package com.gss.plantmap.controller;

import com.gss.plantmap.service.DocumentStoreService;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/export")
public class ExcelController {
  private final DocumentStoreService store;

  public ExcelController(DocumentStoreService store) {
    this.store = store;
  }

  @GetMapping(value = "/plants.xlsx", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
  public ResponseEntity<byte[]> plants(@RequestParam(required = false) String campusId) throws IOException {
    if (campusId == null || campusId.isBlank()) {
      return ResponseEntity.badRequest().build();
    }

    if (!store.campusExists(campusId)) {
      return ResponseEntity.notFound().build();
    }

    List<Map<String, Object>> observations = store.list("observations", Map.of("campusId", campusId));
    List<Map<String, Object>> plants = store.list("plantMaster", Map.of());
    List<Map<String, Object>> areas = store.list("areas", Map.of("campusId", campusId));

    Map<String, Map<String, Object>> plantById = plants.stream()
        .filter(x -> x.get("id") != null)
        .collect(Collectors.toMap(x -> String.valueOf(x.get("id")), Function.identity(), (a, b) -> a));
    Map<String, Map<String, Object>> areaById = areas.stream()
        .filter(x -> x.get("id") != null)
        .collect(Collectors.toMap(x -> String.valueOf(x.get("id")), Function.identity(), (a, b) -> a));

    try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      var sh = wb.createSheet("Plant Observations");
      String[] headers = {"Plant", "Scientific Name", "Plant Source", "Area", "Count", "Latitude", "Longitude", "Health", "Native Status", "Survey Date", "Surveyor", "Remarks"};
      var hr = sh.createRow(0);
      for (int i = 0; i < headers.length; i++) hr.createCell(i).setCellValue(headers[i]);

      int rowIndex = 1;
      for (var o : observations) {
        var plant = o.get("plantId") == null ? null : plantById.get(String.valueOf(o.get("plantId")));
        var area = areaById.get(String.valueOf(o.get("areaId")));
        String plantName = String.valueOf(o.getOrDefault("plantNameSnapshot",
            plant == null ? o.getOrDefault("unknownLabel", "Unknown") : plant.getOrDefault("commonName", "")));
        String sciName = plant != null
            ? String.valueOf(plant.getOrDefault("scientificName", ""))
            : String.valueOf(o.getOrDefault("manualScientificName", o.getOrDefault("scientificNameSnapshot", "")));
        String source = String.valueOf(o.getOrDefault("plantSource",
            plant != null ? "dataset" : ("pending".equals(o.get("identificationStatus")) ? "unknown" : "manual")));
        var row = sh.createRow(rowIndex++);
        String[] values = {
            plantName,
            sciName,
            source,
            area == null ? String.valueOf(o.getOrDefault("areaId", "")) : String.valueOf(area.getOrDefault("name", "")),
            String.valueOf(o.getOrDefault("count", "")),
            String.valueOf(o.getOrDefault("latitude", "")),
            String.valueOf(o.getOrDefault("longitude", "")),
            String.valueOf(o.getOrDefault("health", "")),
            String.valueOf(o.getOrDefault("native", "")),
            String.valueOf(o.getOrDefault("surveyDate", "")),
            String.valueOf(o.getOrDefault("surveyor", "")),
            String.valueOf(o.getOrDefault("remarks", ""))
        };
        for (int i = 0; i < values.length; i++) row.createCell(i).setCellValue(values[i]);
      }

      for (int i = 0; i < headers.length; i++) sh.autoSizeColumn(i);
      wb.write(out);
      return ResponseEntity.ok()
          .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=campus_plant_observations.xlsx")
          .body(out.toByteArray());
    }
  }
}
