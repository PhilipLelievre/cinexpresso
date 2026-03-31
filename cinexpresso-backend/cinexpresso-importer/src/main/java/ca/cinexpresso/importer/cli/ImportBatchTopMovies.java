package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.repository.*;
import ca.cinexpresso.importer.services.BatchMovieImportResult;
import ca.cinexpresso.importer.services.BatchMovieImportService;
import ca.cinexpresso.importer.services.MovieGraphImportService;
import ca.cinexpresso.importer.services.MovieIdFetchService;
import ca.cinexpresso.importer.services.ReferenceDataPrewarmService;
import ca.cinexpresso.importer.tmdb.TmdbClient;


// Utilisation (sous /cinexpresso-importer/):
// mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportBatchTopMovies" -Dexec.args="50 40 160 en-US"
//
// args: [topX] [poolSize] [rps] [locale]
//
// TopX : Importation du top X des films TMDB les plus populaires selon leur système de popularité courante (qui est la popularité
//		  du moment et non la popularité historique).
//		  Le endpoint tmdb : GET /movie/popular
//
// PoolSize : Nombre de threads utilisés pour l'importation des films en parallèle.
//			  Chaque thread traite l'import complet d'un film (Détails + Crédits + Relations).
//			  Une valeur trop haute pourrait augmenter la contention en base de données (deadlocks).
//
// RPS : Requests Per Second. Limite du nombre de requêtes par secondes envoyées à l'API TMDB.
//
// Locale : On fait seulement l'importation des cartes de films (MovieCard_Translations en BD) pour le code local déterminé.
//			Exemples : "en-US", "fr-FR", "fr-CA"
//       	Pour une version future avec plusieurs cartes par film à visualiser, je devrais faire l'importation des autres
//			cartes.
//
// Cette classe ne contient pas la logique métier d'importation (contrairement à la première version).

public final class ImportBatchTopMovies {

    public static void main(String[] args) throws Exception {

	    // Arguments par défaut : "200 16 10 en-US"
        int topX = 200;
        int poolSize = 16;
        int rps = 10;
        String localeArg = "en-US";

        // Parsing des arguments
        if (args.length >= 1) topX = parseIntOr(args[0], topX);
        if (args.length >= 2) poolSize = parseIntOr(args[1], poolSize);
        if (args.length >= 3) rps = parseIntOr(args[2], rps);
        if (args.length >= 4) localeArg = args[3];
        final String locale = localeArg;

        // Config + Initialisation DB
        Config config = Config.getInstance();
        Database.init(config);

        try {
        	// Client TMDB
            TmdbClient tmdb = new TmdbClient(config);

            // Repositories : Encapsulent l'accès à la base de données
            MovieRepository movieRepo = new MovieRepository();
            GenreRepository genreRepo = new GenreRepository();
            CompanyRepository companyRepo = new CompanyRepository();
            CountryRepository countryRepo = new CountryRepository();
            LanguageRepository languageRepo = new LanguageRepository();
            MovieCardRepository cardRepo = new MovieCardRepository();
            MovieCastRepository castRepo = new MovieCastRepository();
            MovieCrewRepository crewRepo = new MovieCrewRepository();
            PeopleRepository peopleRepo = new PeopleRepository();
            JobRepository jobRepo = new JobRepository();
            CollectionRepository collectionRepo = new CollectionRepository();

            
            // Initalisation des Services :
            // - Movie ID Fetch Service : Récupération des IDs TMDB.
            // - Reference Data Prewarm Service : Récupération des IDs TMDB.
            // - Movie Graph Import Service : Import complet d’un film (service métier).
            // - Batch Movie Import Service : Service d’orchestration en batch.
            //	 	Coordonne l’ensemble du pipeline d’importation :
            //   	- Récupération des identifiants TMDB à importer.
            //   	- Préchauffage des tables de référence pour réduire la contention SQL.
            //   	- Distribution des imports de films en parallèle.
            //   	- Destion du rate limiting et des retries.
            //   	- Agrégation des résultats d’exécution (succès / échecs).
            MovieIdFetchService movieIdFetchService = new MovieIdFetchService(tmdb);       
            ReferenceDataPrewarmService referenceDataPrewarmService =
                    new ReferenceDataPrewarmService(tmdb, jobRepo, companyRepo);
            MovieGraphImportService movieGraphImportService = new MovieGraphImportService(
                    tmdb,
                    movieRepo,
                    cardRepo,
                    genreRepo,
                    companyRepo,
                    countryRepo,
                    languageRepo,
                    castRepo,
                    crewRepo,
                    peopleRepo,
                    jobRepo,
                    collectionRepo
            );
            BatchMovieImportService batchMovieImportService = new BatchMovieImportService(
                    movieIdFetchService,
                    referenceDataPrewarmService,
                    movieGraphImportService
            );

            // Exécution du batch Top Popular Movies : Lance l’importation d’un lot de films TMDB triés par popularité.
            // Le service gère :
            //	- Pagination des endpoints TMDB.
            //  - Préparation des données de référence.
            //	- Import transactionnel des graphes de films.
            //	- Parallélisme via un pool de threads.
            //	- Limitation globale du débit d’appels API.
            BatchMovieImportResult result = batchMovieImportService.importTopPopularMovies(
                    topX,
                    poolSize,
                    rps,
                    locale
            );

            // Log de fin
            Log.info(
                    "ImportBatchTopMovies terminé. total=%d ok=%d failed=%d",
                    result.totalTargets(),
                    result.successCount(),
                    result.failureCount()
            );

        } finally {
        	// Cleanup final (fermeture de la connexion DB)
            Database.shutdown();
        }
    }

    private static int parseIntOr(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}