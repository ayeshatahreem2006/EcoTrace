package com.gss.plantmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "users")
public class User {
  @Id
  @Column(name = "id", nullable = false, columnDefinition = "text")
  private String id;

  @Column(name = "mongo_id", columnDefinition = "text")
  private String mongoId;

  @Column(name = "full_name", nullable = false, columnDefinition = "text")
  private String fullName;

  @Column(name = "email", nullable = false, columnDefinition = "text")
  private String email;

  @Column(name = "usn", nullable = false, columnDefinition = "text")
  private String usn;

  @Column(name = "password_hash", nullable = false, columnDefinition = "text")
  private String passwordHash;

  @Column(name = "role", nullable = false, columnDefinition = "text")
  private String role = "ROLE_STUDENT";

  @Column(name = "created_at")
  private Long createdAt;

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

  public User() {}

  public User(String id, String fullName, String email, String usn, String passwordHash, String role, long createdAt) {
    this.id = id;
    this.fullName = fullName;
    this.email = email;
    this.usn = usn;
    this.passwordHash = passwordHash;
    this.role = role == null ? "ROLE_STUDENT" : role;
    this.createdAt = createdAt;
  }

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMongoId() { return mongoId; }
  public void setMongoId(String mongoId) { this.mongoId = mongoId; }
  public String getFullName() { return fullName; }
  public void setFullName(String fullName) { this.fullName = fullName; }
  public String getEmail() { return email; }
  public void setEmail(String email) { this.email = email; }
  public String getUsn() { return usn; }
  public void setUsn(String usn) { this.usn = usn; }
  public String getPasswordHash() { return passwordHash; }
  public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
  public String getRole() { return role; }
  public void setRole(String role) { this.role = role; }
  public long getCreatedAt() { return createdAt == null ? 0L : createdAt; }
  public Long getCreatedAtBoxed() { return createdAt; }
  public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
  public void setCreatedAtBoxed(Long createdAt) { this.createdAt = createdAt; }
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
