package com.gss.plantmap.repository;

import com.gss.plantmap.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {
  Optional<User> findByEmailIgnoreCase(String email);
  Optional<User> findByUsnIgnoreCase(String usn);
  boolean existsByEmailIgnoreCase(String email);
  boolean existsByUsnIgnoreCase(String usn);
}

