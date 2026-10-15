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
import java.nio.charset.StandardCharsets;

@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);
    private static final String NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search";
    private static final String USER_AGENT = "WayGuardApp/1.0";

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public double[] geocode(String address, String city, String state, String country, String postalCode) {
        String query = buildQuery(address, city, state, country, postalCode);
        return search(query);
    }

    public double[] searchByQuery(String queryText) {
        return search(queryText);
    }

    private double[] search(String query) {
        try {
            URI uri = UriComponentsBuilder
                    .fromUriString(NOMINATIM_SEARCH_URL)
                    .queryParam("q", query)
                    .queryParam("format", "json")
                    .queryParam("limit", 1)
                    .encode(StandardCharsets.UTF_8)
                    .build()
                    .toUri();

            String response = restTemplate.exchange(uri, HttpMethod.GET, entity(), String.class).getBody();
            JsonNode root = objectMapper.readTree(response);

            if (root.isArray() && !root.isEmpty()) {
                JsonNode first = root.get(0);
                return new double[]{first.get("lat").asDouble(), first.get("lon").asDouble()};
            }
        } catch (Exception e) {
            log.warn("Geocoding failed for query '{}': {}", query, e.getMessage());
        }
        return null;
    }

    private HttpEntity<String> entity() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", USER_AGENT);
        return new HttpEntity<>(headers);
    }

    private String buildQuery(String address, String city, String state, String country, String postalCode) {
        StringBuilder query = new StringBuilder();
        append(query, address);
        append(query, city);
        append(query, state);
        append(query, postalCode);
        append(query, country);
        return query.toString().replaceAll(", $", "");
    }

    private void append(StringBuilder query, String part) {
        if (part != null && !part.isBlank()) {
            query.append(part).append(", ");
        }
    }
}
