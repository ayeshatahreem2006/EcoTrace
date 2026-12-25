package com.gss.plantmap.model;

import com.gss.plantmap.service.EntityMapCodec;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.*;

@Entity
@Table(name = "observations")
public class Observation {
  public static final Set<String> KNOWN_KEYS = Set.of(
      "id", "campusId", "areaId", "plantId", "plantSource", "plantNameSnapshot",
      "scientificNameSnapshot", "manualScientificName", "manualPlantType", "manualNotes",
      "unknownLabel", "identificationStatus", "count", "latitude", "longitude",
      "gpsAccuracy", "height", "girth", "growthForm", "health", "native",
      "flowerPresent", "fruitPresent", "remarks", "photos", "customFields",
      "surveyDate", "surveyor", "ownerId", "updatedBy", "updatedAt"
  );

  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "campus_id", columnDefinition = "text")
  private String campusId;

  @Column(name = "area_id", columnDefinition = "text")
  private String areaId;

  @Column(name = "plant_id", columnDefinition = "text")
  private String plantId;

  @Column(name = "plant_source", columnDefinition = "text")
  private String plantSource;

  @Column(name = "plant_name_snapshot", columnDefinition = "text")
  private String plantNameSnapshot;

  @Column(name = "scientific_name_snapshot", columnDefinition = "text")
  private String scientificNameSnapshot;

  @Column(name = "manual_scientific_name", columnDefinition = "text")
  private String manualScientificName;

  @Column(name = "manual_plant_type", columnDefinition = "text")
  private String manualPlantType;

  @Column(name = "manual_notes", columnDefinition = "text")
  private String manualNotes;

  @Column(name = "unknown_label", columnDefinition = "text")
  private String unknownLabel;

  @Column(name = "identification_status", columnDefinition = "text")
  private String identificationStatus;

  @Column(name = "count")
  private Integer count;

  @Column(name = "latitude")
  private Double latitude;

  @Column(name = "longitude")
  private Double longitude;

  @Column(name = "gps_accuracy")
  private Double gpsAccuracy;

  @Column(name = "height", columnDefinition = "text")
  private String height;

  @Column(name = "girth", columnDefinition = "text")
  private String girth;

  @Column(name = "growth_form", columnDefinition = "text")
  private String growthForm;

  @Column(name = "health", columnDefinition = "text")
  private String health;

  @Column(name = "native_status", columnDefinition = "text")
  private String nativeStatus;

  @Column(name = "flower_present")
  private Boolean flowerPresent;

  @Column(name = "fruit_present")
  private Boolean fruitPresent;

  @Column(name = "remarks", columnDefinition = "text")
  private String remarks;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "photos", nullable = false, columnDefinition = "jsonb")
  private List<Object> photos = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "custom_fields", nullable = false, columnDefinition = "jsonb")
  private List<Object> customFields = new ArrayList<>();

  @Column(name = "survey_date")
  private Long surveyDate;

  @Column(name = "surveyor", columnDefinition = "text")
  private String surveyor;

  @Column(name = "owner_id", columnDefinition = "text")
  private String ownerId;

  @Column(name = "updated_by", columnDefinition = "text")
  private String updatedBy;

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

  public Observation() {}

  public void applyMap(Map<String, Object> incoming, boolean isNew) {
    EntityMapCodec.MergeResult merged = EntityMapCodec.mergeMetadata(
        incoming, this.extraData, this.rawSourceMeta, KNOWN_KEYS, Set.of(), isNew);
    Map<String, Object> meta = merged.rawSourceMeta();

    if (incoming.containsKey("id") && incoming.get("id") != null) {
      this.id = String.valueOf(incoming.get("id"));
    }
    if (incoming.containsKey("campusId")) this.campusId = EntityMapCodec.asString(incoming.get("campusId"), "campusId", meta);
    if (incoming.containsKey("areaId")) this.areaId = EntityMapCodec.asString(incoming.get("areaId"), "areaId", meta);
    if (incoming.containsKey("plantId")) this.plantId = EntityMapCodec.asString(incoming.get("plantId"), "plantId", meta);
    if (incoming.containsKey("plantSource")) this.plantSource = EntityMapCodec.asString(incoming.get("plantSource"), "plantSource", meta);
    if (incoming.containsKey("plantNameSnapshot")) this.plantNameSnapshot = EntityMapCodec.asString(incoming.get("plantNameSnapshot"), "plantNameSnapshot", meta);
    if (incoming.containsKey("scientificNameSnapshot")) this.scientificNameSnapshot = EntityMapCodec.asString(incoming.get("scientificNameSnapshot"), "scientificNameSnapshot", meta);
    if (incoming.containsKey("manualScientificName")) this.manualScientificName = EntityMapCodec.asString(incoming.get("manualScientificName"), "manualScientificName", meta);
    if (incoming.containsKey("manualPlantType")) this.manualPlantType = EntityMapCodec.asString(incoming.get("manualPlantType"), "manualPlantType", meta);
    if (incoming.containsKey("manualNotes")) this.manualNotes = EntityMapCodec.asString(incoming.get("manualNotes"), "manualNotes", meta);
    if (incoming.containsKey("unknownLabel")) this.unknownLabel = EntityMapCodec.asString(incoming.get("unknownLabel"), "unknownLabel", meta);
    if (incoming.containsKey("identificationStatus")) this.identificationStatus = EntityMapCodec.asString(incoming.get("identificationStatus"), "identificationStatus", meta);
    if (incoming.containsKey("count")) this.count = EntityMapCodec.asInteger(incoming.get("count"), "count", meta);
    if (incoming.containsKey("latitude")) this.latitude = EntityMapCodec.asDouble(incoming.get("latitude"), "latitude", meta);
    if (incoming.containsKey("longitude")) this.longitude = EntityMapCodec.asDouble(incoming.get("longitude"), "longitude", meta);
    if (incoming.containsKey("gpsAccuracy")) this.gpsAccuracy = EntityMapCodec.asDouble(incoming.get("gpsAccuracy"), "gpsAccuracy", meta);
    if (incoming.containsKey("height")) this.height = EntityMapCodec.asString(incoming.get("height"), "height", meta);
    if (incoming.containsKey("girth")) this.girth = EntityMapCodec.asString(incoming.get("girth"), "girth", meta);
    if (incoming.containsKey("growthForm")) this.growthForm = EntityMapCodec.asString(incoming.get("growthForm"), "growthForm", meta);
    if (incoming.containsKey("health")) this.health = EntityMapCodec.asString(incoming.get("health"), "health", meta);
    if (incoming.containsKey("native")) this.nativeStatus = EntityMapCodec.asString(incoming.get("native"), "native", meta);
    if (incoming.containsKey("flowerPresent")) this.flowerPresent = EntityMapCodec.asBoolean(incoming.get("flowerPresent"), "flowerPresent", meta);
    if (incoming.containsKey("fruitPresent")) this.fruitPresent = EntityMapCodec.asBoolean(incoming.get("fruitPresent"), "fruitPresent", meta);
    if (incoming.containsKey("remarks")) this.remarks = EntityMapCodec.asString(incoming.get("remarks"), "remarks", meta);
    if (incoming.containsKey("photos")) this.photos = EntityMapCodec.asList(incoming.get("photos"), "photos", meta);
    if (incoming.containsKey("customFields")) this.customFields = EntityMapCodec.asList(incoming.get("customFields"), "customFields", meta);
    if (incoming.containsKey("surveyDate")) this.surveyDate = EntityMapCodec.asLong(incoming.get("surveyDate"), "surveyDate", meta);
    if (incoming.containsKey("surveyor")) this.surveyor = EntityMapCodec.asString(incoming.get("surveyor"), "surveyor", meta);
    if (incoming.containsKey("ownerId")) this.ownerId = EntityMapCodec.asString(incoming.get("ownerId"), "ownerId", meta);
    if (incoming.containsKey("updatedBy")) this.updatedBy = EntityMapCodec.asString(incoming.get("updatedBy"), "updatedBy", meta);
    if (incoming.containsKey("updatedAt")) this.updatedAt = EntityMapCodec.asLong(incoming.get("updatedAt"), "updatedAt", meta);

    this.extraData = merged.extraData();
    this.rawSourceMeta = meta;
  }

  public Map<String, Object> toMap() {
    Map<String, Object> typed = new LinkedHashMap<>();
    typed.put("id", id);
    typed.put("campusId", campusId);
    typed.put("areaId", areaId);
    typed.put("plantId", plantId);
    typed.put("plantSource", plantSource);
    typed.put("plantNameSnapshot", plantNameSnapshot);
    typed.put("scientificNameSnapshot", scientificNameSnapshot);
    typed.put("manualScientificName", manualScientificName);
    typed.put("manualPlantType", manualPlantType);
    typed.put("manualNotes", manualNotes);
    typed.put("unknownLabel", unknownLabel);
    typed.put("identificationStatus", identificationStatus);
    typed.put("count", count);
    typed.put("latitude", latitude);
    typed.put("longitude", longitude);
    typed.put("gpsAccuracy", gpsAccuracy);
    typed.put("height", height);
    typed.put("girth", girth);
    typed.put("growthForm", growthForm);
    typed.put("health", health);
    typed.put("native", nativeStatus);
    typed.put("flowerPresent", flowerPresent);
    typed.put("fruitPresent", fruitPresent);
    typed.put("remarks", remarks);
    typed.put("photos", photos);
    typed.put("customFields", customFields);
    typed.put("surveyDate", surveyDate);
    typed.put("surveyor", surveyor);
    typed.put("ownerId", ownerId);
    typed.put("updatedBy", updatedBy);
    typed.put("updatedAt", updatedAt);
    return EntityMapCodec.reconstruct(extraData, rawSourceMeta, typed);
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMongoId() { return mongoId; }
  public void setMongoId(String mongoId) { this.mongoId = mongoId; }
  public String getCampusId() { return campusId; }
  public void setCampusId(String campusId) { this.campusId = campusId; }
  public String getAreaId() { return areaId; }
  public void setAreaId(String areaId) { this.areaId = areaId; }
  public String getPlantId() { return plantId; }
  public void setPlantId(String plantId) { this.plantId = plantId; }
  public String getPlantSource() { return plantSource; }
  public void setPlantSource(String plantSource) { this.plantSource = plantSource; }
  public String getPlantNameSnapshot() { return plantNameSnapshot; }
  public void setPlantNameSnapshot(String plantNameSnapshot) { this.plantNameSnapshot = plantNameSnapshot; }
  public String getScientificNameSnapshot() { return scientificNameSnapshot; }
  public void setScientificNameSnapshot(String scientificNameSnapshot) { this.scientificNameSnapshot = scientificNameSnapshot; }
  public String getManualScientificName() { return manualScientificName; }
  public void setManualScientificName(String manualScientificName) { this.manualScientificName = manualScientificName; }
  public String getManualPlantType() { return manualPlantType; }
  public void setManualPlantType(String manualPlantType) { this.manualPlantType = manualPlantType; }
  public String getManualNotes() { return manualNotes; }
  public void setManualNotes(String manualNotes) { this.manualNotes = manualNotes; }
  public String getUnknownLabel() { return unknownLabel; }
  public void setUnknownLabel(String unknownLabel) { this.unknownLabel = unknownLabel; }
  public String getIdentificationStatus() { return identificationStatus; }
  public void setIdentificationStatus(String identificationStatus) { this.identificationStatus = identificationStatus; }
  public Integer getCount() { return count; }
  public void setCount(Integer count) { this.count = count; }
  public Double getLatitude() { return latitude; }
  public void setLatitude(Double latitude) { this.latitude = latitude; }
  public Double getLongitude() { return longitude; }
  public void setLongitude(Double longitude) { this.longitude = longitude; }
  public Double getGpsAccuracy() { return gpsAccuracy; }
  public void setGpsAccuracy(Double gpsAccuracy) { this.gpsAccuracy = gpsAccuracy; }
  public String getHeight() { return height; }
  public void setHeight(String height) { this.height = height; }
  public String getGirth() { return girth; }
  public void setGirth(String girth) { this.girth = girth; }
  public String getGrowthForm() { return growthForm; }
  public void setGrowthForm(String growthForm) { this.growthForm = growthForm; }
  public String getHealth() { return health; }
  public void setHealth(String health) { this.health = health; }
  public String getNativeStatus() { return nativeStatus; }
  public void setNativeStatus(String nativeStatus) { this.nativeStatus = nativeStatus; }
  public Boolean getFlowerPresent() { return flowerPresent; }
  public void setFlowerPresent(Boolean flowerPresent) { this.flowerPresent = flowerPresent; }
  public Boolean getFruitPresent() { return fruitPresent; }
  public void setFruitPresent(Boolean fruitPresent) { this.fruitPresent = fruitPresent; }
  public String getRemarks() { return remarks; }
  public void setRemarks(String remarks) { this.remarks = remarks; }
  public List<Object> getPhotos() { return photos; }
  public void setPhotos(List<Object> photos) { this.photos = photos == null ? new ArrayList<>() : photos; }
  public List<Object> getCustomFields() { return customFields; }
  public void setCustomFields(List<Object> customFields) { this.customFields = customFields == null ? new ArrayList<>() : customFields; }
  public Long getSurveyDate() { return surveyDate; }
  public void setSurveyDate(Long surveyDate) { this.surveyDate = surveyDate; }
  public String getSurveyor() { return surveyor; }
  public void setSurveyor(String surveyor) { this.surveyor = surveyor; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
  public String getUpdatedBy() { return updatedBy; }
  public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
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
