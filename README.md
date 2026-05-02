# Moviesbook - BookMyShow Elasticsearch Demo

Moviesbook is a Spring Boot application that demonstrates a BookMyShow-style search experience backed by Elasticsearch. It includes REST APIs and a vanilla HTML/CSS/JavaScript UI for searching movies, filtering movie listings, and finding theatres by city, amenity, or geo-distance.

## Features

- Movie full-text search by title, actor, or director.
- Prefix-friendly title lookup, for example `Open` returns `Oppenheimer` and `gadar` returns `Gadar 2`.
- Relevance tuning to avoid noisy fuzzy matches such as `Animal` matching `Anil Sharma`.
- Combined movie filters for language, genre, minimum rating, and release date range.
- Theatre search by brand/name and city.
- Nearby theatre search using Elasticsearch `geo_point` and `geo_distance`.
- Static BookMyShow-style UI served from Spring Boot at `/`.
- Automatic Elasticsearch index creation from JSON mappings.
- Sample movie and theatre data loaded at startup.

## Tech Stack

- Java 17
- Spring Boot 3.3.5
- Spring Web
- Spring Data Elasticsearch
- Elasticsearch Java API Client
- Lombok
- Vanilla HTML, CSS, and JavaScript
- Docker Compose for local Elasticsearch and Kibana

## Project Structure

```text
src/main/java/com/elastic/moviesbook
  config/        Elasticsearch config, index creation, sample data loader
  controller/    Movie and theatre REST APIs
  model/         Elasticsearch document models
  repository/    Spring Data Elasticsearch repositories
  service/       Elasticsearch query construction and search logic

src/main/resources
  elasticsearch/ JSON index mappings
  static/        UI files served by Spring Boot
  application.yaml
```

## Prerequisites

- Java 17
- Docker Desktop, for Elasticsearch and Kibana
- Maven is optional because the project includes Maven Wrapper scripts

## Run Locally

Start Elasticsearch and Kibana:

```powershell
docker compose up -d
```

Verify Elasticsearch:

```powershell
Invoke-WebRequest -UseBasicParsing http://localhost:9200
```

Run the Spring Boot application:

```powershell
.\mvnw.cmd spring-boot:run
```

Open the UI:

```text
http://localhost:8080/
```

Kibana is available at:

```text
http://localhost:5601/
```

## Run Tests

```powershell
.\mvnw.cmd test
```

The tests load the Spring context and require Elasticsearch to be available at `http://localhost:9200`.

## Configuration

The app connects to Elasticsearch using `src/main/resources/application.yaml`:

```yaml
spring:
  elasticsearch:
    uris: http://localhost:9200

server:
  port: 8080
```

Local Docker Compose disables Elasticsearch security for learning/demo use:

```yaml
xpack.security.enabled=false
```

Do not use this setting for production.

## UI

The UI is served from:

```text
src/main/resources/static
```

It has three main tabs:

- `Movies`: search by movie title, actor, or director.
- `Filters`: apply language, genre, rating, and release date filters in one request.
- `Theatres`: search theatres by name/city or nearby geo-distance.

## API Examples

### Movie Search

Search movies by title, actor, or director:

```http
GET /api/movies/search?q=Avengers
```

Examples:

```http
GET /api/movies/search?q=Open
GET /api/movies/search?q=gadar
GET /api/movies/search?q=Animal
GET /api/movies/search?q=Shah%20Rukh%20Khan
```

### Combined Movie Filters

Apply language, genre, rating, and release date range together:

```http
GET /api/movies/search/filter?lang=hindi&genre=Action&minRating=5&from=2023-01-01&to=2023-12-31
```

### Language And Date Search

```http
GET /api/movies/search/language?lang=hindi&from=2023-01-01&to=2023-12-31
```

### Genre And Rating Search

```http
GET /api/movies/search/genre?genre=Action&minRating=7
```

### Title Search

```http
GET /api/movies/search/title?q=Gadar&language=hindi
```

### Theatre Search

Search by theatre brand/name and city:

```http
GET /api/theatres/search?name=PVR&city=Mumbai
```

Search nearby theatres:

```http
GET /api/theatres/search/nearby?lat=19.0760&lon=72.8777&distance=10
```

Search nearby theatres with an amenity:

```http
GET /api/theatres/search/nearby?lat=19.0760&lon=72.8777&distance=10&amenity=IMAX
```

## Sample Data

Movies include:

- Avengers: Endgame
- Avengers: Infinity War
- Dangal
- Gadar 2
- Pathaan
- Animal
- Oppenheimer
- Jawan

Theatres include sample PVR, INOX, and Cinepolis locations in Mumbai, Delhi, and Bengaluru.

## Elasticsearch Notes

The app creates these indices at startup if they do not already exist:

- `movies`
- `theatres`

Mappings are defined in:

```text
src/main/resources/elasticsearch/movies-index.json
src/main/resources/elasticsearch/theatres-index.json
```

Important mapping choices:

- `movies.title` is text with custom Hindi analyzers and keyword/English subfields.
- `movies.genre` and `movies.language` are keywords for filtering.
- `movies.rating` is a float for range filters.
- `movies.releaseDate` is a date field.
- `theatres.geoLocation` is a `geo_point` for geo-distance queries.
- `theatres.amenities` is a keyword list for exact amenity filters.

## Troubleshooting

If the app fails to start, confirm Elasticsearch is running:

```powershell
docker compose ps
Invoke-WebRequest -UseBasicParsing http://localhost:9200
```

If search results look stale, restart the Spring Boot app. The sample movie loader upserts the demo movie records on startup.

If port `8080` is already in use, change `server.port` in `application.yaml`.

If port `9200` is already in use, stop the conflicting Elasticsearch process or update both Docker Compose and `application.yaml`.
