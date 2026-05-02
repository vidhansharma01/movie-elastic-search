package com.elastic.moviesbook.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * Initializes Elasticsearch indices at application startup.
 *
 * <p>Reads complete mapping JSON files from {@code resources/elasticsearch/}
 * and creates the indices if they do not already exist.
 * This is <strong>idempotent</strong> — safe to run on every startup.
 *
 * <p>Using external JSON mappings (instead of Spring Data annotations) is
 * intentional: it gives full control over analyzer settings, which cannot
 * be expressed via Spring Data's annotation-based mapping API.
 *
 * <p><b>Indices managed:</b>
 * <ul>
 *   <li>{@code movies}   — with custom Hindi analyzer</li>
 *   <li>{@code theatres} — with geo_point mapping</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ElasticsearchIndexInitializer {

    private final ElasticsearchClient elasticsearchClient;

    private static final String MOVIES_INDEX    = "movies";
    private static final String THEATRES_INDEX  = "theatres";

    @PostConstruct
    public void initializeIndices() {
        log.info("Initializing Elasticsearch indices...");
        createIndexIfNotExists(MOVIES_INDEX,   "elasticsearch/movies-index.json");
        createIndexIfNotExists(THEATRES_INDEX, "elasticsearch/theatres-index.json");
        log.info("Elasticsearch index initialization complete.");
    }

    /**
     * Creates an index if it doesn't already exist, applying settings and mappings
     * from the provided classpath JSON resource.
     *
     * @param indexName    Name of the Elasticsearch index
     * @param mappingFile  Classpath path to the mapping JSON file
     */
    private void createIndexIfNotExists(String indexName, String mappingFile) {
        try {
            boolean exists = elasticsearchClient.indices()
                    .exists(ExistsRequest.of(r -> r.index(indexName)))
                    .value();

            if (exists) {
                log.info("Index '{}' already exists — skipping creation.", indexName);
                return;
            }

            log.info("Creating index '{}' from mapping file: {}", indexName, mappingFile);

            InputStream mappingStream = new ClassPathResource(mappingFile).getInputStream();

            elasticsearchClient.indices().create(
                    CreateIndexRequest.of(r -> r
                            .index(indexName)
                            .withJson(mappingStream)
                    )
            );

            log.info("Successfully created index '{}'.", indexName);

        } catch (Exception e) {
            log.error("Failed to create index '{}': {}", indexName, e.getMessage(), e);
            throw new IllegalStateException("Elasticsearch index initialization failed for: " + indexName, e);
        }
    }
}
