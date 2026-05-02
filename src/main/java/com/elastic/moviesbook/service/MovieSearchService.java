package com.elastic.moviesbook.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.*;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.elastic.moviesbook.model.Movie;
import com.elastic.moviesbook.repository.MovieRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Service for executing complex Elasticsearch queries against the {@code movies} index.
 *
 * <p>Uses the typed Java API client ({@link ElasticsearchClient}) directly
 * for fine-grained query construction — this is the recommended approach for
 * production-grade search that needs bool, multi_match, range, and filter combinations.
 *
 * <h2>Use Cases Implemented</h2>
 * <ul>
 *   <li><b>"Avengers Mumbai"</b>   → multi_match on title/director/cast + city term filter</li>
 *   <li><b>"IMAX near me"</b>      → geo_distance filter + amenities term filter (handled in TheatreSearchService)</li>
 *   <li><b>"Hindi this weekend"</b>→ language term filter + releaseDate range filter</li>
 *   <li><b>Genre + rating</b>      → genre term + rating range filter</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MovieSearchService {

    private final ElasticsearchClient esClient;
    private final MovieRepository movieRepository;

    private static final String INDEX = "movies";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 1: "Avengers Mumbai" — title search + city filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Searches movies by a free-text query across title, director, and cast fields,
     * optionally filtered by city (for context like "Avengers Mumbai").
     *
     * <p><b>Query structure:</b>
     * <pre>
     * {
     *   "bool": {
     *     "must": [
     *       { "multi_match": { "query": "Avengers", "fields": ["title^3","director","cast"] } }
     *     ],
     *     "filter": [
     *       { "term": { "city": "mumbai" } }      ← only if city provided
     *     ]
     *   }
     * }
     * </pre>
     *
     * <p>Note: The {@code city} filter is applied on the theatres side in a real
     * "Avengers in Mumbai" flow. Here it's kept for demonstration purposes.
     *
     * @param query Full-text search term (movie title / actor / director)
     * @param city  Optional city name for context (nullable)
     * @return List of matching movies, scored by relevance
     */
    public List<Movie> searchByQuery(String query, String city) throws IOException {
        log.debug("Movie search — query='{}', city='{}'", query, city);

        BoolQuery.Builder boolQuery = new BoolQuery.Builder();

        // Prefer title matches, with typo tolerance limited to titles. Keeping
        // director/cast precise avoids "Animal" matching unrelated "Anil" hits.
        boolQuery.should(s -> s.matchPhrase(mp -> mp
                .field("title")
                .query(query)
                .boost(6.0f)
        ));
        boolQuery.should(s -> s.match(m -> m
                .field("title")
                .query(query)
                .fuzziness("AUTO")
                .boost(3.0f)
        ));
        boolQuery.should(s -> s.matchPhrasePrefix(mpp -> mpp
                .field("title.english")
                .query(query)
                .boost(4.0f)
        ));
        boolQuery.should(s -> s.wildcard(w -> w
                .field("title.keyword")
                .value(query + "*")
                .caseInsensitive(true)
                .boost(5.0f)
        ));
        boolQuery.should(s -> s.multiMatch(mm -> mm
                .query(query)
                .fields("director^1.5", "cast")
                .type(TextQueryType.BestFields)
                .operator(Operator.And)
        ));
        boolQuery.minimumShouldMatch("1");

        // FILTER: optional city (term on keyword field — no scoring impact)
        if (city != null && !city.isBlank()) {
            boolQuery.filter(f -> f.term(t -> t
                    .field("city")
                    .value(city.toLowerCase())
            ));
        }

        List<Movie> results = executeSearch(boolQuery.build());
        if (results.isEmpty()) {
            return findByTitlePrefix(query);
        }

        return results;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 2: "Hindi movies this weekend" — language + date range
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Finds movies in a specific language released within a date range.
     *
     * <p>Typical call for "Hindi movies this weekend":
     * <pre>
     * searchByLanguageAndDateRange("hindi", LocalDate.of(2025,1,18), LocalDate.of(2025,1,19))
     * </pre>
     *
     * <p><b>Query structure:</b>
     * <pre>
     * {
     *   "bool": {
     *     "filter": [
     *       { "term":  { "language": "hindi" } },
     *       { "range": { "releaseDate": { "gte": "2025-01-18", "lte": "2025-01-19" } } }
     *     ]
     *   }
     * }
     * </pre>
     *
     * <p>All filters — no scoring needed (documents either match or don't).
     * Using {@code filter} context is faster than {@code must} because ES can cache filters.
     *
     * @param language Language code (e.g., "hindi", "english", "tamil")
     * @param from     Range start date (inclusive)
     * @param to       Range end date (inclusive)
     * @return List of matching movies
     */
    public List<Movie> searchByLanguageAndDateRange(
            String language,
            LocalDate from,
            LocalDate to
    ) throws IOException {
        log.debug("Language+date search — language='{}', from={}, to={}", language, from, to);

        BoolQuery.Builder boolQuery = new BoolQuery.Builder();

        // FILTER: exact language match
        boolQuery.filter(f -> f.term(t -> t
                .field("language")
                .value(language.toLowerCase())
        ));

        // FILTER: release date range
        boolQuery.filter(f -> f.range(r -> r
                .field("releaseDate")
                .gte(co.elastic.clients.json.JsonData.of(from.format(DATE_FORMAT)))
                .lte(co.elastic.clients.json.JsonData.of(to.format(DATE_FORMAT)))
        ));

        return executeSearch(boolQuery.build());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 3: Genre + minimum rating filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Finds movies by genre and minimum IMDb-style rating.
     *
     * <p><b>Query structure:</b>
     * <pre>
     * {
     *   "bool": {
     *     "filter": [
     *       { "term":  { "genre": "action" } },
     *       { "range": { "rating": { "gte": 7.0 } } }
     *     ]
     *   }
     * }
     * </pre>
     *
     * @param genre     Genre name (case-insensitive, normalized internally)
     * @param minRating Minimum rating (0.0 – 10.0)
     * @return List of matching movies sorted by score
     */
    public List<Movie> searchByGenreAndRating(String genre, float minRating) throws IOException {
        log.debug("Genre+rating search — genre='{}', minRating={}", genre, minRating);

        BoolQuery boolQuery = new BoolQuery.Builder()
                .filter(f -> f.term(t -> t
                        .field("genre")
                        .value(genre)
                ))
                .filter(f -> f.range(r -> r
                        .field("rating")
                        .gte(co.elastic.clients.json.JsonData.of(minRating))
                ))
                .build();

        return executeSearch(boolQuery);
    }

    public List<Movie> searchByFilters(
            String language,
            String genre,
            float minRating,
            LocalDate from,
            LocalDate to
    ) throws IOException {
        log.debug("Combined filter search - language='{}', genre='{}', minRating={}, from={}, to={}",
                language, genre, minRating, from, to);

        BoolQuery boolQuery = new BoolQuery.Builder()
                .filter(f -> f.term(t -> t
                        .field("language")
                        .value(language.toLowerCase())
                ))
                .filter(f -> f.term(t -> t
                        .field("genre")
                        .value(genre)
                ))
                .filter(f -> f.range(r -> r
                        .field("rating")
                        .gte(co.elastic.clients.json.JsonData.of(minRating))
                ))
                .filter(f -> f.range(r -> r
                        .field("releaseDate")
                        .gte(co.elastic.clients.json.JsonData.of(from.format(DATE_FORMAT)))
                        .lte(co.elastic.clients.json.JsonData.of(to.format(DATE_FORMAT)))
                ))
                .build();

        return executeSearch(boolQuery);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 4: Full-text search with language filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Searches movies by title with an optional language filter.
     * Useful for queries like "Action movies in Hindi".
     *
     * @param titleQuery Title search term
     * @param language   Optional language filter (nullable)
     * @return Matching movies
     */
    public List<Movie> searchByTitleAndLanguage(String titleQuery, String language) throws IOException {
        log.debug("Title+language search — title='{}', language='{}'", titleQuery, language);

        BoolQuery.Builder boolQuery = new BoolQuery.Builder();

        // MUST: match on title with hindi analyzer awareness
        boolQuery.must(m -> m.match(mt -> mt
                .field("title")
                .query(titleQuery)
                .analyzer("hindi_search_analyzer")   // Use search analyzer for query-time analysis
                .fuzziness("AUTO")
        ));

        // FILTER: optional language
        if (language != null && !language.isBlank()) {
            boolQuery.filter(f -> f.term(t -> t
                    .field("language")
                    .value(language.toLowerCase())
            ));
        }

        return executeSearch(boolQuery.build());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Executes a bool query against the movies index and maps hits to Movie objects.
     */
    private List<Movie> executeSearch(BoolQuery boolQuery) throws IOException {
        SearchRequest searchRequest = SearchRequest.of(s -> s
                .index(INDEX)
                .query(q -> q.bool(boolQuery))
                .size(20)   // Max results per page
        );

        SearchResponse<Movie> response = esClient.search(searchRequest, Movie.class);

        List<Movie> results = response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        log.debug("Search returned {} results.", results.size());
        return results;
    }

    private List<Movie> findByTitlePrefix(String query) {
        String normalizedQuery = normalizeSearchText(query);
        String condensedQuery = condenseRepeatedCharacters(normalizedQuery);
        if (normalizedQuery.length() < 2) {
            return List.of();
        }

        return StreamSupport.stream(movieRepository.findAll().spliterator(), false)
                .filter(movie -> movie.getTitle() != null)
                .filter(movie -> {
                    String normalizedTitle = normalizeSearchText(movie.getTitle());
                    String condensedTitle = condenseRepeatedCharacters(normalizedTitle);
                    return normalizedTitle.startsWith(normalizedQuery)
                            || condensedTitle.startsWith(condensedQuery);
                })
                .collect(Collectors.toList());
    }

    private String normalizeSearchText(String value) {
        return value == null
                ? ""
                : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private String condenseRepeatedCharacters(String value) {
        return value.replaceAll("([a-z0-9])\\1+", "$1");
    }
}
