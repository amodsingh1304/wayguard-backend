# WayGuard Backend

A Spring Boot 3.5 backend for a location-based discovery platform. It helps tourists and new visitors find nearby shops, hospitals, gyms, mechanic shops, schools, restaurants, hotels, ATMs, banks, and more based on their current location.

## Tech Stack

- Java 25 LTS
- Spring Boot 3.5.0
- Spring Data JPA
- Spring Validation
- PostgreSQL (production database)
- Flyway (database migrations)
- H2 in-memory database (tests only)
- Apache Maven

## Project Structure

```
src/main/java/com/wayguard/backend/
├── WayGuardBackendApplication.java
├── controller/    # REST controllers
├── dto/           # Request and response objects
├── exception/     # Global exception handling
├── model/         # JPA entities and enums
├── repository/    # Spring Data JPA repositories
└── service/       # Business logic
```

## PostgreSQL Setup

1. Install PostgreSQL and create a database:
   ```sql
   CREATE DATABASE wayguard;
   CREATE USER wayguard_user WITH PASSWORD 'wayguard_pass';
   GRANT ALL PRIVILEGES ON DATABASE wayguard TO wayguard_user;
   ```

2. Update `src/main/resources/application.properties` if your credentials differ.

## Build & Run

```bash
# Compile
mvn clean compile

# Run the application
mvn spring-boot:run
```

The server starts on `http://localhost:8080`.

Flyway will automatically create the database schema on first run.

## API Endpoints

### Create a place

```bash
curl -X POST http://localhost:8080/api/v1/places \
  -H "Content-Type: application/json" \
  -d '{
    "name": "City Hospital",
    "type": "HOSPITAL",
    "address": "123 Main St",
    "postalCode": "400001",
    "city": "Mumbai",
    "latitude": 19.0760,
    "longitude": 72.8777,
    "phone": "+91-1234567890",
    "extraDetails": {
      "hospitalType": "Multi-Specialty",
      "emergencyAvailable": "Yes",
      "bedCount": "120"
    }
  }'
```

For a shop, the `extraDetails` may look like:

```json
"extraDetails": {
  "shopType": "Grocery",
  "homeDelivery": "Yes",
  "ownerName": "Ravi"
}
```

### Find nearest places

```bash
curl -X POST http://localhost:8080/api/v1/places/nearest \
  -H "Content-Type: application/json" \
  -d '{
    "latitude": 19.0760,
    "longitude": 72.8777,
    "type": "GYM",
    "radiusInKm": 10,
    "limit": 10
  }'
```

### Search places (paginated)

```bash
curl "http://localhost:8080/api/v1/places/search?keyword=Hospital&type=HOSPITAL&page=0&size=10"
```

### Find places by type

```bash
curl http://localhost:8080/api/v1/places/type/HOSPITAL
```

### Get place by ID

```bash
curl http://localhost:8080/api/v1/places/1
```

### Delete a place

```bash
curl -X DELETE http://localhost:8080/api/v1/places/1
```

## H2 Console

H2 is only used for tests now. PostgreSQL is the main database.

## Supported Place Types

SHOP, HOSPITAL, CLINIC, GYM, MECHANIC, SCHOOL, COLLEGE, RESTAURANT, HOTEL, PHARMACY, ATM, BANK, PETROL_PUMP, OTHER

## Notes

- Distance is calculated using the Haversine formula on the backend. For production with large datasets, consider a spatial database like PostGIS.
- Database schema is managed by Flyway. Migration scripts are in `src/main/resources/db/migration`.
- The application seeds categories on startup if they do not exist.
- `extraDetails` is a flexible JSON map for category-specific fields such as `hospitalType`, `shopType`, `gymType`, `board`, `affiliation`, etc.
