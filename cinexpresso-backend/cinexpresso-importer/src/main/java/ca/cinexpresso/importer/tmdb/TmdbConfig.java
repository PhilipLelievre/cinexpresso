package ca.cinexpresso.importer.tmdb;

import java.util.Objects;

// TmdbConfig : Objet de configuration immutable pour l’accès à l’API TMDB.
//
// Responsabilités :
//  - Centraliser les paramètres nécessaires à la connexion TMDB (apiKey + baseUrl).
//
// Portée / Intention :
//  - Classe purement configurationnelle (pas d’appel HTTP, pas de logique métier).
//  - Immutable (final + champs finals) -> thread-safe.
//  - Conçue pour être injectée dans TmdbClient.
//
// Notes :
//  - DEFAULT_BASE_URL pointe vers l’API TMDB v3.

public final class TmdbConfig {

    private static final String DEFAULT_BASE_URL = "https://api.themoviedb.org/3";

    // apiKey (obligatoire) : Clée d'API TMDB.
    // baseUrl : "https://api.themoviedb.org/3" par défaut
    private final String apiKey;
    private final String baseUrl;

    public TmdbConfig(String apiKey, String baseUrl) {
        this.apiKey = Objects.requireNonNull(apiKey, "apiKey ne doit pas être null");
        this.baseUrl = (baseUrl == null || baseUrl.isBlank()) ? DEFAULT_BASE_URL : baseUrl;
    }

	// ------------------------------------------------------------
    // From Env : Récupère la clé TMDB depuis la variable d'environnement TMDB_API_KEY.
    // But : Simplifier l’initialisation dans les environnements locaux/serveur.
	// ------------------------------------------------------------
    public static TmdbConfig fromEnv() {
        String apiKey = System.getenv("TMDB_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("""
                TMDB_API_KEY n'est pas défini dans les variables d'environnement.
                -> Aller sur https://www.themoviedb.org/ -> ton compte -> settings -> API
                -> crée une clé v3 et mets-la dans TMDB_API_KEY.
                """);
        }
        return new TmdbConfig(apiKey, DEFAULT_BASE_URL);
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }
}

