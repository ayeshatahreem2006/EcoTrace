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
@Table(name = "audit_logs")
public class AuditLog {
  public static final Set<String> KNOWN_KEYS = Set.of(
      "id", "campusId", "action", "recordId", "details", "at", "surveyor", "ownerId", "updatedBy"
  );

  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "campus_id", columnDefinition = "text")
  private String campusId;

  @Column(name = "action", columnDefinition = "text")
  private String action;

  @Column(name = "record_id", columnDefinition = "text")
  private String recordId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "details", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> details = new LinkedHashMap<>();

  @Column(name = "at_time")
  private Long atTime;

  @Column(name = "surveyor", columnDefinition = "text")
  private String surveyor;

  @Column(name = "owner_id", columnDefinition = "text")
  private String ownerId;

  @Column(name = "updated_by", columnDefinition = "text")
  private String updatedBy;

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

  public AuditLog() {}

  public void applyMap(Map<String, Object> incoming, boolean isNew) {
    EntityMapCodec.MergeResult merged = EntityMapCodec.mergeMetadata(
        incoming, this.extraData, this.rawSourceMeta, KNOWN_KEYS, Set.of(), isNew);
    Map<String, Object> meta = merged.rawSourceMeta();

    if (incoming.containsKey("id") && incoming.get("id") != null) {
      this.id = String.valueOf(incoming.get("id"));
    }
    if (incoming.containsKey("campusId")) this.campusId = EntityMapCodec.asString(incoming.get("campusId"), "campusId", meta);
    if (incoming.containsKey("action")) this.action = EntityMapCodec.asString(incoming.get("action"), "action", meta);
    if (incoming.containsKey("recordId")) this.recordId = EntityMapCodec.asString(incoming.get("recordId"), "recordId", meta);
    if (incoming.containsKey("details")) this.details = EntityMapCodec.asObjectMap(incoming.get("details"), "details", meta);
    if (incoming.containsKey("at")) this.atTime = EntityMapCodec.asLong(incoming.get("at"), "at", meta);
    if (incoming.containsKey("surveyor")) this.surveyor = EntityMapCodec.asString(incoming.get("surveyor"), "surveyor", meta);
    if (incoming.containsKey("ownerId")) this.ownerId = EntityMapCodec.asString(incoming.get("ownerId"), "ownerId", meta);
    if (incoming.containsKey("updatedBy")) this.updatedBy = EntityMapCodec.asString(incoming.get("updatedBy"), "updatedBy", meta);

    this.extraData = merged.extraData();
    this.rawSourceMeta = meta;
  }

  public Map<String, Object> toMap() {
    Map<String, Object> typed = new LinkedHashMap<>();
    typed.put("id", id);
    typed.put("campusId", campusId);
    typed.put("action", action);
    typed.put("recordId", recordId);
    typed.put("details", details);
    typed.put("at", atTime);
    typed.put("surveyor", surveyor);
    typed.put("ownerId", ownerId);
    typed.put("updatedBy", updatedBy);
    return EntityMapCodec.reconstruct(extraData, rawSourceMeta, typed);
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMongoId() { return mongoId; }
  public void setMongoId(String mongoId) { this.mongoId = mongoId; }
  public String getCampusId() { return campusId; }
  public void setCampusId(String campusId) { this.campusId = campusId; }
  public String getAction() { return action; }
  public void setAction(String action) { this.action = action; }
  public String getRecordId() { return recordId; }
  public void setRecordId(String recordId) { this.recordId = recordId; }
  public Map<String, Object> getDetails() { return details; }
  public void setDetails(Map<String, Object> details) { this.details = details == null ? new LinkedHashMap<>() : details; }
  public Long getAtTime() { return atTime; }
  public void setAtTime(Long atTime) { this.atTime = atTime; }
  public String getSurveyor() { return surveyor; }
  public void setSurveyor(String surveyor) { this.surveyor = surveyor; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
  public String getUpdatedBy() { return updatedBy; }
  public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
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
