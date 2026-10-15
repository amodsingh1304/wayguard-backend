package com.wayguard.backend.dto;

import com.wayguard.backend.model.PlaceType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record NearestSearchRequest(
        @NotNull(message = "Latitude is required")
        @DecimalMin(value = "-90.0")
        @DecimalMax(value = "90.0")
        Double latitude,

        @NotNull(message = "Longitude is required")
        @DecimalMin(value = "-180.0")
        @DecimalMax(value = "180.0")
        Double longitude,

        PlaceType type,

        String pinCode,

        @Min(1)
        @Max(100)
        Integer radiusInKm,

        @Min(1)
        @Max(100)
        Integer limit
) {
    public NearestSearchRequest {
        if (radiusInKm == null) radiusInKm = 50;
        if (limit == null) limit = 100;
    }
}
