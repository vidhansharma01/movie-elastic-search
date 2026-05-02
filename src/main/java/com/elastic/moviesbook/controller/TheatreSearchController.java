package com.elastic.moviesbook.controller;

import com.elastic.moviesbook.model.Theatre;
import com.elastic.moviesbook.service.TheatreSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

/**
 * REST controller for theatre search operations.
 *
 * <h2>Endpoints</h2>
 * <pre>
 * GET /api/theatres/search/nearby?lat=19.07&lon=72.87&distance=5              → All theatres nearby
 * GET /api/theatres/search/nearby?lat=19.07&lon=72.87&distance=5&amenity=IMAX → IMAX near me
 * GET /api/theatres/search?name=PVR&city=Mumbai                               → Name + city search
 * </pre>
 */
@Slf4j
@RestController
@RequestMapping("/api/theatres")
@RequiredArgsConstructor
public class TheatreSearchController {

    private final TheatreSearchService theatreSearchService;

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 1: "IMAX shows near me" — geo_distance + amenity filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Finds theatres near a geographic location, optionally filtered by amenity.
     *
     * <p><b>Examples:</b>
     * <ul>
     *   <li>All theatres within 5km:
     *       {@code GET /api/theatres/search/nearby?lat=19.07&lon=72.87&distance=5}</li>
     *   <li>IMAX theatres within 5km:
     *       {@code GET /api/theatres/search/nearby?lat=19.07&lon=72.87&distance=5&amenity=IMAX}</li>
     *   <li>Dolby Atmos within 10km:
     *       {@code GET /api/theatres/search/nearby?lat=19.07&lon=72.87&distance=10&amenity=Dolby+Atmos}</li>
     * </ul>
     *
     * @param lat      User's latitude  (e.g., 19.0760 for Mumbai)
     * @param lon      User's longitude (e.g., 72.8777 for Mumbai)
     * @param distance Search radius in kilometres (default: 10km)
     * @param amenity  Optional amenity filter (e.g., "IMAX", "4DX", "Dolby Atmos")
     * @return Theatres sorted by proximity (closest first)
     */
    @GetMapping("/search/nearby")
    public ResponseEntity<List<Theatre>> searchNearby(
            @RequestParam double lat,
            @RequestParam double lon,
            @RequestParam(defaultValue = "10") double distance,
            @RequestParam(required = false) String amenity
    ) {
        try {
            log.info("Nearby theatre search — lat={}, lon={}, distance={}km, amenity='{}'",
                    lat, lon, distance, amenity);

            List<Theatre> results;
            if (amenity != null && !amenity.isBlank()) {
                // geo_distance + amenity filter
                results = theatreSearchService.findNearbyTheatresWithAmenity(lat, lon, distance, amenity);
            } else {
                // geo_distance only
                results = theatreSearchService.findNearbyTheatres(lat, lon, distance);
            }

            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Nearby theatre search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 2: "Avengers Mumbai" — theatre name match + city filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Searches theatres by name and/or city.
     *
     * <p><b>Examples:</b>
     * <ul>
     *   <li>{@code GET /api/theatres/search?name=PVR&city=Mumbai}</li>
     *   <li>{@code GET /api/theatres/search?name=INOX&city=Delhi}</li>
     *   <li>{@code GET /api/theatres/search?city=Bengaluru} — all theatres in city</li>
     * </ul>
     *
     * @param name Optional theatre name / brand search (e.g., "PVR", "INOX")
     * @param city Optional city filter (e.g., "Mumbai", "Delhi")
     * @return Matching theatres
     */
    @GetMapping("/search")
    public ResponseEntity<List<Theatre>> searchByNameAndCity(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String city
    ) {
        try {
            log.info("Theatre name+city search — name='{}', city='{}'", name, city);
            List<Theatre> results = theatreSearchService.searchByNameAndCity(name, city);
            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Theatre search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
