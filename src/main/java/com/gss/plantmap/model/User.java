package com.gss.plantmap.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "users")
public class User {
  @Id
  private String id;

  private String fullName;

  @Indexed(unique = true)
  private String email;

  @Indexed(unique = true)
  private String usn;

  private String passwordHash;

  private String role = "ROLE_STUDENT";

  private long createdAt;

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

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getFullName() {
    return fullName;
  }

  public void setFullName(String fullName) {
    this.fullName = fullName;
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getUsn() {
    return usn;
  }

  public void setUsn(String usn) {
    this.usn = usn;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public void setPasswordHash(String passwordHash) {
    this.passwordHash = passwordHash;
  }

  public String getRole() {
    return role;
  }

  public void setRole(String role) {
    this.role = role;
  }

  public long getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(long createdAt) {
    this.createdAt = createdAt;
  }
}

