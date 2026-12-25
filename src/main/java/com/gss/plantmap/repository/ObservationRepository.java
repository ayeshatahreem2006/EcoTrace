package com.gss.plantmap.repository;

import com.gss.plantmap.model.Observation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ObservationRepository extends JpaRepository<Observation, String> {
  List<Observation> findByDeletedFalse();

  List<Observation> findByDeletedFalseAndCampusId(String campusId);

  List<Observation> findByDeletedFalseAndOwnerId(String ownerId);

  List<Observation> findByDeletedFalseAndOwnerIdAndCampusId(String ownerId, String campusId);

  @Query("SELECT o FROM Observation o WHERE o.deleted = false AND o.id IN :ids")
  List<Observation> findActiveByIds(@Param("ids") List<String> ids);

  @Query(value = """
      SELECT campus_id,
             COUNT(*),
             COALESCE(SUM(CASE WHEN count IS NOT NULL AND count > 0 THEN count ELSE 0 END), 0)
      FROM observations
      WHERE is_deleted = false AND campus_id IS NOT NULL
      GROUP BY campus_id
      """, nativeQuery = true)
  List<Object[]> aggregateActiveByCampus();

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Observation o SET o.ownerId = :ownerId WHERE o.campusId = :campusId AND o.deleted = false")
  int updateOwnerByCampusId(@Param("campusId") String campusId, @Param("ownerId") String ownerId);
}
