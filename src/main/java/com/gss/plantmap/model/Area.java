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
@Table(name = "areas")
public class Area {
  public static final Set<String> KNOWN_KEYS = Set.of(
      "id", "campusId", "name", "status", "ownerId", "updatedBy", "createdAt", "updatedAt"
  );

  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "campus_id", columnDefinition = "text")
  private String campusId;

  @Column(name = "name", columnDefinition = "text")
  private String name;

  @Column(name = "status", columnDefinition = "text")
  private String status = "not_started";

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

  public Area() {}

  public void applyMap(Map<String, Object> incoming, boolean isNew) {
    EntityMapCodec.MergeResult merged = EntityMapCodec.mergeMetadata(
        incoming, this.extraData, this.rawSourceMeta, KNOWN_KEYS, Set.of(), isNew);
    Map<String, Object> meta = merged.rawSourceMeta();

    if (incoming.containsKey("id") && incoming.get("id") != null) {
      this.id = String.valueOf(incoming.get("id"));
    }
    if (incoming.containsKey("campusId")) this.campusId = EntityMapCodec.asString(incoming.get("campusId"), "campusId", meta);
    if (incoming.containsKey("name")) this.name = EntityMapCodec.asString(incoming.get("name"), "name", meta);
    if (incoming.containsKey("status")) this.status = EntityMapCodec.asString(incoming.get("status"), "status", meta);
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
    typed.put("campusId", campusId);
    typed.put("name", name);
    typed.put("status", status);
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
  public String getCampusId() { return campusId; }
  public void setCampusId(String campusId) { this.campusId = campusId; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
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
