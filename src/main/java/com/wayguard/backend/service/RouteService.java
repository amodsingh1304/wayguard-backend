package com.wayguard.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Service
public class RouteService {

    private static final Logger log = LoggerFactory.getLogger(RouteService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RouteService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(20_000);
        this.restTemplate = new RestTemplate(factory);
    }

    public RouteResult getRoute(double fromLat, double fromLon, double toLat, double toLon, String profile) {
        String routeProfile = profile != null && !profile.isBlank() ? profile : "driving";
        try {
            URI uri = UriComponentsBuilder
                    .fromUriString("https://router.project-osrm.org/route/v1/" + routeProfile + "/")
                    .path(fromLon + "," + fromLat + ";" + toLon + "," + toLat)
                    .queryParam("overview", "full")
                    .queryParam("geometries", "geojson")
                    .queryParam("steps", "true")
                    .build()
                    .toUri();

            HttpHeaders headers = new HttpHeaders();
            headers.set("User-Agent", "WayGuardApp/1.0");
            HttpEntity<String> entity = new HttpEntity<>(headers);

            String response = restTemplate.exchange(uri, HttpMethod.GET, entity, String.class).getBody();
            JsonNode root = objectMapper.readTree(response);

            if (!root.has("routes") || root.get("routes").isEmpty()) {
                return null;
            }

            JsonNode route = root.get("routes").get(0);
            double distanceMeters = route.get("distance").asDouble();
            double durationSeconds = route.get("duration").asDouble();

            List<List<Double>> geometry = new ArrayList<>();
            JsonNode coordinates = route.get("geometry").get("coordinates");
            for (JsonNode coord : coordinates) {
                List<Double> point = new ArrayList<>();
                point.add(coord.get(0).asDouble());
                point.add(coord.get(1).asDouble());
                geometry.add(point);
            }

            List<String> instructions = new ArrayList<>();
            JsonNode legs = route.get("legs");
            if (legs != null && legs.isArray() && !legs.isEmpty()) {
                JsonNode steps = legs.get(0).get("steps");
                if (steps != null && steps.isArray()) {
                    for (JsonNode step : steps) {
                        String maneuver = step.get("maneuver").get("type").asText();
                        String modifier = step.get("maneuver").has("modifier")
                                ? step.get("maneuver").get("modifier").asText()
                                : "";
                        String name = step.has("name") ? step.get("name").asText() : "";
                        double stepDistance = step.get("distance").asDouble();
                        String text = formatInstruction(maneuver, modifier, name, stepDistance);
                        instructions.add(text);
                    }
                }
            }

            return new RouteResult(distanceMeters, durationSeconds, geometry, instructions);
        } catch (Exception e) {
            log.warn("Route fetching failed from {},{} to {},{}, profile {}: {}", fromLat, fromLon, toLat, toLon, profile, e.getMessage());
            return null;
        }
    }

    private String formatInstruction(String maneuver, String modifier, String roadName, double distanceMeters) {
        String road = roadName != null && !roadName.isBlank() ? " onto " + roadName : "";
        return String.format("%s %s%s (%.0f m)", maneuver, modifier, road, distanceMeters);
    }

    public record RouteResult(double distanceMeters, double durationSeconds,
                              List<List<Double>> geometry, List<String> instructions) {
        public double distanceKm() {
            return distanceMeters / 1000.0;
        }

        public double durationMinutes() {
            return durationSeconds / 60.0;
        }
    }
}
