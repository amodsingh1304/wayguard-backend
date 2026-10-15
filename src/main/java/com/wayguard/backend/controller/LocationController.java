package com.wayguard.backend.controller;

import com.wayguard.backend.service.GeocodingService;
import com.wayguard.backend.service.ReverseGeocodingService;
import com.wayguard.backend.service.RouteService;
import com.wayguard.backend.service.ShortCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/location")
@CrossOrigin(origins = "*")
public class LocationController {

    private static final Logger log = LoggerFactory.getLogger(LocationController.class);

    private final GeocodingService geocodingService;
    private final ReverseGeocodingService reverseGeocodingService;
    private final RouteService routeService;
    private final ShortCodeService shortCodeService;

    public LocationController(GeocodingService geocodingService,
                              ReverseGeocodingService reverseGeocodingService,
                              RouteService routeService,
                              ShortCodeService shortCodeService) {
        this.geocodingService = geocodingService;
        this.reverseGeocodingService = reverseGeocodingService;
        this.routeService = routeService;
        this.shortCodeService = shortCodeService;
    }

    @GetMapping("/search")
    public ResponseEntity<?> searchLocation(@RequestParam String query) {
        double[] result = geocodingService.searchByQuery(query);
        if (result == null) {
            log.info("Location search for '{}' returned no results", query);
            return ResponseEntity.badRequest().body(Map.of("error", "Location not found"));
        }
        log.info("Location search '{}' resolved to {},{}", query, result[0], result[1]);
        Map<String, Double> response = new HashMap<>();
        response.put("latitude", result[0]);
        response.put("longitude", result[1]);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/reverse")
    public ResponseEntity<Map<String, String>> reverseGeocode(
            @RequestParam double latitude,
            @RequestParam double longitude) {
        Map<String, String> details = reverseGeocodingService.reverseGeocode(latitude, longitude);
        log.info("Reverse geocode {},{} -> {}", latitude, longitude, details);
        if (!details.containsKey("pinCode")) {
            details.put("pinCode", "Not found");
        }
        return ResponseEntity.ok(details);
    }

    @GetMapping("/shortcode")
    public ResponseEntity<Map<String, String>> getShortCode(
            @RequestParam double latitude,
            @RequestParam double longitude) {
        ShortCodeService.ShortCodeResult result = shortCodeService.getShortCode(latitude, longitude);
        log.info("Short code for {},{} -> {} {}", latitude, longitude, result.code(), result.locality());
        Map<String, String> response = new HashMap<>();
        response.put("plusCode", result.code());
        if (result.locality() != null) {
            response.put("locality", result.locality());
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/route")
    public ResponseEntity<?> getRoute(
            @RequestParam double fromLat,
            @RequestParam double fromLon,
            @RequestParam double toLat,
            @RequestParam double toLon,
            @RequestParam(required = false, defaultValue = "driving") String profile) {
        RouteService.RouteResult result = routeService.getRoute(fromLat, fromLon, toLat, toLon, profile);

        if (result == null) {
            log.warn("No route found from {},{} to {},{}", fromLat, fromLon, toLat, toLon);
            return ResponseEntity.badRequest().body(Map.of("error", "Could not find a route"));
        }

        log.info("Route {},{} -> {},{} = {} km", fromLat, fromLon, toLat, toLon, result.distanceKm());

        Map<String, Object> response = new HashMap<>();
        response.put("distanceKm", result.distanceKm());
        response.put("durationMinutes", result.durationMinutes());
        response.put("geometry", result.geometry());
        response.put("instructions", result.instructions());
        return ResponseEntity.ok(response);
    }
}
