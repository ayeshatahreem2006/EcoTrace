package com.gss.plantmap.repository;

import com.gss.plantmap.model.Campus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CampusRepository extends JpaRepository<Campus, String> {
  List<Campus> findByDeletedFalse();

  List<Campus> findByDeletedFalseAndOwnerId(String ownerId);

  Optional<Campus> findByIdAndDeletedFalse(String id);

  boolean existsByIdAndDeletedFalse(String id);

  boolean existsByIdAndDeletedFalseAndOwnerId(String id, String ownerId);

  @Query("SELECT c FROM Campus c WHERE c.deleted = false AND (c.ownerId IS NULL OR c.ownerId = '')")
  List<Campus> findUnassignedActive();

  @Query("SELECT c FROM Campus c WHERE c.id = :id AND c.deleted = false AND (c.ownerId IS NULL OR c.ownerId = '')")
  Optional<Campus> findUnassignedActiveById(@Param("id") String id);

  @Query("SELECT c FROM Campus c WHERE c.deleted = false AND c.id IN :ids AND c.ownerId = :ownerId")
  List<Campus> findActiveOwnedByIds(@Param("ids") List<String> ids, @Param("ownerId") String ownerId);

  @Query("SELECT c FROM Campus c WHERE c.deleted = false AND c.id IN :ids")
  List<Campus> findActiveByIds(@Param("ids") List<String> ids);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Campus c SET c.ownerId = :ownerId WHERE c.id = :campusId AND c.deleted = false")
  int updateOwnerForActiveCampus(@Param("campusId") String campusId, @Param("ownerId") String ownerId);
}
