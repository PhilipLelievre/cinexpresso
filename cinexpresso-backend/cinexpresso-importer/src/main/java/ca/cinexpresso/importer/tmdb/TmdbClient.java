package ca.cinexpresso.importer.tmdb;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.tmdb.dto.TmdbCountryDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbGenreDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbGenreListDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbLanguageDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbCreditsResponse;
import ca.cinexpresso.importer.tmdb.dto.TmdbPersonDetailsDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbPopularPageDto;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// TmdbClient : Client HTTP pour interagir avec l’API REST de The Movie Database (TMDB).
//
// Responsabilités :
// 	- Construire les URLs des endpoints TMDB (authentification via api_key).
//	- Effectuer les requêtes HTTP synchrones (GET) à l’aide de java.net.http.HttpClient. 
//	- Désérialiser les réponses JSON vers des DTOs Java (Tmdb*Dto) à l’aide de Jackson.
//  - Fournir une interface simple et typée pour les services d’importation (movies, credits, people, config, etc.).
//
// Portée / intention :
// - Cette classe NE contient aucune logique métier.
// - Elle n’écrit PAS en base de données.
// - Elle ne fait QUE : appel API + parsing JSON → DTO.
//
// Gestion des erreurs / exceptions :
// - La majorité des endpoints lèvent une IOException si le status HTTP != 200
// - Certains endpoints critiques (ex: fetchPersonById) lèvent une TmdbHttpException, incluant le status HTTP et le header Retry-After 
//	 (utile pour la gestion du rate limiting).
//
// Notes :
//  - La logique de retry, backoff, parallélisme et rate limiting est volontairement déléguée aux couches supérieures (services / CLI batch).
//  - Appels synchrones (blocking) : le contrôle du parallélisme est géré à l’extérieur (ExecutorService dans les importers batch).

public class TmdbClient {

	// Variables pour la connection à l'API TMDB
    private final String apiKey;
    private final String baseUrl;

    // HttpClient : Client HTTP Java
    // ObjectMapper : pour mapper le JSON -> DTO
    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    
    public TmdbClient(Config config) {
        this.apiKey = config.tmdbApiKey();
        this.baseUrl = config.tmdbUrl();

        this.httpClient = HttpClient.newHttpClient();

        // FAIL_ON_UNKNOWN_PROPERTIES : pour ne pas casser le parsing si jamais TMDB ajoute des nouveaux champs
        this.mapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }
    
	// ------------------------------------------------------------
    // Fetch Movie by ID : Encapsule la réponse Tmdb vers un dto TmdbMovieDto.
    // Endpoint : GET /movie/{id}
    // 			  -> https://api.themoviedb.org/3/movie/550?api_key=NOTRE_API_KEY&language=en-US
    // Champs JSON : adult, backdrop_path, belongs_to_collection, budget, genres, homepage, id, imdb_id, origin_country,
    //				 original_language, original_title, overview, popularity, poster_path, production_companies, production_countries,
    //				 release_date, revenue, runtime, spoken_languages, status, tagline, title, video, vote_average, vote_count
	// ------------------------------------------------------------
    public TmdbMovieDto fetchMovieById(int tmdbId, String language)
            throws IOException, InterruptedException {

        String lang = (language == null || language.isBlank()) ? "en-US" : language;

        Map<String, String> params = new HashMap<>();
        params.put("language", lang);
        params.put("append_to_response", "videos");

        return get("/movie/" + tmdbId, params, TmdbMovieDto.class);
    }

	// ------------------------------------------------------------
    // Fetch Configuration Countries : Recevoir les countries possibles (pour un preload).
    // 								   La réponse Tmdb est encapsulée vers une liste de DTOs TmdbCountryDto.
    // Format : ISO 3166-1
    // Endpoint : GET /configuration/countries
    // 			  -> https://api.themoviedb.org/3/configuration/countries?api_key=NOTRE_API_KEY
    // Champs JSON : iso_3166_1, english_name, native_name
	// ------------------------------------------------------------
    public List<TmdbCountryDto> fetchConfigurationCountries()
            throws IOException, InterruptedException {

        return getList("/configuration/countries", TmdbCountryDto.class);
    }
    
