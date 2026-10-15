package com.wayguard.backend.dto;

import com.wayguard.backend.model.PlaceType;

public record CategoryResponse(
        Long id,
        String name,
        PlaceType type,
        String description,
        String icon
) {
}
