package com.gss.plantmap.repository;

import com.gss.plantmap.model.PlantMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PlantMasterRepository extends JpaRepository<PlantMaster, String> {
  List<PlantMaster> findByDeletedFalse();

  @Query("SELECT p FROM PlantMaster p WHERE p.deleted = false AND p.id IN :ids")
  List<PlantMaster> findActiveByIds(@Param("ids") List<String> ids);
}