	// ------------------------------------------------------------
    // Fetch Configuration Languages : Recevoir les languages possibles (pour un preload).
    //	   							   La réponse Tmdb est encapsulée vers une liste de DTOs TmdbLanguageDto.
    // Format : ISO 639-1
    // Endpoint : GET /configuration/languages
    // 			  -> https://api.themoviedb.org/3/configuration/languages?api_key=NOTRE_API_KEY
    // Champs JSON : iso_639_1, english_name, name
	// ------------------------------------------------------------
    public List<TmdbLanguageDto> fetchConfigurationLanguages()
            throws IOException, InterruptedException {

        return getList("/configuration/languages", TmdbLanguageDto.class);
    }
    
	// ------------------------------------------------------------
    // Fetch Movie Genres : Recevoir les genres possibles (pour un preload).
    //						La réponse Tmdb est encapsulée vers une liste de DTOs TmdbGenreDto.
    // Endpoint : GET /genre/movie/list
    //			  -> https://api.themoviedb.org/3/genre/movie/list?api_key=NOTRE_API_KEY&language=en-US
    // Champs JSON : id, name
	// ------------------------------------------------------------
    public List<TmdbGenreDto> fetchMovieGenres(String language)
            throws IOException, InterruptedException {

        String lang = (language == null || language.isBlank()) ? "en-US" : language;

        Map<String, String> params = new HashMap<>();
        params.put("language", lang);

        TmdbGenreListDto wrapper = get("/genre/movie/list", params, TmdbGenreListDto.class);
        return wrapper.getGenres();
    }
    
	// ------------------------------------------------------------
    // Fetch Credits : Recevoir les crédits pour un film donnée (tmdb movie id).
    //				   La réponse est encapsulée vers un dto TmdbCreditsResponse.
    // Endpoint : GET /movie/{id}/credits
    // 			  -> https://api.themoviedb.org/3/movie/550/credits?api_key=NOTRE_API_KEY&language=en-US
    // Champs : id, cast, crew
	// ------------------------------------------------------------
    public TmdbCreditsResponse fetchCredits(int tmdbMovieId)
            throws IOException, InterruptedException {

        return get("/movie/" + tmdbMovieId + "/credits", null, TmdbCreditsResponse.class);
    }
    
	// ------------------------------------------------------------
    // Fetch Person (by ID) : réponse encapsulée dans un dto TmdbPersonDetailsDto.
    // Endpoint : GET /person/{id}
    //			  -> https://api.themoviedb.org/3/person/287?api_key=NOTRE_API_KEY&language=en-US
    // Champs : adult, also_known_as, biography, birthday, deathday, gender, homepage, id, imdb_id, known_for_department,
    //			name, place_of_birth, popularity, profile_path
	// ------------------------------------------------------------
    public TmdbPersonDetailsDto fetchPersonById(int tmdbPersonId, String locale)
            throws IOException, InterruptedException, ca.cinexpresso.importer.tmdb.TmdbHttpException {

        String loc = (locale == null || locale.isBlank()) ? "en-US" : locale;

        String url = baseUrl +
                "/person/" + tmdbPersonId +
                "?api_key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8) +
                "&language=" + URLEncoder.encode(loc, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .header("Accept", "application/json")
                .build();

        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            Long retryAfter = null;
            String ra = response.headers().firstValue("Retry-After").orElse(null);
            if (ra != null) {
                try { retryAfter = Long.parseLong(ra.trim()); } catch (NumberFormatException ignored) {}
            }

            throw new ca.cinexpresso.importer.tmdb.TmdbHttpException(
                    response.statusCode(),
                    "TMDb returned status " + response.statusCode() +
                            " for URL: " + url + "\nBody: " + response.body(),
                    retryAfter
            );
        }


        return mapper.readValue(response.body(), TmdbPersonDetailsDto.class);
    }
    
