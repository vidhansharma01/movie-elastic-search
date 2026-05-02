package com.elastic.moviesbook.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.elasticsearch.repository.config.EnableElasticsearchRepositories;

/**
 * Elasticsearch client configuration.
 *
 * <p>Spring Boot auto-configures a {@code ReactiveElasticsearchClient} and
 * {@code ElasticsearchTemplate} via {@code spring-boot-starter-data-elasticsearch}.
 * This class additionally exposes the <strong>typed synchronous</strong>
 * {@link ElasticsearchClient} (Java API Client) as a Spring bean for use in
 * service classes that need fine-grained query building.
 *
 * <p>The low-level {@link RestClient} is built manually here to share the
 * same host/port configuration defined in {@code application.yaml}.
 */
@Configuration
@EnableElasticsearchRepositories(basePackages = "com.elastic.moviesbook.repository")
public class ElasticsearchConfig {

    @Value("${spring.elasticsearch.uris:http://localhost:9200}")
    private String elasticsearchUri;

    /**
     * Typed Java API Client — used in service layer for complex queries.
     *
     * <p>This client is separate from the Spring Data {@code ElasticsearchTemplate}
     * but points to the same cluster.
     */
    @Bean
    public ElasticsearchClient elasticsearchClient() {
        // Parse host and port from the configured URI
        String uri = elasticsearchUri.replace("http://", "").replace("https://", "");
        String host = uri.contains(":") ? uri.split(":")[0] : uri;
        int port = uri.contains(":") ? Integer.parseInt(uri.split(":")[1]) : 9200;

        RestClient restClient = RestClient.builder(
                new HttpHost(host, port, "http")
        ).build();

        // Register JavaTimeModule so LocalDate (and other java.time types) are
        // serialized/deserialized as ISO strings rather than timestamps.
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        RestClientTransport transport = new RestClientTransport(
                restClient,
                new JacksonJsonpMapper(mapper)
        );

        return new ElasticsearchClient(transport);
    }
}
