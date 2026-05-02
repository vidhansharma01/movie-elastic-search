package com.elastic.moviesbook.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.time.LocalDate;
import java.util.List;

/**
 * Elasticsearch document for the 'movies' index.
 *
 * <p>The index mapping (settings + analyzers) is managed externally via
 * {@code elasticsearch/movies-index.json} and applied by
 * {@link com.elastic.moviesbook.config.ElasticsearchIndexInitializer} at startup.
 *
 * <p>Field annotations here must mirror the JSON mapping:
 * <ul>
 *   <li>{@code title}      — text, analyzed with {@code hindi_analyzer}</li>
 *   <li>{@code genre}      — keyword (exact match / aggregation)</li>
 *   <li>{@code language}   — keyword (filter by "hindi", "english", etc.)</li>
 *   <li>{@code rating}     — float (range queries)</li>
 *   <li>{@code releaseDate}— date (weekend range queries)</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)  // Spring Data ES stores a _class field; ignore it during low-level client deserialization
@Document(indexName = "movies", createIndex = false)  // Index created via JSON mapping; not auto-created
public class Movie {

    @Id
    private String id;

    /** Movie title. Analyzed using hindi_analyzer for regional titles. */
    @Field(type = FieldType.Text, analyzer = "hindi_analyzer", searchAnalyzer = "hindi_search_analyzer")
    private String title;

    /** Director's full name. */
    @Field(type = FieldType.Text, analyzer = "standard")
    private String director;

    /** List of cast members. Multi-value text field. */
    @Field(type = FieldType.Text, analyzer = "standard")
    private List<String> cast;

    /**
     * Genre — stored as keyword for exact-match filtering and aggregation.
     * Examples: "Action", "Drama", "Comedy", "Thriller"
     */
    @Field(type = FieldType.Keyword)
    private String genre;

    /**
     * Language — keyword field used for language-based filtering.
     * Examples: "hindi", "english", "tamil", "telugu"
     */
    @Field(type = FieldType.Keyword)
    private String language;

    /** IMDb-style rating on a 0–10 scale. */
    @Field(type = FieldType.Float)
    private Float rating;

    /**
     * Theatrical release date.
     * Used for date-range queries (e.g., "movies this weekend").
     */
    @Field(type = FieldType.Date, format = DateFormat.year_month_day)
    private LocalDate releaseDate;
}
