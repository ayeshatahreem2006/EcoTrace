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
@Table(name = "tombstones")
public class Tombstone {
  public static final Set<String> KNOWN_KEYS = Set.of(
      "id", "collectionName", "ownerId", "deletedBy", "deletedAt"
  );

  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "collection_name", columnDefinition = "text")
  private String collectionName;

  @Column(name = "owner_id", columnDefinition = "text")
  private String ownerId;

  @Column(name = "deleted_by", columnDefinition = "text")
  private String deletedBy;

  @Column(name = "deleted_at")
  private Long deletedAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "extra_data", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> extraData = new LinkedHashMap<>();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_source_meta", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> rawSourceMeta = new LinkedHashMap<>();

  public Tombstone() {}

  public void applyMap(Map<String, Object> incoming, boolean isNew) {
    EntityMapCodec.MergeResult merged = EntityMapCodec.mergeMetadata(
        incoming, this.extraData, this.rawSourceMeta, KNOWN_KEYS, Set.of(), isNew);
    Map<String, Object> meta = merged.rawSourceMeta();

    if (incoming.containsKey("id") && incoming.get("id") != null) {
      this.id = String.valueOf(incoming.get("id"));
    }
    if (incoming.containsKey("collectionName")) this.collectionName = EntityMapCodec.asString(incoming.get("collectionName"), "collectionName", meta);
    if (incoming.containsKey("ownerId")) this.ownerId = EntityMapCodec.asString(incoming.get("ownerId"), "ownerId", meta);
    if (incoming.containsKey("deletedBy")) this.deletedBy = EntityMapCodec.asString(incoming.get("deletedBy"), "deletedBy", meta);
    if (incoming.containsKey("deletedAt")) this.deletedAt = EntityMapCodec.asLong(incoming.get("deletedAt"), "deletedAt", meta);

    this.extraData = merged.extraData();
    this.rawSourceMeta = meta;
  }

  public Map<String, Object> toMap() {
    Map<String, Object> typed = new LinkedHashMap<>();
    typed.put("id", id);
    typed.put("collectionName", collectionName);
    typed.put("ownerId", ownerId);
    typed.put("deletedBy", deletedBy);
    typed.put("deletedAt", deletedAt);
    return EntityMapCodec.reconstruct(extraData, rawSourceMeta, typed);
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMongoId() { return mongoId; }
  public void setMongoId(String mongoId) { this.mongoId = mongoId; }
  public String getCollectionName() { return collectionName; }
  public void setCollectionName(String collectionName) { this.collectionName = collectionName; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
  public String getDeletedBy() { return deletedBy; }
  public void setDeletedBy(String deletedBy) { this.deletedBy = deletedBy; }
  public Long getDeletedAt() { return deletedAt; }
  public void setDeletedAt(Long deletedAt) { this.deletedAt = deletedAt; }
  public Map<String, Object> getExtraData() { return extraData; }
  public void setExtraData(Map<String, Object> extraData) { this.extraData = extraData == null ? new LinkedHashMap<>() : extraData; }
  public Map<String, Object> getRawSourceMeta() { return rawSourceMeta; }
  public void setRawSourceMeta(Map<String, Object> rawSourceMeta) { this.rawSourceMeta = rawSourceMeta == null ? new LinkedHashMap<>() : rawSourceMeta; }
}
