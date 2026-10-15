package com.wayguard.backend.dto;

import com.wayguard.backend.model.PlaceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record PlaceRequest(
        @NotBlank(message = "Name is required")
        String name,

        @NotNull(message = "Category type is required")
        PlaceType type,

        @NotBlank(message = "Address is required")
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
        String categoryIcon,
        String categoryDescription
) {
}
