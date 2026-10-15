package com.wayguard.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OsmImportRequest(
        @NotEmpty(message = "At least one category type is required")
        List<String> types,

        @NotNull(message = "minLat is required")
        Double minLat,

        @NotNull(message = "maxLat is required")
        Double maxLat,

        @NotNull(message = "minLng is required")
        Double minLng,

        @NotNull(message = "maxLng is required")
        Double maxLng
) {
}
