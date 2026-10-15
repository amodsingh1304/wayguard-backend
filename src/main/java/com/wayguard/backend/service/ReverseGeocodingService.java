package com.wayguard.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ReverseGeocodingService {

    private static final Logger log = LoggerFactory.getLogger(ReverseGeocodingService.class);

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String findPinCode(double latitude, double longitude) {
        Map<String, String> details = reverseGeocode(latitude, longitude);
        return details.get("pinCode");
    }

    public Map<String, String> reverseGeocode(double latitude, double longitude) {
        Map<String, String> result = new LinkedHashMap<>();
        try {
            URI uri = UriComponentsBuilder
                    .fromUriString("https://nominatim.openstreetmap.org/reverse")
                    .queryParam("format", "json")
                    .queryParam("lat", latitude)
                    .queryParam("lon", longitude)
                    .queryParam("zoom", 18)
                    .queryParam("addressdetails", 1)
                    .build()
                    .toUri();

            HttpHeaders headers = new HttpHeaders();
            headers.set("User-Agent", "WayGuardApp/1.0");
            HttpEntity<String> entity = new HttpEntity<>(headers);

            String response = restTemplate.exchange(uri, HttpMethod.GET, entity, String.class).getBody();
            JsonNode root = objectMapper.readTree(response);
            JsonNode address = root.get("address");
            String displayName = root.has("display_name") ? root.get("display_name").asText() : null;

            if (address != null) {
                putIfPresent(result, "pinCode", address, "postcode");
                putIfPresent(result, "city", address, "city", "town", "village");
                putIfPresent(result, "state", address, "state", "state_district");
                putIfPresent(result, "country", address, "country");
                putIfPresent(result, "road", address, "road", "street");
                putIfPresent(result, "suburb", address, "suburb", "neighbourhood");
            }
            if (displayName != null && !displayName.isBlank()) {
                result.put("address", displayName);
            }
        } catch (Exception e) {
            log.warn("Reverse geocoding failed for {},{}: {}", latitude, longitude, e.getMessage());
        }
        return result;
    }

    private void putIfPresent(Map<String, String> result, String key, JsonNode address, String... sourceKeys) {
        for (String source : sourceKeys) {
            if (address.has(source) && !address.get(source).asText().isBlank()) {
                result.put(key, address.get(source).asText());
                return;
            }
        }
    }
}
