package com.gss.plantmap.repository;

import com.gss.plantmap.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, String> {
  List<AuditLog> findByDeletedFalse();

  List<AuditLog> findByDeletedFalseAndCampusId(String campusId);

  List<AuditLog> findByDeletedFalseAndOwnerId(String ownerId);

  List<AuditLog> findByDeletedFalseAndOwnerIdAndCampusId(String ownerId, String campusId);

  @Query("SELECT a FROM AuditLog a WHERE a.deleted = false AND a.id IN :ids")
  List<AuditLog> findActiveByIds(@Param("ids") List<String> ids);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE AuditLog a SET a.ownerId = :ownerId WHERE a.campusId = :campusId AND a.deleted = false")
  int updateOwnerByCampusId(@Param("campusId") String campusId, @Param("ownerId") String ownerId);
}
