# Google Maps setup

The project is already wired to load Google Maps from `/api/config/maps`.

1. Create/select a Google Cloud project.
2. Enable **Maps JavaScript API**.
3. Create an API key.
4. Restrict the key by HTTP referrer to your development/production web origins.
5. Restrict the key to **Maps JavaScript API**.
6. Set `GOOGLE_MAPS_API_KEY` before starting Spring Boot.

Example on Windows Command Prompt:

```bat
set GOOGLE_MAPS_API_KEY=YOUR_KEY
mvn spring-boot:run
```

If the key is empty, the existing OpenStreetMap/Leaflet map remains available as a fallback.
