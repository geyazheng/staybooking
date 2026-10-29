# Staybooking

A Spring Boot REST API for an Airbnb-style vacation rental site. Hosts list places with photos; guests search by location, dates and party size, and book them.

> **Status: work in progress.** Authentication is not built yet. Every request acts as one of two fixed demo users created at startup: host `rich_the_landlord` for listings and guest `lively_wanderlust` for bookings. Do not deploy it as it is. See [Known issues](#known-issues).

## What it does

- **Listings:** a host creates a listing with photos. The address is turned into coordinates with the Google Maps Geocoding API, and the photos are uploaded to Google Cloud Storage.
- **Search:** finds listings within a distance of a point (PostGIS `ST_DWithin` on `geography`) that fit the party size and have no booking overlapping the requested dates.
- **Bookings:** a booking is rejected if its dates are reversed, in the past, or overlap another booking. A listing with upcoming bookings cannot be deleted.

## Tech stack

Java 21 · Spring Boot 3.5 · Spring Data JPA · Hibernate Spatial · PostgreSQL + PostGIS · Google Maps Geocoding API · Google Cloud Storage · Gradle · Docker

## API

| Method | Path | Acts as | Description |
|---|---|---|---|
| GET | `/listings` | host | The host's listings |
| POST | `/listings` | host | Multipart form: `name`, `address`, `description`, `guest_number`, `images` (files). Geocodes the address and uploads the photos |
| DELETE | `/listings/{id}` | host | 403 if the listing is not the host's or has upcoming bookings |
| GET | `/listings/search` | anyone | `lat`, `lon`, `checkin_date`, `checkout_date`, `guest_number`, and optional `distance` in meters (default 500 km) |
| GET | `/listings/{id}/bookings` | host | Bookings of one of the host's listings |
| GET | `/bookings` | guest | The guest's bookings |
| POST | `/bookings` | guest | JSON `{listingId, checkInDate, checkOutDate}` |
| DELETE | `/bookings/{id}` | guest | Only the guest's own bookings |

Errors look like `{message, error}`, where `error` is a stable code such as `invalid_booking_request`.

## Getting started

### Prerequisites

- Java 21 and Docker
- To create listings: a Google Maps API key with the Geocoding API enabled, a Cloud Storage bucket, and a service account key that can write to the bucket. Everything else works without them.

### 1. Configure

```bash
cp .env.example .env
# fill in GEOCODING_API_KEY, GCS_BUCKET and GOOGLE_APPLICATION_CREDENTIALS
```

Secrets are read from the environment only. Keep the service account key file outside the project: `GOOGLE_APPLICATION_CREDENTIALS` is its path. Instead of a key file, `gcloud auth application-default login` also works. Without Google access, set `GEOCODING_API_KEY` and `GCS_BUCKET` to any value: the app starts, and only creating a listing fails.

### 2. Run

```bash
docker compose up -d db          # PostgreSQL with PostGIS on :5432
set -a; source .env; set +a
./gradlew bootRun                # API on :8080
```

Every start recreates the schema (`ddl-auto: create-drop`). `DevRunner` then inserts sample users, listings around San Francisco and bookings.

### 3. Try it

```bash
curl localhost:8080/listings
curl 'localhost:8080/listings/search?lat=37.7749&lon=-122.4194&checkin_date=2030-01-10&checkout_date=2030-01-13&guest_number=1&distance=20000'
curl -X POST localhost:8080/bookings -H 'Content-Type: application/json' \
  -d '{"listingId":1,"checkInDate":"2030-01-10","checkOutDate":"2030-01-13"}'
```

## Known issues

- **No authentication.** `ListingController` and `BookingController` act as fixed demo users, and the security config permits every request with CSRF off. The JJWT dependency is there for login, which is not written yet.
- **Plain-text passwords.** The sample users' passwords are stored as plain text.
- **Data does not survive a restart.** The schema is dropped and re-seeded on every start.
- **Wrong status code.** An invalid or conflicting booking returns 404 instead of 400.
- **Almost no tests.** The only test checks that the application context loads, and it needs the database running.

## Project layout

```
src/main/java/com/miazheng/staybooking
├── AppConfig.java              Security filter chain (open for now), Cloud Storage client, Geocoding client
├── DevRunner.java              Sample data on startup
├── listing/                    /listings, search
├── booking/                    /bookings
├── location/                   Address → coordinates via the Geocoding API
├── storage/                    Photo upload to Cloud Storage
├── repository/                 Spring Data JPA repositories, including the PostGIS search query
└── model/                      Entities and DTOs
src/main/resources
├── application.yml
└── postgis_extension.sql       Enables PostGIS on startup
```
