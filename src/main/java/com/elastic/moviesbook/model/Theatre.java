package com.elastic.moviesbook.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.GeoPointField;
import org.springframework.data.elasticsearch.core.geo.GeoPoint;

import java.util.List;

/**
 * Elasticsearch document for the 'theatres' index.
 *
 * <p>Key design decisions:
 * <ul>
 *   <li>{@code geoLocation} uses Spring Data's {@link GeoPoint} which maps to ES
 *       {@code geo_point} type — enabling {@code geo_distance} queries.</li>
 *   <li>{@code amenities} is a multi-valued {@code keyword} list (e.g., IMAX, Dolby, 4DX)
 *       allowing term-filter queries: "amenities = IMAX".</li>
 *   <li>{@code city} is a {@code keyword} for fast exact-match city filtering.</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Document(indexName = "theatres", createIndex = false)
public class Theatre {

    @Id
    private String id;

    /** Theatre name — full-text searchable. */
    @Field(type = FieldType.Text, analyzer = "standard")
    private String name;

    /**
     * City — stored as keyword for exact-match filtering.
     * Examples: "Mumbai", "Delhi", "Bengaluru"
     */
    @Field(type = FieldType.Keyword)
    private String city;

    /** Full street address — full-text searchable. */
    @Field(type = FieldType.Text, analyzer = "standard")
    private String address;

    /**
     * List of amenities offered by the theatre.
     * Stored as keyword for exact-match / term queries.
     * Examples: "IMAX", "Dolby Atmos", "4DX", "Recliner", "Food Court"
     */
    @Field(type = FieldType.Keyword)
    private List<String> amenities;

    /**
     * Geo-coordinates of the theatre.
     * Mapped to ES {@code geo_point} type, enabling:
     * <ul>
     *   <li>{@code geo_distance} filter (e.g., theatres within 5km)</li>
     *   <li>{@code geo_bounding_box} queries</li>
     * </ul>
     *
     * <p>GeoPoint stores lat/lon as double fields internally.
     */
    @GeoPointField
    private GeoPoint geoLocation;
}
