package com.elastic.moviesbook.config;

import com.elastic.moviesbook.model.Movie;
import com.elastic.moviesbook.model.Theatre;
import com.elastic.moviesbook.repository.MovieRepository;
import com.elastic.moviesbook.repository.TheatreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.elasticsearch.core.geo.GeoPoint;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Seeds sample data into Elasticsearch on first startup.
 *
 * <p>Runs after {@link ElasticsearchIndexInitializer} (Order=2) to ensure
 * indices exist before inserting documents.
 *
 * <p>Only inserts data when the indices are empty — safe for repeated restarts.
 *
 * <p><b>Sample data includes:</b>
 * <ul>
 *   <li>Movies: mix of Bollywood (Hindi) and Hollywood titles</li>
 *   <li>Theatres: real Mumbai and Delhi locations with lat/lon coordinates</li>
 * </ul>
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;

    @Override
    public void run(ApplicationArguments args) {
        seedMovies();
        seedTheatres();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Movies
    // ─────────────────────────────────────────────────────────────────────────

    private void seedMovies() {
        log.info("Upserting sample movies...");

        List<Movie> movies = List.of(

                // ── Bollywood / Hindi ──────────────────────────────────────
                Movie.builder()
                        .id("m1")
                        .title("Avengers: Endgame")
                        .director("Anthony Russo")
                        .cast(List.of("Robert Downey Jr.", "Chris Evans", "Scarlett Johansson"))
                        .genre("Action")
                        .language("english")
                        .rating(8.4f)
                        .releaseDate(LocalDate.of(2019, 4, 26))
                        .build(),

                Movie.builder()
                        .id("m2")
                        .title("Avengers: Infinity War")
                        .director("Anthony Russo")
                        .cast(List.of("Robert Downey Jr.", "Josh Brolin", "Benedict Cumberbatch"))
                        .genre("Action")
                        .language("english")
                        .rating(8.4f)
                        .releaseDate(LocalDate.of(2018, 4, 27))
                        .build(),

                Movie.builder()
                        .id("m3")
                        .title("दंगल")                     // Dangal — Devanagari
                        .director("Nitesh Tiwari")
                        .cast(List.of("Aamir Khan", "Fatima Sana Shaikh", "Sanya Malhotra"))
                        .genre("Drama")
                        .language("hindi")
                        .rating(8.3f)
                        .releaseDate(LocalDate.of(2016, 12, 23))
                        .build(),

                Movie.builder()
                        .id("m4")
                        .title("Gadar 2")
                        .director("Anil Sharma")
                        .cast(List.of("Sunny Deol", "Ameesha Patel", "Utkarsh Sharma"))
                        .genre("Action")
                        .language("hindi")
                        .rating(6.0f)
                        .releaseDate(LocalDate.of(2023, 8, 11))
                        .build(),

                Movie.builder()
                        .id("m5")
                        .title("Pathaan")
                        .director("Siddharth Anand")
                        .cast(List.of("Shah Rukh Khan", "Deepika Padukone", "John Abraham"))
                        .genre("Action")
                        .language("hindi")
                        .rating(5.9f)
                        .releaseDate(LocalDate.of(2023, 1, 25))
                        .build(),

                Movie.builder()
                        .id("m6")
                        .title("Animal")
                        .director("Sandeep Reddy Vanga")
                        .cast(List.of("Ranbir Kapoor", "Rashmika Mandanna", "Anil Kapoor"))
                        .genre("Thriller")
                        .language("hindi")
                        .rating(6.5f)
                        .releaseDate(LocalDate.of(2023, 12, 1))
                        .build(),

                Movie.builder()
                        .id("m7")
                        .title("Oppenheimer")
                        .director("Christopher Nolan")
                        .cast(List.of("Cillian Murphy", "Emily Blunt", "Matt Damon"))
                        .genre("Drama")
                        .language("english")
                        .rating(8.3f)
                        .releaseDate(LocalDate.of(2023, 7, 21))
                        .build(),

                Movie.builder()
                        .id("m8")
                        .title("Jawan")
                        .director("Atlee Kumar")
                        .cast(List.of("Shah Rukh Khan", "Nayanthara", "Vijay Sethupathi"))
                        .genre("Action")
                        .language("hindi")
                        .rating(6.0f)
                        .releaseDate(LocalDate.of(2023, 9, 7))
                        .build()
        );

        movieRepository.saveAll(movies);
        log.info("Upserted {} movies.", movies.size());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Theatres
    // ─────────────────────────────────────────────────────────────────────────

    private void seedTheatres() {
        if (theatreRepository.count() > 0) {
            log.info("Theatres index already has data — skipping seed.");
            return;
        }

        log.info("Seeding sample theatres...");

        List<Theatre> theatres = List.of(

                // ── Mumbai ────────────────────────────────────────────────
                Theatre.builder()
                        .id("t1")
                        .name("PVR IMAX Juhu")
                        .city("Mumbai")
                        .address("Juhu, Mumbai, Maharashtra 400049")
                        .amenities(List.of("IMAX", "Dolby Atmos", "Recliner"))
                        .geoLocation(new GeoPoint(19.1057, 72.8263))   // Juhu, Mumbai
                        .build(),

                Theatre.builder()
                        .id("t2")
                        .name("INOX Nariman Point")
                        .city("Mumbai")
                        .address("Nariman Point, Mumbai, Maharashtra 400021")
                        .amenities(List.of("Dolby Atmos", "Food Court"))
                        .geoLocation(new GeoPoint(18.9258, 72.8242))   // Nariman Point
                        .build(),

                Theatre.builder()
                        .id("t3")
                        .name("Cinepolis IMAX Lower Parel")
                        .city("Mumbai")
                        .address("High Street Phoenix Mall, Lower Parel, Mumbai 400013")
                        .amenities(List.of("IMAX", "4DX", "Recliner", "Food Court"))
                        .geoLocation(new GeoPoint(18.9926, 72.8325))   // Lower Parel
                        .build(),

                Theatre.builder()
                        .id("t4")
                        .name("PVR Andheri")
                        .city("Mumbai")
                        .address("Andheri West, Mumbai, Maharashtra 400058")
                        .amenities(List.of("Dolby Atmos", "Recliner"))
                        .geoLocation(new GeoPoint(19.1213, 72.8367))   // Andheri West
                        .build(),

                // ── Delhi ─────────────────────────────────────────────────
                Theatre.builder()
                        .id("t5")
                        .name("PVR IMAX Vasant Kunj")
                        .city("Delhi")
                        .address("Ambience Mall, Vasant Kunj, New Delhi 110070")
                        .amenities(List.of("IMAX", "Dolby Atmos", "Recliner"))
                        .geoLocation(new GeoPoint(28.5198, 77.1589))   // Vasant Kunj
                        .build(),

                Theatre.builder()
                        .id("t6")
                        .name("INOX Connaught Place")
                        .city("Delhi")
                        .address("Connaught Place, New Delhi 110001")
                        .amenities(List.of("4DX", "Food Court"))
                        .geoLocation(new GeoPoint(28.6304, 77.2177))   // Connaught Place
                        .build(),

                // ── Bengaluru ─────────────────────────────────────────────
                Theatre.builder()
                        .id("t7")
                        .name("PVR Forum Mall IMAX")
                        .city("Bengaluru")
                        .address("Forum Mall, Koramangala, Bengaluru 560095")
                        .amenities(List.of("IMAX", "Dolby Atmos"))
                        .geoLocation(new GeoPoint(12.9352, 77.6245))   // Koramangala
                        .build()
        );

        theatreRepository.saveAll(theatres);
        log.info("Seeded {} theatres.", theatres.size());
    }
}
