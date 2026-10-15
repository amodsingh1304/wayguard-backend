package com.wayguard.backend.dto;

import com.wayguard.backend.model.PlaceType;

public record MapPlaceResponse(
        Long id,
        String name,
        PlaceType type,
        Double latitude,
        Double longitude,
        String address,
        String postalCode,
        String phone
) {
}
