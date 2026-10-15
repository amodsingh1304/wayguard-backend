package com.wayguard.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wayguard.backend.dto.LivePlaceResponse;
import com.wayguard.backend.exception.ExternalServiceException;
import com.wayguard.backend.model.Category;
import com.wayguard.backend.model.Place;
import com.wayguard.backend.model.PlaceType;
import com.wayguard.backend.model.User;
import com.wayguard.backend.repository.CategoryRepository;
import com.wayguard.backend.repository.PlaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OsmImportService {

    private static final Logger log = LoggerFactory.getLogger(OsmImportService.class);
    private static final List<String> OVERPASS_URLS = List.of(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.nchc.org.tw/api/interpreter"
    );

    private static final long CACHE_TTL_MS = 3 * 60 * 1000;
    private final Map<String, CacheEntry> liveCache = new ConcurrentHashMap<>();

    private record CacheEntry(List<LivePlaceResponse> places, long createdAt) {
    }

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PlaceRepository placeRepository;
    private final CategoryRepository categoryRepository;

    public OsmImportService(PlaceRepository placeRepository, CategoryRepository categoryRepository) {
        this.placeRepository = placeRepository;
        this.categoryRepository = categoryRepository;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(15_000);
        factory.setReadTimeout(45_000);
        this.restTemplate = new RestTemplate(factory);
    }

    public int importPlaces(List<String> requestedTypes, double minLat, double maxLat, double minLng, double maxLng, User owner) {
        List<LivePlaceResponse> live = findLivePlaces(requestedTypes, minLat, maxLat, minLng, maxLng);
        int imported = 0;
        for (LivePlaceResponse r : live) {
            if (placeRepository.existsByLatitudeAndLongitude(r.latitude(), r.longitude())) {
                continue;
            }
            PlaceType type = PlaceType.valueOf(r.type());
            Category category = categoryRepository.findByType(type)
                    .orElseGet(() -> createCategory(type));

            Place place = new Place();
            place.setName(r.name());
            place.setCategory(category);
            place.setLatitude(r.latitude());
            place.setLongitude(r.longitude());
            place.setAddress(r.address());
            place.setCity(r.city());
            place.setState(r.state());
            place.setCountry(r.country());
            place.setPostalCode(r.postalCode());
            place.setPhone(r.phone());
            place.setWebsite(r.website());
            place.setOpeningHours(r.openingHours());
            place.setExtraDetails(r.extraDetails());
            place.setDescription("Imported from OpenStreetMap");
            place.setOwner(owner);

            placeRepository.save(place);
            imported++;
        }
        log.info("OSM import complete: {} places imported", imported);
        return imported;
    }

    public List<LivePlaceResponse> findLivePlaces(List<String> requestedTypes, double minLat, double maxLat, double minLng, double maxLng) {
        minLat = Math.max(-90, Math.min(90, minLat));
        maxLat = Math.max(-90, Math.min(90, maxLat));
        minLng = Math.max(-180, Math.min(180, minLng));
        maxLng = Math.max(-180, Math.min(180, maxLng));
        String key = String.join("|", requestedTypes) + "|" + round(minLat) + "," + round(maxLat) + "," + round(minLng) + "," + round(maxLng);
        CacheEntry cached = liveCache.get(key);
        if (cached != null && System.currentTimeMillis() - cached.createdAt() < CACHE_TTL_MS) {
            log.info("OSM live cache hit: {} places", cached.places().size());
            return cached.places();
        }

        String query = buildOverpassQuery(requestedTypes, minLat, maxLat, minLng, maxLng);
        log.info("Fetching live OSM data for types {} in bounds {},{} to {},{}", requestedTypes, minLat, minLng, maxLat, maxLng);

        JsonNode elements = fetchElementsWithFallback(query);

        List<LivePlaceResponse> result = new ArrayList<>();
        if (elements == null || !elements.isArray()) {
            return result;
        }

        try {
            for (JsonNode element : elements) {
                String elementType = element.get("type").asText();
                JsonNode tags = element.get("tags");
                if (tags == null || (!"node".equals(elementType) && !"way".equals(elementType) && !"relation".equals(elementType))) {
                    continue;
                }

                String name = extractName(tags);
                if (name == null || name.isBlank()) {
                    continue;
                }

                Optional<PlaceType> type = resolveType(tags);
                if (type.isEmpty()) {
                    continue;
                }

                double lat;
                double lon;
                if ("node".equals(elementType)) {
                    lat = element.get("lat").asDouble();
                    lon = element.get("lon").asDouble();
                } else {
                    JsonNode center = element.get("center");
                    if (center == null) {
                        continue;
                    }
                    lat = center.get("lat").asDouble();
                    lon = center.get("lon").asDouble();
                }

                result.add(new LivePlaceResponse(
                        element.get("id").asLong(),
                        name,
                        type.get().name(),
                        lat,
                        lon,
                        buildAddress(tags),
                        getTag(tags, "addr:city"),
                        getTag(tags, "addr:state"),
                        getTag(tags, "addr:country"),
                        getTag(tags, "addr:postcode"),
                        getTag(tags, "phone"),
                        getTag(tags, "website"),
                        getTag(tags, "opening_hours"),
                        extractExtraDetails(tags)
                ));
            }

            log.info("OSM live data fetched: {} places", result.size());
            if (liveCache.size() > 50) {
                liveCache.entrySet().removeIf(e -> System.currentTimeMillis() - e.getValue().createdAt() > CACHE_TTL_MS);
            }
            liveCache.put(key, new CacheEntry(result, System.currentTimeMillis()));
            return result;
        } catch (Exception e) {
            log.error("OSM parse failed: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to parse live places from OpenStreetMap: " + e.getMessage());
        }
    }

    private double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private JsonNode fetchElementsWithFallback(String query) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        headers.set("User-Agent", "WayGuardApp/1.0");
        HttpEntity<String> entity = new HttpEntity<>(query, headers);

        for (String url : OVERPASS_URLS) {
            try {
                log.info("Querying Overpass endpoint: {}", url);
                String response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class).getBody();
                JsonNode root = objectMapper.readTree(response);
                return root.get("elements");
            } catch (Exception e) {
                log.warn("Overpass endpoint {} failed: {}", url, e.getMessage());
            }
        }
        throw new ExternalServiceException("OpenStreetMap is busy or unreachable. Please wait a moment and try again.");
    }

    private static final int ALL_TYPES_COUNT = 13;

    private String buildOverpassQuery(List<String> requestedTypes, double minLat, double maxLat, double minLng, double maxLng) {
        String bbox = minLat + "," + minLng + "," + maxLat + "," + maxLng;
        StringBuilder sb = new StringBuilder();
        sb.append("[out:json][timeout:30];\n(\n");

        if (requestedTypes.size() >= ALL_TYPES_COUNT) {
            sb.append("  nwr[\"amenity\"~\"^(hospital|clinic|doctors|dentist|veterinary|pharmacy|school|kindergarten|college|university|language_school|restaurant|fast_food|cafe|pub|bar|food_court|hotel|motel|hostel|bank|bureau_de_change|atm|fuel|charging_station|gym|fitness_centre|car_repair|car_wash)$\"](").append(bbox).append(");\n");
            sb.append("  nwr[\"healthcare\"~\"^(hospital|clinic|doctors|dentist|pharmacy)$\"](").append(bbox).append(");\n");
            sb.append("  nwr[\"tourism\"~\"^(hotel|guest_house|hostel|motel)$\"](").append(bbox).append(");\n");
            sb.append("  nwr[\"leisure\"~\"^(fitness_centre|sports_centre|gym)$\"](").append(bbox).append(");\n");
            sb.append("  nwr[\"shop\"](").append(bbox).append(");\n");
        } else {
            for (String typeName : requestedTypes) {
                PlaceType type = PlaceType.valueOf(typeName.toUpperCase());
                for (String clause : osmFiltersFor(type)) {
                    sb.append("  ").append(clause).append("(").append(bbox).append(");\n");
                }
            }
        }

        sb.append(");\nout center;\n");
        return sb.toString();
    }

    private List<String> osmFiltersFor(PlaceType type) {
        return switch (type) {
            case SHOP -> List.of("nwr[\"shop\"]");
            case HOSPITAL -> List.of("nwr[\"amenity\"~\"^(hospital)$\"]", "nwr[\"healthcare\"~\"^(hospital)$\"]");
            case CLINIC -> List.of("nwr[\"amenity\"~\"^(clinic|doctors|dentist|veterinary)$\"]", "nwr[\"healthcare\"~\"^(clinic|doctors|dentist)$\"]");
            case GYM -> List.of("nwr[\"amenity\"~\"^(gym|fitness_centre)$\"]", "nwr[\"leisure\"~\"^(fitness_centre|sports_centre|gym)$\"]");
            case MECHANIC -> List.of("nwr[\"shop\"~\"^(car_repair)$\"]", "nwr[\"amenity\"~\"^(car_repair|car_wash)$\"]");
            case SCHOOL -> List.of("nwr[\"amenity\"~\"^(school|kindergarten)$\"]");
            case COLLEGE -> List.of("nwr[\"amenity\"~\"^(college|university|language_school)$\"]");
            case RESTAURANT -> List.of("nwr[\"amenity\"~\"^(restaurant|fast_food|cafe|pub|bar|food_court)$\"]");
            case HOTEL -> List.of("nwr[\"tourism\"~\"^(hotel|guest_house|hostel|motel)$\"]", "nwr[\"amenity\"~\"^(hotel|motel|hostel)$\"]");
            case PHARMACY -> List.of("nwr[\"amenity\"~\"^(pharmacy)$\"]", "nwr[\"healthcare\"~\"^(pharmacy)$\"]");
            case ATM -> List.of("nwr[\"amenity\"~\"^(atm)$\"]");
            case BANK -> List.of("nwr[\"amenity\"~\"^(bank|bureau_de_change)$\"]");
            case PETROL_PUMP -> List.of("nwr[\"amenity\"~\"^(fuel|charging_station)$\"]");
            case OTHER -> List.of();
        };
    }

    private Optional<PlaceType> resolveType(JsonNode tags) {
        if (tags.has("amenity")) {
            String amenity = tags.get("amenity").asText().toLowerCase();
            switch (amenity) {
                case "hospital": return Optional.of(PlaceType.HOSPITAL);
                case "doctors":
                case "clinic":
                case "dentist":
                case "veterinary": return Optional.of(PlaceType.CLINIC);
                case "pharmacy": return Optional.of(PlaceType.PHARMACY);
                case "school":
                case "kindergarten": return Optional.of(PlaceType.SCHOOL);
                case "college":
                case "university":
                case "language_school": return Optional.of(PlaceType.COLLEGE);
                case "restaurant":
                case "fast_food":
                case "cafe":
                case "pub":
                case "bar":
                case "food_court": return Optional.of(PlaceType.RESTAURANT);
                case "hotel":
                case "motel":
                case "hostel": return Optional.of(PlaceType.HOTEL);
                case "bank":
                case "bureau_de_change": return Optional.of(PlaceType.BANK);
                case "atm": return Optional.of(PlaceType.ATM);
                case "fuel":
                case "charging_station": return Optional.of(PlaceType.PETROL_PUMP);
                case "gym":
                case "fitness_centre": return Optional.of(PlaceType.GYM);
                case "car_repair":
                case "car_wash": return Optional.of(PlaceType.MECHANIC);
            }
        }
        if (tags.has("healthcare")) {
            String healthcare = tags.get("healthcare").asText().toLowerCase();
            switch (healthcare) {
                case "hospital": return Optional.of(PlaceType.HOSPITAL);
                case "clinic":
                case "doctors":
                case "dentist": return Optional.of(PlaceType.CLINIC);
                case "pharmacy": return Optional.of(PlaceType.PHARMACY);
            }
        }
        if (tags.has("shop")) {
            String shop = tags.get("shop").asText().toLowerCase();
            if (shop.equals("car_repair")) {
                return Optional.of(PlaceType.MECHANIC);
            }
            return Optional.of(PlaceType.SHOP);
        }
        if (tags.has("tourism")) {
            String tourism = tags.get("tourism").asText().toLowerCase();
            if (tourism.equals("hotel") || tourism.equals("guest_house") || tourism.equals("hostel") || tourism.equals("motel")) {
                return Optional.of(PlaceType.HOTEL);
            }
        }
        if (tags.has("leisure")) {
            String leisure = tags.get("leisure").asText().toLowerCase();
            if (leisure.equals("fitness_centre") || leisure.equals("sports_centre") || leisure.equals("gym")) {
                return Optional.of(PlaceType.GYM);
            }
        }
        return Optional.empty();
    }

    private String buildAddress(JsonNode tags) {
        List<String> parts = new ArrayList<>();
        addIfPresent(parts, tags, "addr:housenumber");
        addIfPresent(parts, tags, "addr:street");
        addIfPresent(parts, tags, "addr:suburb");
        addIfPresent(parts, tags, "addr:city");
        return String.join(", ", parts);
    }

    private void addIfPresent(List<String> parts, JsonNode tags, String key) {
        if (tags.has(key) && !tags.get(key).asText().isBlank()) {
            parts.add(tags.get(key).asText());
        }
    }

    private String getTag(JsonNode tags, String key) {
        return tags.has(key) ? tags.get(key).asText() : null;
    }

    private String extractName(JsonNode tags) {
        for (String key : List.of("name", "operator", "brand", "addr:housename")) {
            if (tags.has(key) && !tags.get(key).asText().isBlank()) {
                return tags.get(key).asText();
            }
        }
        for (String key : List.of("shop", "amenity", "tourism", "leisure", "healthcare")) {
            if (tags.has(key) && !tags.get(key).asText().isBlank()) {
                return capitalize(tags.get(key).asText());
            }
        }
        return null;
    }

    private String capitalize(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String[] words = text.split("[ _]+");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (!word.isBlank()) {
                sb.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1).toLowerCase())
                        .append(" ");
            }
        }
        return sb.toString().trim();
    }

    private Map<String, String> extractExtraDetails(JsonNode tags) {
        Map<String, String> details = new HashMap<>();
        for (String key : List.of("cuisine", "operator", "brand", "capacity", "drive_through", "wheelchair")) {
            if (tags.has(key)) {
                details.put(key, tags.get(key).asText());
            }
        }
        return details;
    }

    private Category createCategory(PlaceType type) {
        Category category = new Category();
        category.setType(type);
        category.setName(type.name());
        return categoryRepository.save(category);
    }
}
