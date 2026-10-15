package com.wayguard.backend.controller;

import com.wayguard.backend.dto.LivePlaceResponse;
import com.wayguard.backend.dto.MapPlaceResponse;
import com.wayguard.backend.dto.NearestSearchRequest;
import com.wayguard.backend.dto.PlaceRequest;
import com.wayguard.backend.dto.PlaceResponse;
import com.wayguard.backend.model.PlaceType;
import com.wayguard.backend.model.User;
import com.wayguard.backend.service.OsmImportService;
import com.wayguard.backend.service.PlaceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/places")
@CrossOrigin(origins = "*")
public class PlaceController {

    private static final Logger log = LoggerFactory.getLogger(PlaceController.class);

    private final PlaceService placeService;
    private final OsmImportService osmImportService;

    public PlaceController(PlaceService placeService, OsmImportService osmImportService) {
        this.placeService = placeService;
        this.osmImportService = osmImportService;
    }

    @PostMapping
    public ResponseEntity<PlaceResponse> createPlace(@Valid @RequestBody PlaceRequest request,
                                                     HttpServletRequest httpRequest) {
        User currentUser = (User) httpRequest.getAttribute("currentUser");
        PlaceResponse created = placeService.createPlace(request, currentUser);
        log.info("Place '{}' (id={}) created by {}", created.name(), created.id(), currentUser.getEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> countPlaces() {
        return ResponseEntity.ok(Map.of("count", placeService.countPlaces()));
    }

    @PostMapping("/auto-import")
    public ResponseEntity<Map<String, Integer>> autoImport(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(defaultValue = "5") double radiusKm,
            HttpServletRequest httpRequest) {
        User currentUser = (User) httpRequest.getAttribute("currentUser");
        double centerLat = lat != null ? lat : 28.6139;
        double centerLng = lng != null ? lng : 77.209;
        double deltaLat = radiusKm / 111.0;
        double deltaLng = radiusKm / (111.0 * Math.cos(Math.toRadians(centerLat)));

        List<String> allTypes = Arrays.stream(PlaceType.values())
                .filter(t -> t != PlaceType.OTHER)
                .map(Enum::name)
                .toList();

        int imported = osmImportService.importPlaces(
                allTypes,
                centerLat - deltaLat,
                centerLat + deltaLat,
                centerLng - deltaLng,
                centerLng + deltaLng,
                currentUser);
        log.info("User {} auto-imported {} places from OSM", currentUser.getEmail(), imported);
        return ResponseEntity.ok(Map.of("imported", imported));
    }

    @GetMapping("/map")
    public ResponseEntity<List<MapPlaceResponse>> findForMap(
            @RequestParam double minLat,
            @RequestParam double maxLat,
            @RequestParam double minLng,
            @RequestParam double maxLng,
            @RequestParam(required = false) String type) {
        log.info("Map places requested for bounds {},{} to {},{} with type {}", minLat, minLng, maxLat, maxLng, type);
        return ResponseEntity.ok(placeService.findForMap(minLat, maxLat, minLng, maxLng, type));
    }

    @GetMapping("/live")
    public ResponseEntity<List<LivePlaceResponse>> findLivePlaces(
            @RequestParam double minLat,
            @RequestParam double maxLat,
            @RequestParam double minLng,
            @RequestParam double maxLng,
            @RequestParam(required = false) String type) {
        log.info("Live OSM data requested for bounds {},{} to {},{} with type {}", minLat, minLng, maxLat, maxLng, type);
        List<String> requestedTypes = type != null && !type.isBlank()
                ? List.of(type.toUpperCase())
                : Arrays.stream(PlaceType.values()).filter(t -> t != PlaceType.OTHER).map(Enum::name).toList();
        return ResponseEntity.ok(osmImportService.findLivePlaces(requestedTypes, minLat, maxLat, minLng, maxLng));
    }

    @PostMapping("/import-bounds")
    public ResponseEntity<Map<String, Integer>> importBounds(
            @RequestParam double minLat,
            @RequestParam double maxLat,
            @RequestParam double minLng,
            @RequestParam double maxLng,
            @RequestParam(required = false) String type,
            HttpServletRequest httpRequest) {
        User currentUser = (User) httpRequest.getAttribute("currentUser");
        List<String> requestedTypes = type != null && !type.isBlank()
                ? List.of(type.toUpperCase())
                : Arrays.stream(PlaceType.values()).filter(t -> t != PlaceType.OTHER).map(Enum::name).toList();
        int imported = osmImportService.importPlaces(requestedTypes, minLat, maxLat, minLng, maxLng, currentUser);
        log.info("User {} imported {} places from OSM bounds", currentUser.getEmail(), imported);
        return ResponseEntity.ok(Map.of("imported", imported));
    }

    @PostMapping("/nearest")
    public ResponseEntity<List<PlaceResponse>> findNearest(@Valid @RequestBody NearestSearchRequest request) {
        List<PlaceResponse> results = placeService.searchNearest(request);
        log.info("Nearest search type={} pinCode={} at {},{} -> {} results",
                request.type(), request.pinCode(), request.latitude(), request.longitude(), results.size());
        return ResponseEntity.ok(results);
    }

    @GetMapping("/search")
    public ResponseEntity<Page<PlaceResponse>> searchPlaces(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String pinCode,
            @RequestParam(required = false) String type,
            Pageable pageable) {
        return ResponseEntity.ok(placeService.searchPlaces(keyword, pinCode, type, pageable));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<List<PlaceResponse>> findByType(@PathVariable String type) {
        return ResponseEntity.ok(placeService.findByType(type));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<PlaceResponse>> findMyPlaces(HttpServletRequest httpRequest) {
        User currentUser = (User) httpRequest.getAttribute("currentUser");
        List<PlaceResponse> myPlaces = placeService.findMyPlaces(currentUser);
        log.info("User {} listed their places: {} found", currentUser.getEmail(), myPlaces.size());
        return ResponseEntity.ok(myPlaces);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlaceResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(placeService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PlaceResponse> updatePlace(@PathVariable Long id,
                                                     @Valid @RequestBody PlaceRequest request,
                                                     HttpServletRequest httpRequest) {
        User currentUser = (User) httpRequest.getAttribute("currentUser");
        PlaceResponse updated = placeService.updatePlace(id, request, currentUser);
        log.info("Place id={} updated by {}", id, currentUser.getEmail());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePlace(@PathVariable Long id, HttpServletRequest httpRequest) {
        User currentUser = (User) httpRequest.getAttribute("currentUser");
        placeService.deletePlace(id, currentUser);
        log.info("Place id={} deleted by {}", id, currentUser.getEmail());
        return ResponseEntity.noContent().build();
    }
}
