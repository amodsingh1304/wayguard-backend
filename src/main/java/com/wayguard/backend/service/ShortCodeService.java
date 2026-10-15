package com.wayguard.backend.service;

import com.google.openlocationcode.OpenLocationCode;
import com.wayguard.backend.util.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ShortCodeService {

    private final ReverseGeocodingService reverseGeocodingService;
    private final GeocodingService geocodingService;

    public ShortCodeService(ReverseGeocodingService reverseGeocodingService, GeocodingService geocodingService) {
        this.reverseGeocodingService = reverseGeocodingService;
        this.geocodingService = geocodingService;
    }

    public ShortCodeResult getShortCode(double latitude, double longitude) {
        String fullCode = OpenLocationCode.encode(latitude, longitude, 10);

        Map<String, String> address = reverseGeocodingService.reverseGeocode(latitude, longitude);
        String locality = pickLocality(address);

        if (locality == null || locality.isBlank()) {
            return new ShortCodeResult(fullCode, null);
        }

        double[] center = geocodingService.searchByQuery(locality);
        if (center == null) {
            return new ShortCodeResult(fullCode, StringUtils.capitalizeWords(locality));
        }

        try {
            String shortCode = new OpenLocationCode(fullCode).shorten(center[0], center[1]).getCode();
            return new ShortCodeResult(shortCode, StringUtils.capitalizeWords(locality));
        } catch (Exception e) {
            return new ShortCodeResult(fullCode, StringUtils.capitalizeWords(locality));
        }
    }

    private String pickLocality(Map<String, String> address) {
        if (address == null) return null;
        for (String key : new String[]{"city", "suburb", "state", "country"}) {
            if (address.containsKey(key) && !address.get(key).isBlank()) {
                return address.get(key);
            }
        }
        return null;
    }

    public record ShortCodeResult(String code, String locality) {
    }
}