	// ------------------------------------------------------------
    // Get Popular Movies : Fetch les pages de films les plus populaire vers un dto TmdbPopularPageDto.
    // Endpoint : /movie/popular
    // 			  -> https://api.themoviedb.org/3/movie/popular?api_key=NOTRE_API_KEY&language=en-US&page=1
    //				 https://api.themoviedb.org/3/movie/popular?api_key=NOTRE_API_KEY&language=en-US&region=US&page=1
    // Champs JSON : page, results, total_pages, total_results
	// ------------------------------------------------------------
    public TmdbPopularPageDto getPopularMovies(int page, String language, String region)
            throws IOException, InterruptedException {

        int p = (page <= 0) ? 1 : page;
        String lang = (language == null || language.isBlank()) ? "en-US" : language;

        Map<String, String> params = new HashMap<>();
        params.put("page", String.valueOf(p));
        params.put("language", lang);
        params.put("region", region);

        return get("/movie/popular", params, TmdbPopularPageDto.class);
    }
    
    public TmdbPopularPageDto getPopularMovies(int page, String language)
            throws IOException, InterruptedException {
        return this.getPopularMovies(page, language, null);
    }
    
    // ------------------------------------------------------------
    // Discover Movies : Récupère une page de films via l’endpoint Discover TMDB avec tri et filtres configurables.
    // 
    // Endpoint : GET /discover/movie
    // Exemple :
    // 	- sort_by=vote_count.desc  -> films les plus votés
    //	- sort_by=popularity.desc  -> films tendance
    //
    // Utilisé principalement pour les imports batch basés sur des critères personnalisés plutôt que sur les 
    // listes prédéfinies TMDB (popular, top rated).
    // ------------------------------------------------------------
    public TmdbPopularPageDto discoverMovies(int page, String locale, String sortBy)
            throws IOException, InterruptedException {

        int p = (page <= 0) ? 1 : page;
        String lang = (locale == null || locale.isBlank()) ? "en-US" : locale;

        Map<String, String> params = new HashMap<>();
        params.put("page", String.valueOf(p));
        params.put("language", lang);
        params.put("sort_by", sortBy);

        return get("/discover/movie", params, TmdbPopularPageDto.class);
    }
    
	
    // ------------------------------------------------------------
    // Get : Helper qui exécute une requête GET sur un endpoint TMDB et désérialise 
    //		 la réponse JSON vers le type demandé.
 	// ------------------------------------------------------------
    private <T> T get(String path, Map<String, String> params, Class<T> responseType)
            throws IOException, InterruptedException {

        StringBuilder url = new StringBuilder(baseUrl)
                .append(path)
                .append("?api_key=")
                .append(URLEncoder.encode(apiKey, StandardCharsets.UTF_8));

        if (params != null) {
            for (Map.Entry<String, String> e : params.entrySet()) {
                String value = e.getValue();
                if (value == null || value.isBlank()) continue;

                url.append("&")
                   .append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8))
                   .append("=")
                   .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url.toString()))
                .GET()
                .header("Accept", "application/json")
                .build();

        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException(
                    "TMDb returned status " + response.statusCode() +
                    " for URL: " + url + "\nBody: " + response.body()
            );
        }

        return mapper.readValue(response.body(), responseType);
    }
    
    // ------------------------------------------------------------
    // Get List : Helper qui exécute une requête GET sur un endpoint TMDB retournant 
    //			  directement un tableau JSON, puis le mappe vers une liste typée.
    // ------------------------------------------------------------
    private <T> List<T> getList(String path, Class<T> elementType)
            throws IOException, InterruptedException {

        String url = baseUrl +
                path +
                "?api_key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .header("Accept", "application/json")
                .build();

        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException(
                    "TMDb returned status " + response.statusCode() +
                    " for URL: " + url + "\nBody: " + response.body()
            );
        }

        return mapper.readValue(
                response.body(),
                mapper.getTypeFactory().constructCollectionType(List.class, elementType)
        );
    }

}
