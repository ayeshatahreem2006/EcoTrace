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
@Table(name = "plant_master")
public class PlantMaster {
  public static final Set<String> KNOWN_KEYS = Set.of(
      "id", "commonName", "scientificName", "family", "genus", "species",
      "plantType", "native", "localNames", "description", "ecology",
      "flowering", "fruiting", "uses"
  );

  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "common_name", columnDefinition = "text")
  private String commonName;

  @Column(name = "scientific_name", columnDefinition = "text")
  private String scientificName;

  @Column(name = "family", columnDefinition = "text")
  private String family;

  @Column(name = "genus", columnDefinition = "text")
  private String genus;

  @Column(name = "species", columnDefinition = "text")
  private String species;

  @Column(name = "plant_type", columnDefinition = "text")
  private String plantType;

  @Column(name = "native_status", columnDefinition = "text")
  private String nativeStatus;

  @Column(name = "local_names", columnDefinition = "text")
  private String localNames;

  @Column(name = "description", columnDefinition = "text")
  private String description;

  @Column(name = "ecology", columnDefinition = "text")
  private String ecology;

  @Column(name = "flowering", columnDefinition = "text")
  private String flowering;

  @Column(name = "fruiting", columnDefinition = "text")
  private String fruiting;

  @Column(name = "uses", columnDefinition = "text")
  private String uses;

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

  public PlantMaster() {}

  public void applyMap(Map<String, Object> incoming, boolean isNew) {
    EntityMapCodec.MergeResult merged = EntityMapCodec.mergeMetadata(
        incoming, this.extraData, this.rawSourceMeta, KNOWN_KEYS, Set.of(), isNew);
    Map<String, Object> meta = merged.rawSourceMeta();

    if (incoming.containsKey("id") && incoming.get("id") != null) {
      this.id = String.valueOf(incoming.get("id"));
    }
    if (incoming.containsKey("commonName")) this.commonName = EntityMapCodec.asString(incoming.get("commonName"), "commonName", meta);
    if (incoming.containsKey("scientificName")) this.scientificName = EntityMapCodec.asString(incoming.get("scientificName"), "scientificName", meta);
    if (incoming.containsKey("family")) this.family = EntityMapCodec.asString(incoming.get("family"), "family", meta);
    if (incoming.containsKey("genus")) this.genus = EntityMapCodec.asString(incoming.get("genus"), "genus", meta);
    if (incoming.containsKey("species")) this.species = EntityMapCodec.asString(incoming.get("species"), "species", meta);
    if (incoming.containsKey("plantType")) this.plantType = EntityMapCodec.asString(incoming.get("plantType"), "plantType", meta);
    if (incoming.containsKey("native")) this.nativeStatus = EntityMapCodec.asString(incoming.get("native"), "native", meta);
    if (incoming.containsKey("localNames")) this.localNames = EntityMapCodec.asString(incoming.get("localNames"), "localNames", meta);
    if (incoming.containsKey("description")) this.description = EntityMapCodec.asString(incoming.get("description"), "description", meta);
    if (incoming.containsKey("ecology")) this.ecology = EntityMapCodec.asString(incoming.get("ecology"), "ecology", meta);
    if (incoming.containsKey("flowering")) this.flowering = EntityMapCodec.asString(incoming.get("flowering"), "flowering", meta);
    if (incoming.containsKey("fruiting")) this.fruiting = EntityMapCodec.asString(incoming.get("fruiting"), "fruiting", meta);
    if (incoming.containsKey("uses")) this.uses = EntityMapCodec.asString(incoming.get("uses"), "uses", meta);

    this.extraData = merged.extraData();
    this.rawSourceMeta = meta;
  }

  public Map<String, Object> toMap() {
    Map<String, Object> typed = new LinkedHashMap<>();
    typed.put("id", id);
    typed.put("commonName", commonName);
    typed.put("scientificName", scientificName);
    typed.put("family", family);
    typed.put("genus", genus);
    typed.put("species", species);
    typed.put("plantType", plantType);
    typed.put("native", nativeStatus);
    typed.put("localNames", localNames);
    typed.put("description", description);
    typed.put("ecology", ecology);
    typed.put("flowering", flowering);
    typed.put("fruiting", fruiting);
    typed.put("uses", uses);
    return EntityMapCodec.reconstruct(extraData, rawSourceMeta, typed);
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMongoId() { return mongoId; }
  public void setMongoId(String mongoId) { this.mongoId = mongoId; }
  public String getCommonName() { return commonName; }
  public void setCommonName(String commonName) { this.commonName = commonName; }
  public String getScientificName() { return scientificName; }
  public void setScientificName(String scientificName) { this.scientificName = scientificName; }
  public String getFamily() { return family; }
  public void setFamily(String family) { this.family = family; }
  public String getGenus() { return genus; }
  public void setGenus(String genus) { this.genus = genus; }
  public String getSpecies() { return species; }
  public void setSpecies(String species) { this.species = species; }
  public String getPlantType() { return plantType; }
  public void setPlantType(String plantType) { this.plantType = plantType; }
  public String getNativeStatus() { return nativeStatus; }
  public void setNativeStatus(String nativeStatus) { this.nativeStatus = nativeStatus; }
  public String getLocalNames() { return localNames; }
  public void setLocalNames(String localNames) { this.localNames = localNames; }
  public String getDescription() { return description; }
  public void setDescription(String description) { this.description = description; }
  public String getEcology() { return ecology; }
  public void setEcology(String ecology) { this.ecology = ecology; }
  public String getFlowering() { return flowering; }
  public void setFlowering(String flowering) { this.flowering = flowering; }
  public String getFruiting() { return fruiting; }
  public void setFruiting(String fruiting) { this.fruiting = fruiting; }
  public String getUses() { return uses; }
  public void setUses(String uses) { this.uses = uses; }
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
