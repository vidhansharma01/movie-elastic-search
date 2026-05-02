const endpoints = {
    movie: document.querySelector("#movieEndpoint"),
    filter: document.querySelector("#filterEndpoint"),
    theatre: document.querySelector("#theatreEndpoint")
};

const cityCoordinates = {
    Mumbai: { lat: 19.0760, lon: 72.8777 },
    Delhi: { lat: 28.6139, lon: 77.2090 },
    Bengaluru: { lat: 12.9716, lon: 77.5946 }
};

const state = {
    lastTheatreAction: "name"
};

const results = document.querySelector("#results");
const statusText = document.querySelector("#status");
const resultCount = document.querySelector("#resultCount");
const resultsTitle = document.querySelector("#resultsTitle");
const resultsShell = document.querySelector(".results-shell");

const qs = (selector) => document.querySelector(selector);
const encode = (value) => encodeURIComponent(value.trim());

function setBusy(isBusy) {
    resultsShell.setAttribute("aria-busy", String(isBusy));
    if (!isBusy) {
        return;
    }

    results.innerHTML = Array.from({ length: 6 }, () => '<div class="loading-card"></div>').join("");
    resultCount.textContent = "Searching";
}

function setStatus(message) {
    statusText.textContent = message;
}

function updateResultHeader(title, count) {
    resultsTitle.textContent = title;
    resultCount.textContent = `${count} found`;
}

function activePanelTitle() {
    return document.querySelector(".panel.is-active")?.dataset.title || "Results";
}

async function fetchJson(path, title) {
    setBusy(true);
    setStatus(`Calling ${path}`);

    try {
        const response = await fetch(path, { headers: { Accept: "application/json" } });
        if (!response.ok) {
            throw new Error(`Request failed with HTTP ${response.status}`);
        }

        const payload = await response.json();
        const items = Array.isArray(payload) ? payload : [];
        renderResults(items, title);
        setStatus(items.length ? `Loaded ${items.length} result${items.length === 1 ? "" : "s"} from Elasticsearch.` : "No matching records were returned.");
    } catch (error) {
        renderError(error, path);
    } finally {
        setBusy(false);
    }
}

function renderError(error, path) {
    updateResultHeader(activePanelTitle(), 0);
    results.innerHTML = `
        <div class="error-state">
            <strong>Could not load results.</strong>
            <p>${escapeHtml(error.message)}</p>
            <p>Check that Spring Boot is running on port 8080 and Elasticsearch is reachable.</p>
            <code>${escapeHtml(path)}</code>
        </div>
    `;
    setStatus("Search request failed.");
}

function renderResults(items, title) {
    updateResultHeader(title, items.length);

    if (!items.length) {
        results.innerHTML = '<div class="empty-state">No results yet. Try a broader query or a different city.</div>';
        return;
    }

    results.innerHTML = items.map((item) => item.name ? theatreCard(item) : movieCard(item)).join("");
}

function movieCard(movie) {
    const genreClass = (movie.genre || "").toLowerCase();
    const cast = Array.isArray(movie.cast) ? movie.cast.join(", ") : "Cast unavailable";
    const rating = Number.isFinite(movie.rating) ? movie.rating.toFixed(1) : movie.rating;

    return `
        <article class="result-card">
            <div class="poster ${escapeHtml(genreClass)}">
                <strong>${escapeHtml(movie.title || "Untitled movie")}</strong>
            </div>
            <div class="card-body">
                <div class="meta">
                    ${movie.genre ? `<span class="pill">${escapeHtml(movie.genre)}</span>` : ""}
                    ${movie.language ? `<span class="pill">${escapeHtml(movie.language)}</span>` : ""}
                    ${rating ? `<span class="pill rating">${escapeHtml(String(rating))}</span>` : ""}
                </div>
                <p><strong>Director:</strong> ${escapeHtml(movie.director || "Unknown")}</p>
                <p><strong>Cast:</strong> ${escapeHtml(cast)}</p>
                <p><strong>Release:</strong> ${escapeHtml(movie.releaseDate || "TBA")}</p>
            </div>
        </article>
    `;
}

