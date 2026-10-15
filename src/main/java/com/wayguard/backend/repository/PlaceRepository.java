package com.wayguard.backend.repository;

import com.wayguard.backend.model.Place;
import com.wayguard.backend.model.PlaceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlaceRepository extends JpaRepository<Place, Long> {

    List<Place> findByCategoryType(PlaceType type);

    Page<Place> findByCategoryType(PlaceType type, Pageable pageable);

    Page<Place> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    Page<Place> findByCategoryTypeAndNameContainingIgnoreCase(PlaceType type, String keyword, Pageable pageable);

    Page<Place> findByPostalCodeIgnoreCase(String postalCode, Pageable pageable);

    Page<Place> findByCategoryTypeAndPostalCodeIgnoreCase(PlaceType type, String postalCode, Pageable pageable);

    List<Place> findByOwnerId(Long ownerId);

    boolean existsByLatitudeAndLongitude(double latitude, double longitude);

    @Query("""
            SELECT p FROM Place p
            WHERE (LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.address) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.city) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.state) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.postalCode) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:type IS NULL OR p.category.type = :type)
            """)
    Page<Place> findByKeyword(@Param("keyword") String keyword, @Param("type") PlaceType type, Pageable pageable);

    @Query("""
            SELECT p FROM Place p
            WHERE p.latitude IS NOT NULL AND p.longitude IS NOT NULL
              AND p.latitude BETWEEN :minLat AND :maxLat
              AND p.longitude BETWEEN :minLng AND :maxLng
              AND (:type IS NULL OR p.category.type = :type)
            """)
    List<Place> findInBounds(
            @Param("minLat") double minLat,
            @Param("maxLat") double maxLat,
            @Param("minLng") double minLng,
            @Param("maxLng") double maxLng,
            @Param("type") PlaceType type);
}
