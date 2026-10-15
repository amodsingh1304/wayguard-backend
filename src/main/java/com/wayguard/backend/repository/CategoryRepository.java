package com.wayguard.backend.repository;

import com.wayguard.backend.model.Category;
import com.wayguard.backend.model.PlaceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByType(PlaceType type);
}
