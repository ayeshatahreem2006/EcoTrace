package com.gss.plantmap.model;

import com.gss.plantmap.service.EntityMapCodec;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Entity
@Table(name = "campuses")
public class Campus {
  public static final Set<String> KNOWN_KEYS = Set.of(
      "id", "campusName", "collegeName", "city", "surveyName", "surveyorName",
      "campusMapUrl", "ownerId", "updatedBy", "createdAt", "updatedAt"
  );

  public static final Set<String> TRANSIENT_KEYS = Set.of(
      "areaCount", "observationCount", "totalPlantCount", "isOwner", "_dirty"
  );

  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "campus_name", columnDefinition = "text")
  private String campusName;

  @Column(name = "college_name", columnDefinition = "text")
  private String collegeName;

  @Column(name = "city", columnDefinition = "text")
  private String city;

  @Column(name = "survey_name", columnDefinition = "text")
  private String surveyName;

  @Column(name = "surveyor_name", columnDefinition = "text")
  private String surveyorName;

  @Column(name = "campus_map_url", columnDefinition = "text")
  private String campusMapUrl;

  @Column(name = "owner_id", columnDefinition = "text")
  private String ownerId;

  @Column(name = "updated_by", columnDefinition = "text")
  private String updatedBy;

  @Column(name = "created_at")
  private Long createdAt;

  @Column(name = "updated_at")
  private Long updatedAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "extra_data", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> extraData = new LinkedHashMap<>();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_source_meta", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> rawSourceMeta = new LinkedHashMap<>();

  @Column(name = "is_deleted", nullable = false)
  private boolean deleted = false;

  @Column(name = "deleted_at")
  private Long deletedAt;

  @Column(name = "deleted_by", columnDefinition = "text")
  private String deletedBy;

  public Campus() {}

  public void applyMap(Map<String, Object> incoming, boolean isNew) {
    EntityMapCodec.MergeResult merged = EntityMapCodec.mergeMetadata(
        incoming, this.extraData, this.rawSourceMeta, KNOWN_KEYS, TRANSIENT_KEYS, isNew);
    Map<String, Object> meta = merged.rawSourceMeta();

    if (incoming.containsKey("id") && incoming.get("id") != null) {
      this.id = String.valueOf(incoming.get("id"));
    }
    if (incoming.containsKey("campusName")) this.campusName = EntityMapCodec.asString(incoming.get("campusName"), "campusName", meta);
    if (incoming.containsKey("collegeName")) this.collegeName = EntityMapCodec.asString(incoming.get("collegeName"), "collegeName", meta);
    if (incoming.containsKey("city")) this.city = EntityMapCodec.asString(incoming.get("city"), "city", meta);
    if (incoming.containsKey("surveyName")) this.surveyName = EntityMapCodec.asString(incoming.get("surveyName"), "surveyName", meta);
    if (incoming.containsKey("surveyorName")) this.surveyorName = EntityMapCodec.asString(incoming.get("surveyorName"), "surveyorName", meta);
    if (incoming.containsKey("campusMapUrl")) this.campusMapUrl = EntityMapCodec.asString(incoming.get("campusMapUrl"), "campusMapUrl", meta);
    if (incoming.containsKey("ownerId")) this.ownerId = EntityMapCodec.asString(incoming.get("ownerId"), "ownerId", meta);
    if (incoming.containsKey("updatedBy")) this.updatedBy = EntityMapCodec.asString(incoming.get("updatedBy"), "updatedBy", meta);
    if (incoming.containsKey("createdAt")) this.createdAt = EntityMapCodec.asLong(incoming.get("createdAt"), "createdAt", meta);
    if (incoming.containsKey("updatedAt")) this.updatedAt = EntityMapCodec.asLong(incoming.get("updatedAt"), "updatedAt", meta);

    this.extraData = merged.extraData();
    this.rawSourceMeta = meta;
  }

  public Map<String, Object> toMap() {
    Map<String, Object> typed = new LinkedHashMap<>();
    typed.put("id", id);
    typed.put("campusName", campusName);
    typed.put("collegeName", collegeName);
    typed.put("city", city);
    typed.put("surveyName", surveyName);
    typed.put("surveyorName", surveyorName);
    typed.put("campusMapUrl", campusMapUrl);
    typed.put("ownerId", ownerId);
    typed.put("updatedBy", updatedBy);
    typed.put("createdAt", createdAt);
    typed.put("updatedAt", updatedAt);
    return EntityMapCodec.reconstruct(extraData, rawSourceMeta, typed);
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMongoId() { return mongoId; }
  public void setMongoId(String mongoId) { this.mongoId = mongoId; }
  public String getCampusName() { return campusName; }
  public void setCampusName(String campusName) { this.campusName = campusName; }
  public String getCollegeName() { return collegeName; }
  public void setCollegeName(String collegeName) { this.collegeName = collegeName; }
  public String getCity() { return city; }
  public void setCity(String city) { this.city = city; }
  public String getSurveyName() { return surveyName; }
  public void setSurveyName(String surveyName) { this.surveyName = surveyName; }
  public String getSurveyorName() { return surveyorName; }
  public void setSurveyorName(String surveyorName) { this.surveyorName = surveyorName; }
  public String getCampusMapUrl() { return campusMapUrl; }
  public void setCampusMapUrl(String campusMapUrl) { this.campusMapUrl = campusMapUrl; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String ownerId) {
    this.ownerId = ownerId;
    Map<String, Object> meta = EntityMapCodec.copyMap(this.rawSourceMeta);
    EntityMapCodec.clearAbsent(meta, "ownerId");
    this.rawSourceMeta = meta;
  }
  public String getUpdatedBy() { return updatedBy; }
  public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
  public Long getCreatedAt() { return createdAt; }
  public void setCreatedAt(Long createdAt) { this.createdAt = createdAt; }
  public Long getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Long updatedAt) { this.updatedAt = updatedAt; }
  public Map<String, Object> getExtraData() { return extraData; }
  public void setExtraData(Map<String, Object> extraData) { this.extraData = extraData == null ? new LinkedHashMap<>() : extraData; }
  public Map<String, Object> getRawSourceMeta() { return rawSourceMeta; }
  public void setRawSourceMeta(Map<String, Object> rawSourceMeta) { this.rawSourceMeta = rawSourceMeta == null ? new LinkedHashMap<>() : rawSourceMeta; }
  public boolean isDeleted() { return deleted; }
  public void setDeleted(boolean deleted) { this.deleted = deleted; }
  public Long getDeletedAt() { return deletedAt; }
  public void setDeletedAt(Long deletedAt) { this.deletedAt = deletedAt; }
  public String getDeletedBy() { return deletedBy; }
  public void setDeletedBy(String deletedBy) { this.deletedBy = deletedBy; }
}