function theatreCard(theatre) {
    const amenities = Array.isArray(theatre.amenities) ? theatre.amenities : [];
    const lat = theatre.geoLocation?.lat ?? theatre.geoLocation?.latitude;
    const lon = theatre.geoLocation?.lon ?? theatre.geoLocation?.longitude;

    return `
        <article class="result-card">
            <div class="poster theatre">
                <strong>${escapeHtml(theatre.name || "Theatre")}</strong>
            </div>
            <div class="card-body">
                <div class="meta">
                    ${theatre.city ? `<span class="pill">${escapeHtml(theatre.city)}</span>` : ""}
                    ${amenities.slice(0, 3).map((item) => `<span class="pill">${escapeHtml(item)}</span>`).join("")}
                </div>
                <p>${escapeHtml(theatre.address || "Address unavailable")}</p>
                ${lat && lon ? `<p><strong>Geo:</strong> ${escapeHtml(Number(lat).toFixed(4))}, ${escapeHtml(Number(lon).toFixed(4))}</p>` : ""}
            </div>
        </article>
    `;
}

function escapeHtml(value) {
    return String(value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function moviePath() {
    const query = qs("#movieQuery").value || "Avengers";
    return `/api/movies/search?q=${encode(query)}`;
}

function filterPath() {
    const lang = qs("#language").value;
    const genre = qs("#genre").value;
    const minRating = qs("#minRating").value;
    const from = qs("#fromDate").value;
    const to = qs("#toDate").value;
    return `/api/movies/search/filter?lang=${encode(lang)}&genre=${encode(genre)}&minRating=${encode(minRating)}&from=${encode(from)}&to=${encode(to)}`;
}

function theatreNamePath() {
    const name = qs("#theatreName").value;
    const city = qs("#theatreCity").value;
    const params = new URLSearchParams();

    if (name.trim()) params.set("name", name.trim());
    if (city.trim()) params.set("city", city.trim());

    return `/api/theatres/search?${params.toString()}`;
}

function nearbyPath() {
    const params = new URLSearchParams({
        lat: qs("#latitude").value,
        lon: qs("#longitude").value,
        distance: qs("#distance").value
    });
    const amenity = qs("#amenity").value;

    if (amenity) params.set("amenity", amenity);

    return `/api/theatres/search/nearby?${params.toString()}`;
}

function syncEndpoints() {
    endpoints.movie.textContent = moviePath();
    endpoints.filter.textContent = filterPath();
    endpoints.theatre.textContent = state.lastTheatreAction === "nearby" ? nearbyPath() : theatreNamePath();
}

function setCity(city) {
    qs("#theatreCity").value = city;
    const coords = cityCoordinates[city];
    if (coords) {
        qs("#latitude").value = coords.lat.toFixed(4);
        qs("#longitude").value = coords.lon.toFixed(4);
    }
    syncEndpoints();
}

document.querySelectorAll(".tab").forEach((tab) => {
    tab.addEventListener("click", () => {
        document.querySelectorAll(".tab").forEach((item) => {
            item.classList.toggle("is-active", item === tab);
            item.setAttribute("aria-selected", String(item === tab));
        });
        document.querySelectorAll(".panel").forEach((panel) => {
            panel.classList.toggle("is-active", panel.id === tab.dataset.panel);
        });
        resultsTitle.textContent = activePanelTitle();
    });
});

qs("#moviesPanel").addEventListener("submit", (event) => {
    event.preventDefault();
    syncEndpoints();
    fetchJson(moviePath(), "Movie Search");
});

qs("#filtersPanel").addEventListener("submit", (event) => {
    event.preventDefault();
    syncEndpoints();
    fetchJson(filterPath(), "Movie Filters");
});

qs("#theatresPanel").addEventListener("submit", (event) => {
    event.preventDefault();
    state.lastTheatreAction = event.submitter?.dataset.theatreAction || state.lastTheatreAction;
    syncEndpoints();
    fetchJson(state.lastTheatreAction === "nearby" ? nearbyPath() : theatreNamePath(), "Theatre Search");
});

qs("#globalCity").addEventListener("change", (event) => setCity(event.target.value));
qs("#theatreCity").addEventListener("change", (event) => {
    qs("#globalCity").value = event.target.value;
    setCity(event.target.value);
});

qs("#minRating").addEventListener("input", (event) => {
    qs("#ratingValue").textContent = Number(event.target.value).toFixed(1);
    syncEndpoints();
});

document.querySelectorAll("input, select").forEach((field) => {
    field.addEventListener("input", syncEndpoints);
    field.addEventListener("change", syncEndpoints);
});

syncEndpoints();
fetchJson(moviePath(), "Movie Search");
