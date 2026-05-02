package com.elastic.moviesbook.repository;

import com.elastic.moviesbook.model.Movie;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data Elasticsearch repository for Movie documents.
 *
 * <p>Provides basic CRUD operations and derived query methods.
 * Complex queries (bool, multi_match, range) are handled by
 * {@link com.elastic.moviesbook.service.MovieSearchService} using the
 * low-level {@code ElasticsearchClient}.
 */
@Repository
public interface MovieRepository extends ElasticsearchRepository<Movie, String> {

    /**
     * Find movies by exact language keyword match.
     * Backed by an ES {@code term} query on the {@code language} keyword field.
     */
    List<Movie> findByLanguage(String language);

    /**
     * Find movies by exact genre keyword match.
     * Backed by an ES {@code term} query on the {@code genre} keyword field.
     */
    List<Movie> findByGenre(String genre);

    /**
     * Find movies with rating greater than or equal to the given value.
     */
    List<Movie> findByRatingGreaterThanEqual(Float minRating);
}
