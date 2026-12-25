package com.gss.plantmap.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

public class UserPrincipal implements UserDetails {
  private final String id;
  private final String fullName;
  private final String email;
  private final String usn;
  private final String role;
  private final String password;

  public UserPrincipal(String id, String fullName, String email, String usn, String role, String password) {
    this.id = id;
    this.fullName = fullName;
    this.email = email;
    this.usn = usn;
    this.role = role == null ? "ROLE_STUDENT" : (role.startsWith("ROLE_") ? role : "ROLE_" + role);
    this.password = password == null ? "" : password;
  }

  public String getId() {
    return id;
  }

  public String getFullName() {
    return fullName;
  }

  public String getEmail() {
    return email;
  }

  public String getUsn() {
    return usn;
  }

  public String getRole() {
    return role;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return Collections.singletonList(new SimpleGrantedAuthority(role));
  }

  @Override
  public String getPassword() {
    return password;
  }

  @Override
  public String getUsername() {
    return email != null && !email.isBlank() ? email : (usn != null ? usn : id);
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  @Override
  public boolean isEnabled() {
    return true;
  }
}

