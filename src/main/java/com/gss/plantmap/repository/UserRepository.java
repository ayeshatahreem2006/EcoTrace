package com.gss.plantmap.repository;

import com.gss.plantmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {
  @Query("SELECT u FROM User u WHERE u.deleted = false AND LOWER(u.email) = LOWER(:email)")
  Optional<User> findByEmailIgnoreCase(@Param("email") String email);

  @Query("SELECT u FROM User u WHERE u.deleted = false AND LOWER(u.usn) = LOWER(:usn)")
  Optional<User> findByUsnIgnoreCase(@Param("usn") String usn);

  @Query("SELECT COUNT(u) > 0 FROM User u WHERE u.deleted = false AND LOWER(u.email) = LOWER(:email)")
  boolean existsByEmailIgnoreCase(@Param("email") String email);

  @Query("SELECT COUNT(u) > 0 FROM User u WHERE u.deleted = false AND LOWER(u.usn) = LOWER(:usn)")
  boolean existsByUsnIgnoreCase(@Param("usn") String usn);
}
