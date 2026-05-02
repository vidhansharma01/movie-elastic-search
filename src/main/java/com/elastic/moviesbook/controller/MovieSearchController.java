package com.elastic.moviesbook.controller;

import com.elastic.moviesbook.model.Movie;
import com.elastic.moviesbook.service.MovieSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * REST controller for movie search operations.
 *
 * <h2>Endpoints</h2>
 * <pre>
 * GET /api/movies/search?q=Avengers&city=Mumbai          → Use Case 1
 * GET /api/movies/search/hindi?from=2023-01-01&to=2023-12-31 → Use Case 2
 * GET /api/movies/search/genre?genre=Action&minRating=7.0    → Use Case 3
 * GET /api/movies/search/title?q=दंगल&language=hindi         → Use Case 4
 * </pre>
 */
@Slf4j
@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieSearchController {

    private final MovieSearchService movieSearchService;

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 1: "Avengers Mumbai" — full-text search + optional city filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Full-text search across title, director, and cast.
     * Optionally filter by city (for context like "Avengers showing in Mumbai").
     *
     * <p><b>Examples:</b>
     * <ul>
     *   <li>{@code GET /api/movies/search?q=Avengers}</li>
     *   <li>{@code GET /api/movies/search?q=Avengers&city=Mumbai}</li>
     *   <li>{@code GET /api/movies/search?q=Shah+Rukh+Khan}</li>
     * </ul>
     *
     * @param q    Search query (required)
     * @param city Optional city filter
     * @return Matching movies sorted by relevance score
     */
    @GetMapping("/search")
    public ResponseEntity<List<Movie>> search(
            @RequestParam String q,
            @RequestParam(required = false) String city
    ) {
        try {
            log.info("Movie search request — q='{}', city='{}'", q, city);
            List<Movie> results = movieSearchService.searchByQuery(q, city);
            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Movie search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 2: "Hindi movies this weekend" — language + date range
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Find Hindi (or any language) movies releasing within a date range.
     *
     * <p><b>Examples:</b>
     * <ul>
     *   <li>{@code GET /api/movies/search/language?lang=hindi&from=2023-01-18&to=2023-01-19}</li>
     *   <li>{@code GET /api/movies/search/language?lang=english&from=2023-07-01&to=2023-07-31}</li>
     * </ul>
     *
     * @param lang Language code (e.g., "hindi", "english", "tamil")
     * @param from Release date range start (ISO format: yyyy-MM-dd)
     * @param to   Release date range end   (ISO format: yyyy-MM-dd)
     * @return Matching movies
     */
    @GetMapping("/search/language")
    public ResponseEntity<List<Movie>> searchByLanguageAndDate(
            @RequestParam String lang,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        try {
            log.info("Language+date search — lang='{}', from={}, to={}", lang, from, to);
            List<Movie> results = movieSearchService.searchByLanguageAndDateRange(lang, from, to);
            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Language+date search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 3: Genre + minimum rating filter
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Find movies by genre with a minimum rating threshold.
     *
     * <p><b>Examples:</b>
     * <ul>
     *   <li>{@code GET /api/movies/search/genre?genre=Action&minRating=7.0}</li>
     *   <li>{@code GET /api/movies/search/genre?genre=Drama&minRating=8.0}</li>
     * </ul>
     *
     * @param genre     Genre name (e.g., "Action", "Drama", "Thriller")
     * @param minRating Minimum acceptable rating (default: 0.0)
     * @return Matching movies
     */
    @GetMapping("/search/genre")
    public ResponseEntity<List<Movie>> searchByGenre(
            @RequestParam String genre,
            @RequestParam(defaultValue = "0.0") float minRating
    ) {
        try {
            log.info("Genre+rating search — genre='{}', minRating={}", genre, minRating);
            List<Movie> results = movieSearchService.searchByGenreAndRating(genre, minRating);
            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Genre+rating search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Use Case 4: Title search with language filter (supports Devanagari)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Search movies by title (supports Devanagari script via Hindi analyzer).
     * Optionally filter by language.
     *
     * <p><b>Examples:</b>
     * <ul>
     *   <li>{@code GET /api/movies/search/title?q=दंगल}</li>
     *   <li>{@code GET /api/movies/search/title?q=Dangal&language=hindi}</li>
     * </ul>
     *
     * @param q        Title query (supports Hindi Devanagari script)
     * @param language Optional language filter
     * @return Matching movies
     */
    @GetMapping("/search/filter")
    public ResponseEntity<List<Movie>> searchByAllFilters(
            @RequestParam String lang,
            @RequestParam String genre,
            @RequestParam(defaultValue = "0.0") float minRating,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        try {
            log.info("Combined filter search - lang='{}', genre='{}', minRating={}, from={}, to={}",
                    lang, genre, minRating, from, to);
            List<Movie> results = movieSearchService.searchByFilters(lang, genre, minRating, from, to);
            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Combined filter search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/search/title")
    public ResponseEntity<List<Movie>> searchByTitle(
            @RequestParam String q,
            @RequestParam(required = false) String language
    ) {
        try {
            log.info("Title+language search — q='{}', language='{}'", q, language);
            List<Movie> results = movieSearchService.searchByTitleAndLanguage(q, language);
            return ResponseEntity.ok(results);
        } catch (IOException e) {
            log.error("Title+language search failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
