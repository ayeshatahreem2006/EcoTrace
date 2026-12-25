package com.gss.plantmap.repository;

import com.gss.plantmap.model.Area;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AreaRepository extends JpaRepository<Area, String> {
  List<Area> findByDeletedFalse();

  List<Area> findByDeletedFalseAndCampusId(String campusId);

  List<Area> findByDeletedFalseAndOwnerId(String ownerId);

  List<Area> findByDeletedFalseAndOwnerIdAndCampusId(String ownerId, String campusId);

  @Query("SELECT a FROM Area a WHERE a.deleted = false AND a.id IN :ids")
  List<Area> findActiveByIds(@Param("ids") List<String> ids);

  @Query(value = "SELECT campus_id, COUNT(*) FROM areas WHERE is_deleted = false AND campus_id IS NOT NULL GROUP BY campus_id", nativeQuery = true)
  List<Object[]> countActiveByCampus();

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Area a SET a.ownerId = :ownerId WHERE a.campusId = :campusId AND a.deleted = false")
  int updateOwnerByCampusId(@Param("campusId") String campusId, @Param("ownerId") String ownerId);
}
