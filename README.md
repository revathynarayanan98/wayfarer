# Wayfarer

An AI travel planner for Android. Tell it where you're going, your dates, your pace and what you enjoy, and an LLM plans every day as structured JSON: stops with times, coordinates, durations and rough costs. Each day shows on Google Maps with numbered markers and the route between them, and a whole trip can be saved as an offline pack for when there's no signal.

![CI](https://github.com/revathynarayanan98/wayfarer/actions/workflows/ci.yml/badge.svg)

## What's inside

| Area | Highlights |
| --- | --- |
| Android app | Kotlin, Jetpack Compose, Material 3, Hilt, type safe Navigation, MVVM with StateFlow. Shared element transitions: a trip card grows into the trip screen, and a day card grows into that day's map and timeline |
| Maps | Google Maps Compose with numbered `MarkerComposable` pins, a dashed route `Polyline` in the day's colour, and the camera fitted to the day's stops |
| Offline trip packs | Itineraries live in SQLDelight, so every trip opens with no signal. "Save for offline" runs a WorkManager job that stores a map image per day (Static Maps with markers and an encoded route), and the day screen falls back to it when the phone is offline |
| Kotlin Multiplatform | `:shared` holds the data and domain layer for Android and iOS: Ktor client, SQLDelight cache, an offline first repository with incremental sync (`updatedSince`) and queued deletes, plus trip maths (haversine distance, map bounds, polyline encoding) |
| Design system | `:designsystem` is the Compose module from Ledgerly, reused with a travel palette and a new Canvas drawn `TimelineStop`. Roborazzi screenshot tests |
| AI | Provider agnostic LLM layer with OpenAI and Claude adapters. The model must call a `build_itinerary` tool whose JSON schema describes the whole trip. Every answer is checked (day count and dates, stops per pace, times in order, valid coordinates, no stop more than 120 km from the rest of its day) and sent back with the list of problems, up to three attempts. "Rework this day" rewrites one day and keeps the others untouched |
| Backend | Kotlin Spring Boot 3, JPA (Postgres), JWT auth, ProblemDetail errors, OpenTelemetry traces |
| Security | JWT kept encrypted with an Android Keystore key, no cleartext traffic outside local development, backups excluded, API keys only in the server's environment and `local.properties` |
| Delivery | GitHub Actions (backend tests, Docker build, KMM tests, app tests, screenshot tests, APK), Docker Compose with Postgres, OpenTelemetry Collector and Jaeger |

## Architecture

```mermaid
flowchart LR
  subgraph Android
    UI[Compose screens] --> VM[ViewModels]
    VM --> Repo
    DS[":designsystem"] --> UI
    Maps[Maps Compose] --> UI
    Sync[WorkManager SyncWorker] --> Repo
    Pack[WorkManager PackWorker] --> Files[(Day map images)]
  end
  subgraph Shared[":shared (KMM)"]
    Repo[TripRepository] --> DB[(SQLDelight)]
    Repo --> API[Ktor WayfarerApi]
  end
  API -->|JWT| Spring
  subgraph Spring[Spring Boot API]
    Trips[Trip service] --> Gen[Itinerary generator]
    Gen --> Val[Validator]
    Gen --> LLM{{LlmClient}}
    LLM --> OpenAI
    LLM --> Claude
    Trips --> PG[(Postgres)]
  end
```

## Run it

Backend with Docker:

```bash
cp .env.example .env   # add an Anthropic or OpenAI key
docker compose up --build
# API on http://localhost:8080, traces on http://localhost:16686
```

Backend without Docker (H2 in memory): `cd backend && ./gradlew bootRun`

Android: add `MAPS_API_KEY=...` (Maps SDK for Android and Maps Static API enabled) to `local.properties`, then run `androidApp` on an emulator. It talks to `http://10.0.2.2:8080` by default; point it elsewhere with `-Pwayfarer.apiBaseUrl=https://...`.

## API

| Method | Path | What it does |
| --- | --- | --- |
| POST | `/api/auth/register`, `/api/auth/login` | Email and password, returns a JWT |
| POST | `/api/trips` | Plan a trip (destination, dates, interests, pace) and return the itinerary |
| GET | `/api/trips?updatedSince=...` | Trips, or only the ones changed since the app last synced |
| GET/DELETE | `/api/trips/{id}` | One trip, or delete it |
| POST | `/api/trips/{id}/days/{day}/regenerate` | Rewrite one day from a short instruction |

## Tests

```bash
cd backend && ./gradlew test                   # validator, retry with errors, one day rewrite, adapters, API flow
./gradlew :shared:testDebugUnitTest            # trip maths, API client, incremental sync and queued deletes on SQLite
./gradlew :androidApp:testDebugUnitTest        # ViewModels, live map vs offline pack, Static Maps URL
./gradlew :designsystem:recordRoborazziDebug   # screenshot tests (images in designsystem/src/test/screenshots)
```

The LLM is replaced with a scripted fake in tests, so the retry and validation logic runs without network calls or API keys.

## Project layout

```
backend/        Spring Boot API (Kotlin)
shared/         Kotlin Multiplatform data and domain layer
designsystem/   Compose theme, components and charts (shared with Ledgerly)
androidApp/     Android app
ops/            OpenTelemetry Collector config
```
