package com.elastic.moviesbook.repository;

import com.elastic.moviesbook.model.Theatre;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data Elasticsearch repository for Theatre documents.
 *
 * <p>Geo-distance queries require the low-level {@code ElasticsearchClient}
 * and are implemented in {@link com.elastic.moviesbook.service.TheatreSearchService}.
 */
@Repository
public interface TheatreRepository extends ElasticsearchRepository<Theatre, String> {

    /**
     * Find theatres in a specific city (exact keyword match).
     */
    List<Theatre> findByCity(String city);

    /**
     * Find theatres that offer a specific amenity.
     * ES resolves this as a {@code term} query on the {@code amenities} keyword array.
     */
    List<Theatre> findByAmenities(String amenity);
}
