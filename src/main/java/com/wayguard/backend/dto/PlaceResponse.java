package com.wayguard.backend.dto;

import com.wayguard.backend.model.PlaceType;

import java.time.LocalDateTime;
import java.util.Map;

public record PlaceResponse(
        Long id,
        String name,
        PlaceType type,
        String categoryName,
        String address,
        String city,
        String state,
        String country,
        String postalCode,
        Double latitude,
        Double longitude,
        String phone,
        String email,
        String website,
        String description,
        Double rating,
        Integer reviewCount,
        Boolean openNow,
        String openingHours,
        Map<String, String> extraDetails,
        Double distanceInKm,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
