package com.wayguard.backend.dto;

import java.util.Map;

public record LivePlaceResponse(
        long osmId,
        String name,
        String type,
        double latitude,
        double longitude,
        String address,
        String city,
        String state,
        String country,
        String postalCode,
        String phone,
        String website,
        String openingHours,
        Map<String, String> extraDetails
) {
}
