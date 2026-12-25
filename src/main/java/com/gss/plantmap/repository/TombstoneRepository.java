package com.gss.plantmap.repository;

import com.gss.plantmap.model.Tombstone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TombstoneRepository extends JpaRepository<Tombstone, String> {
  @Query("SELECT t.id FROM Tombstone t")
  List<String> findAllIds();
}
