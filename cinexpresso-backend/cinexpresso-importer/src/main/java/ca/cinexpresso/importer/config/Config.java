package ca.cinexpresso.importer.config;

import io.github.cdimascio.dotenv.Dotenv;

// Config : gestion centralisée de la configuration applicative.
//
// Rôle :
//	- Charge les variables d’environnement via un fichier .env (Dotenv).
//	- Fournit un point d’accès unique aux paramètres sensibles (DB, API keys).
//	- Sert de couche d’abstraction entre l’application et l’environnement.
//
// Conventions :
//	- Implémenté en Singleton (une seule instance globale).
//	- Fallback automatique vers System.getenv(...) si la clé n’est pas trouvée dans .env.
//	- Lance une exception si une clé requise est absente.
//
// Objectif :
//	- Éviter le hardcoding de secrets.
//	- Centraliser et sécuriser l’accès à la configuration.

public final class Config {

	// Instance unique (pattern Singleton).
    private static Config instance;
    
    // Instance Dotenv responsable du chargement des variables depuis le fichier .env à la racine du projet.
    private final Dotenv dotenv;

    // ------------------------------------------------------------
    // Constructeur privé (Singleton).
    // - Charge les variables depuis ./ .env.
    // - ignoreIfMalformed / ignoreIfMissing permettent d’éviter un crash si le fichier est absent ou partiellement 
    //	 invalide.
    // ------------------------------------------------------------
    private Config() {
        dotenv = Dotenv.configure()
                .directory("./")
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();
    }

	// ------------------------------------------------------------
    // Get Instance : Retourne l’unique instance Config. Initialise l’instance à la première utilisation 
    //				  (lazy initialization).
	// ------------------------------------------------------------
    public static Config getInstance() {
        if (instance == null) {
            instance = new Config();
        }
        return instance;
    }

	// ------------------------------------------------------------
    // Get : Récupère une variable de configuration par clé.
    //
    // Ordre de résolution :
    //  1. Fichier .env
    //  2. Variables système (System.getenv)
    //
    // Notes :
    //  - Lance IllegalStateException si la clé est absente.
    //  - Garantit que les paramètres critiques sont explicitement définis.
	// ------------------------------------------------------------
    public String get(String key) {
        String value = dotenv.get(key);
        if (value == null) value = System.getenv(key);
        if (value == null) throw new IllegalStateException("Missing config key: " + key);
        return value;
    }

    // Getters typés pour les clés critiques.
    // Permettent d’éviter les erreurs de typo et centralisent les noms des variables.
    public String tmdbApiKey() { return get("TMDB_API_KEY"); }
    public String dbHost()     { return get("DB_HOST"); }
    public String dbPort()     { return get("DB_PORT"); }
    public String dbName()     { return get("DB_NAME"); }
    public String dbUser()     { return get("DB_USER"); }
    public String dbPass()     { return get("DB_PASS"); }
    public String tmdbUrl()    { return get("TMDB_BASE_URL"); }
    public String dbUrl()	   { return get("DB_URL");  }
}
