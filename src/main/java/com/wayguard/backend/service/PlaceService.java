package com.wayguard.backend.service;

import com.wayguard.backend.dto.MapPlaceResponse;
import com.wayguard.backend.dto.NearestSearchRequest;
import com.wayguard.backend.dto.PlaceRequest;
import com.wayguard.backend.dto.PlaceResponse;
import com.wayguard.backend.exception.ForbiddenException;
import com.wayguard.backend.exception.ResourceNotFoundException;
import com.wayguard.backend.model.Category;
import com.wayguard.backend.model.Place;
import com.wayguard.backend.model.PlaceType;
import com.wayguard.backend.model.User;
import com.wayguard.backend.repository.CategoryRepository;
import com.wayguard.backend.repository.PlaceRepository;
import com.wayguard.backend.util.GeoUtils;
import com.wayguard.backend.util.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class PlaceService {

    private final PlaceRepository placeRepository;
    private final CategoryRepository categoryRepository;
    private final GeocodingService geocodingService;

    public PlaceService(PlaceRepository placeRepository, CategoryRepository categoryRepository, GeocodingService geocodingService) {
        this.placeRepository = placeRepository;
        this.categoryRepository = categoryRepository;
        this.geocodingService = geocodingService;
    }

    public PlaceResponse createPlace(PlaceRequest request, User owner) {
        Category category = categoryRepository.findByType(request.type())
                .orElseGet(() -> createCategory(request));

        Place place = new Place();
        place.setCategory(category);
        place.setOwner(owner);
        applyRequest(place, request);
        resolveCoordinates(place, request);

        return mapToResponse(placeRepository.save(place), null);
    }

    public PlaceResponse updatePlace(Long id, PlaceRequest request, User owner) {
        Place place = getOwnedPlace(id, owner, "edit");
        applyRequest(place, request);
        resolveCoordinates(place, request);
        return mapToResponse(placeRepository.save(place), null);
    }

    public void deletePlace(Long id, User owner) {
        Place place = getOwnedPlace(id, owner, "delete");
        placeRepository.delete(place);
    }

    @Transactional(readOnly = true)
    public List<PlaceResponse> searchNearest(NearestSearchRequest request) {
        List<Place> places = request.type() != null
                ? placeRepository.findByCategoryType(request.type())
                : placeRepository.findAll();

        String userPinCode = StringUtils.trimToUpper(request.pinCode());
        Set<Long> addedIds = new HashSet<>();
        List<PlaceResponse> responses = new ArrayList<>();

        for (Place place : places) {
            boolean matchesPinCode = userPinCode != null
                    && userPinCode.equals(StringUtils.trimToUpper(place.getPostalCode()));
            Double distance = null;

            if (place.getLatitude() != null && place.getLongitude() != null) {
                double dist = GeoUtils.distanceKm(request.latitude(), request.longitude(),
                        place.getLatitude(), place.getLongitude());
                if (dist <= request.radiusInKm()) {
                    distance = dist;
                }
            }

            if ((matchesPinCode || distance != null) && addedIds.add(place.getId())) {
                responses.add(mapToResponse(place, distance));
            }
        }

        responses.sort(Comparator.comparing(PlaceResponse::distanceInKm,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return responses.stream().limit(request.limit()).toList();
    }

    @Transactional(readOnly = true)
    public List<PlaceResponse> findByType(String type) {
        PlaceType placeType = PlaceType.valueOf(type.toUpperCase());
        return mapAll(placeRepository.findByCategoryType(placeType));
    }

    @Transactional(readOnly = true)
    public PlaceResponse findById(Long id) {
        return mapToResponse(getPlace(id), null);
    }

    @Transactional(readOnly = true)
    public Page<PlaceResponse> searchPlaces(String keyword, String pinCode, String type, Pageable pageable) {
        String normalizedKeyword = StringUtils.trim(keyword);
        String normalizedPin = StringUtils.trimToUpper(pinCode);
        boolean hasType = StringUtils.isNotBlank(type);
        PlaceType placeType = hasType ? PlaceType.valueOf(type.toUpperCase()) : null;

        Page<Place> places;
        if (StringUtils.isNotBlank(normalizedKeyword)) {
            places = placeRepository.findByKeyword(normalizedKeyword, placeType, pageable);
        } else if (hasType && normalizedPin != null) {
            places = placeRepository.findByCategoryTypeAndPostalCodeIgnoreCase(placeType, normalizedPin, pageable);
        } else if (hasType) {
            places = placeRepository.findByCategoryType(placeType, pageable);
        } else if (normalizedPin != null) {
            places = placeRepository.findByPostalCodeIgnoreCase(normalizedPin, pageable);
        } else {
            places = placeRepository.findAll(pageable);
        }

        return new PageImpl<>(mapAll(places.getContent()), pageable, places.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<PlaceResponse> findMyPlaces(User owner) {
        return mapAll(placeRepository.findByOwnerId(owner.getId()));
    }

    @Transactional(readOnly = true)
    public long countPlaces() {
        return placeRepository.count();
    }

    @Transactional(readOnly = true)
    public List<MapPlaceResponse> findForMap(double minLat, double maxLat, double minLng, double maxLng, String type) {
        PlaceType placeType = StringUtils.isNotBlank(type) ? PlaceType.valueOf(type.toUpperCase()) : null;
        return placeRepository.findInBounds(minLat, maxLat, minLng, maxLng, placeType).stream()
                .map(this::mapToMapResponse)
                .toList();
    }

    private MapPlaceResponse mapToMapResponse(Place place) {
        return new MapPlaceResponse(
                place.getId(),
                place.getName(),
                place.getCategory().getType(),
                place.getLatitude(),
                place.getLongitude(),
                place.getAddress(),
                place.getPostalCode(),
                place.getPhone()
        );
    }

    private Place getPlace(Long id) {
        return placeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Place not found with id: " + id));
    }

    private Place getOwnedPlace(Long id, User owner, String action) {
        Place place = getPlace(id);
        if (place.getOwner() == null || !place.getOwner().getId().equals(owner.getId())) {
            throw new ForbiddenException("You can only " + action + " your own places");
        }
        return place;
    }

    private void applyRequest(Place place, PlaceRequest request) {
        place.setName(request.name());
        place.setAddress(request.address());
        place.setCity(request.city());
        place.setState(request.state());
        place.setCountry(request.country());
        place.setPostalCode(request.postalCode());
        place.setPhone(request.phone());
        place.setEmail(request.email());
        place.setWebsite(request.website());
        place.setDescription(request.description());
        place.setRating(request.rating());
        place.setReviewCount(request.reviewCount());
        place.setOpenNow(request.openNow());
        place.setOpeningHours(request.openingHours());
        place.setExtraDetails(request.extraDetails());
    }

    private void resolveCoordinates(Place place, PlaceRequest request) {
        if (request.latitude() != null && request.longitude() != null) {
            place.setLatitude(request.latitude());
            place.setLongitude(request.longitude());
            return;
        }
        double[] coords = geocodingService.geocode(
                request.address(), request.city(), request.state(),
                request.country(), request.postalCode());
        if (coords != null) {
            place.setLatitude(coords[0]);
            place.setLongitude(coords[1]);
        }
    }

    private Category createCategory(PlaceRequest request) {
        Category category = new Category();
        category.setName(request.type().name());
        category.setType(request.type());
        category.setDescription(request.categoryDescription());
        category.setIcon(request.categoryIcon());
        return categoryRepository.save(category);
    }

    private List<PlaceResponse> mapAll(List<Place> places) {
        List<PlaceResponse> responses = new ArrayList<>(places.size());
        for (Place place : places) {
            responses.add(mapToResponse(place, null));
        }
        return responses;
    }

    private PlaceResponse mapToResponse(Place place, Double distanceInKm) {
        return new PlaceResponse(
                place.getId(),
                place.getName(),
                place.getCategory().getType(),
                place.getCategory().getName(),
                place.getAddress(),
                place.getCity(),
                place.getState(),
                place.getCountry(),
                place.getPostalCode(),
                place.getLatitude(),
                place.getLongitude(),
                place.getPhone(),
                place.getEmail(),
                place.getWebsite(),
                place.getDescription(),
                place.getRating(),
                place.getReviewCount(),
                place.getOpenNow(),
                place.getOpeningHours(),
                place.getExtraDetails(),
                distanceInKm,
                place.getCreatedAt(),
                place.getUpdatedAt()
        );
    }
}
