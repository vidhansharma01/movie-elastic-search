package com.elastic.moviesbook.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.GeoDistanceType;
import co.elastic.clients.elasticsearch._types.LatLonGeoLocation;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.GeoDistanceQuery;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.elastic.moviesbook.model.Theatre;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Service for executing complex Elasticsearch queries against the
 * {@code theatres} index.
 *
 * <h2>Use Cases Implemented</h2>
 * <ul>
 * <li><b>"IMAX shows near me"</b> → geo_distance(5km) + amenities=IMAX
 * filter</li>
 * <li><b>"Avengers Mumbai"</b> → name match + city term filter</li>
 * <li><b>Nearby all theatres</b> → geo_distance only (no amenity filter)</li>
 * </ul>
 *
 * <h2>Geo-Distance Design</h2>
 * <p>
 * ES {@code geo_distance} filter works on {@code geo_point} fields.
 * The {@code geoLocation} field in the {@code theatres} index is mapped as
 * {@code geo_point}, allowing:
 * 
 * <pre>
 * {
 *   "geo_distance": {
 *     "distance": "5km",
 *     "geoLocation": { "lat": 19.07, "lon": 72.87 }
 *   }
 * }
 * </pre>
 * 
 * Distance type is {@code arc} (spherical Earth calculation — most accurate).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TheatreSearchService {

        private final ElasticsearchClient esClient;

        private static final String INDEX = "theatres";

        // ─────────────────────────────────────────────────────────────────────────
        // Use Case 1: "IMAX shows near me" — geo_distance + amenity filter
        // ─────────────────────────────────────────────────────────────────────────

        /**
         * Finds theatres within a given radius that offer a specific amenity.
         *
         * <p>
         * Example: Find IMAX theatres within 5km of Juhu Beach, Mumbai.
         *
         * <p>
         * <b>Query structure:</b>
         * 
         * <pre>
         * {
         *   "bool": {
         *     "filter": [
         *       {
         *         "geo_distance": {
         *           "distance": "5km",
         *           "distance_type": "arc",
         *           "geoLocation": { "lat": 19.07, "lon": 72.87 }
         *         }
         *       },
         *       { "term": { "amenities": "IMAX" } }
         *     ]
         *   }
         * }
         * </pre>
         *
         * @param latitude   User's current latitude
         * @param longitude  User's current longitude
         * @param distanceKm Search radius in kilometres
         * @param amenity    Amenity to filter by (e.g., "IMAX", "Dolby Atmos", "4DX")
         * @return List of theatres matching the criteria, closest first
         */
        public List<Theatre> findNearbyTheatresWithAmenity(
                        double latitude,
                        double longitude,
                        double distanceKm,
                        String amenity) throws IOException {
                log.debug("Nearby amenity search — lat={}, lon={}, radius={}km, amenity='{}'",
                                latitude, longitude, distanceKm, amenity);

                BoolQuery.Builder boolQuery = new BoolQuery.Builder();

                // FILTER 1: geo_distance — theatres within radius
                boolQuery.filter(f -> f.geoDistance(gd -> gd
                                .field("geoLocation")
                                .location(loc -> loc.latlon(LatLonGeoLocation.of(ll -> ll
                                                .lat(latitude)
                                                .lon(longitude))))
                                .distance(distanceKm + "km")
                                .distanceType(GeoDistanceType.Arc) // Spherical calculation for accuracy
                ));

                // FILTER 2: amenity term filter
                if (amenity != null && !amenity.isBlank()) {
                        boolQuery.filter(f -> f.term(t -> t
                                        .field("amenities")
                                        .value(amenity)));
                }

                return executeSearchWithGeoSort(boolQuery.build(), latitude, longitude);
        }

        // ─────────────────────────────────────────────────────────────────────────
        // Use Case 2: "Avengers Mumbai" — theatre name match + city filter
        // ─────────────────────────────────────────────────────────────────────────

        /**
         * Searches theatres by name within a specific city.
         *
         * <p>
         * Example: Find "INOX" theatres in "Mumbai".
         *
         * <p>
         * <b>Query structure:</b>
         * 
         * <pre>
         * {
         *   "bool": {
         *     "must":   [ { "match": { "name": "INOX" } } ],
         *     "filter": [ { "term": { "city": "Mumbai" } } ]
         *   }
         * }
         * </pre>
         *
         * @param name Name / brand search term (e.g., "PVR", "INOX", "Cinepolis")
         * @param city City name for exact-match filter
         * @return List of matching theatres
         */
        public List<Theatre> searchByNameAndCity(String name, String city) throws IOException {
                log.debug("Theatre name+city search — name='{}', city='{}'", name, city);

                BoolQuery.Builder boolQuery = new BoolQuery.Builder();

                // MUST: full-text match on theatre name
                if (name != null && !name.isBlank()) {
                        boolQuery.must(m -> m.match(mt -> mt
                                        .field("name")
                                        .query(name)
                                        .fuzziness("AUTO")));
                }

                // FILTER: exact city keyword
                if (city != null && !city.isBlank()) {
                        boolQuery.filter(f -> f.term(t -> t
                                        .field("city")
                                        .value(city)));
                }

                return executeSearch(boolQuery.build());
        }

        // ─────────────────────────────────────────────────────────────────────────
        // Use Case 3: All theatres near me (no amenity filter)
        // ─────────────────────────────────────────────────────────────────────────

        /**
         * Finds all theatres within a given radius, sorted by proximity.
         *
         * @param latitude   User's latitude
         * @param longitude  User's longitude
         * @param distanceKm Search radius in kilometres
         * @return Theatres sorted closest-first
         */
        public List<Theatre> findNearbyTheatres(double latitude, double longitude, double distanceKm)
                        throws IOException {
                log.debug("Nearby theatres search — lat={}, lon={}, radius={}km", latitude, longitude, distanceKm);

                BoolQuery boolQuery = new BoolQuery.Builder()
                                .filter(f -> f.geoDistance(gd -> gd
                                                .field("geoLocation")
                                                .location(loc -> loc.latlon(LatLonGeoLocation.of(ll -> ll
                                                                .lat(latitude)
                                                                .lon(longitude))))
                                                .distance(distanceKm + "km")
                                                .distanceType(GeoDistanceType.Arc)))
                                .build();

                return executeSearchWithGeoSort(boolQuery, latitude, longitude);
        }

        // ─────────────────────────────────────────────────────────────────────────
        // Private helpers
        // ─────────────────────────────────────────────────────────────────────────

        /**
         * Executes a search with geo_distance sort (closest first).
         * Uses ES {@code _geo_distance} sort on the geoLocation field.
         */
        private List<Theatre> executeSearchWithGeoSort(
                        BoolQuery boolQuery,
                        double latitude,
                        double longitude) throws IOException {
                SearchRequest searchRequest = SearchRequest.of(s -> s
                                .index(INDEX)
                                .query(q -> q.bool(boolQuery))
                                .sort(sort -> sort
                                                .geoDistance(gd -> gd
                                                                .field("geoLocation")
                                                                .location(loc -> loc
                                                                                .latlon(LatLonGeoLocation.of(ll -> ll
                                                                                                .lat(latitude)
                                                                                                .lon(longitude))))
                                                                .order(co.elastic.clients.elasticsearch._types.SortOrder.Asc)
                                                                .unit(co.elastic.clients.elasticsearch._types.DistanceUnit.Kilometers)))
                                .size(20));

                SearchResponse<Theatre> response = esClient.search(searchRequest, Theatre.class);
                return mapHits(response);
        }

        /**
         * Executes a search without geographic sort (relevance-ordered).
         */
        private List<Theatre> executeSearch(BoolQuery boolQuery) throws IOException {
                SearchRequest searchRequest = SearchRequest.of(s -> s
                                .index(INDEX)
                                .query(q -> q.bool(boolQuery))
                                .size(20));

                SearchResponse<Theatre> response = esClient.search(searchRequest, Theatre.class);
                return mapHits(response);
        }

        private List<Theatre> mapHits(SearchResponse<Theatre> response) {
                return response.hits().hits().stream()
                                .map(Hit::source)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList());
        }
}
