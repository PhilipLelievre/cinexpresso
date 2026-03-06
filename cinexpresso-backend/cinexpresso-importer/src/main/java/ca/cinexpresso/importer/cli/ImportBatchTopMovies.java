package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;
import ca.cinexpresso.importer.tmdb.TmdbHttpException;
import ca.cinexpresso.importer.tmdb.dto.TmdbCastMember;
import ca.cinexpresso.importer.tmdb.dto.TmdbCollectionDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbCreditsResponse;
import ca.cinexpresso.importer.tmdb.dto.TmdbCrewMember;
import ca.cinexpresso.importer.tmdb.dto.TmdbMovieListItemDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbPopularPageDto;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.core.SimpleRateLimiter;
import ca.cinexpresso.importer.repository.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.sql.SQLException;

// Utilisation (sous /cinexpresso-importer/):
// mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportBatchTopMovies" -Dexec.args="50 40 160 en-US"
//
// args: [topX] [poolSize] [rps] [locale]
//
// TopX : Importation du top X des films TMDB les plus populaires selon leur système de popularité courante (qui est la popularité
// 		  du moment et non la popularité historique).
//		  Le endpoint tmdb : GET /movie/popular
//
// PoolSize : Nombre de threads utilisés pour l'importation des films en parallèle.
// 			  Chaque thread traite l'import complet d'un film (Détails + Crédits + Relations).
// 			  Une valeur trop haute pourrait augmenter la contention en base de données (deadlocks).
//
// RPS : Request Per Seconds. Limite du nombre de requêtes par secondes envoyées à l'API TMDB.
//
// Locale : On fait seulement l'importation des cartes de films (MovieCard_Translations en BD) pour le code local déterminé.
//			Exemples : "en-US", "fr-FR", "fr-CA"
//          Pour une version future avec plusieurs cartes par film à visualiser, je devrais faire l'importation des autres
//			cartes.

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

	        // Config + Initialisation DB + Thread Pool (Exécuteur)
	        Config config = Config.getInstance();
	        Database.init(config);
	        ExecutorService executor = Executors.newFixedThreadPool(poolSize);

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

	            // 1) Fetch topX tmdb ids (séquentiel + rate limited)
	            List<Integer> tmdbIds;
	            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
	                tmdbIds = fetchTopPopularIds(tmdb, limiter, topX, locale);
	            }
	            
	            // 2) Prewarm Tables Jobs + Companies (1 Thread)
	            //    But : Diminuer la contention sur ses tables pendant le travail d'importation en parallèle (le grand nombre de deadlocks
	            //			causait problème pour la performance).
	            //			Bref, on évite qu'une tonne de Threads essaient d'insert Director en même temps.
	            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
	                prewarmJobsAndCompanies(limiter, tmdb, tmdbIds, locale, jobRepo, companyRepo);
	            }

	            // Logs de Débugage ************************************ DEVELOPMENT ONLY ***********************************  
	            Log.info("Targets=%d | pool=%d | rps=%d | locale=%s", tmdbIds.size(), poolSize, rps, locale);
	            
	            
	            if (tmdbIds.isEmpty()) return;

	            // Compteurs atomiques (utilisées par plusieurs threads concurents) de réussites/échecs.
	            AtomicInteger ok = new AtomicInteger(0);
	            AtomicInteger fail = new AtomicInteger(0);

	            // Création d'un CompletionService (Exécuteur de tâches / Tasks Manager)
	            CompletionService<Void> cs = new ExecutorCompletionService<>(executor);

	            // 3) Soumission des tâches avec rate limiter partagé (Limitation globale, et non par thread, du nombre de requêtes par secondes).
	            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {

	            	// On envoie une tâche d'importation par film à l'éxecuteur.
	                for (int tmdbId : tmdbIds) {
	                    cs.submit(() -> {
	                        importOneWithRetry(
	                                limiter, tmdb,
	                                movieRepo, cardRepo,
	                                genreRepo, companyRepo, countryRepo, languageRepo,
	                                castRepo, crewRepo,
	                                peopleRepo, jobRepo,
	                                collectionRepo,
	                                tmdbId, locale
	                        );

	                        // Log de progression à chaque 25 imports.
	                        int done = ok.incrementAndGet();
	                        if (done % 25 == 0) Log.info("Progress: %d / %d", done, tmdbIds.size());
	                        return null;
	                    });
	                }

	                // cs.take() : On attend que l'exécution d'une tâche soit terminée.
	                // _________.get() : Si la tâche échoue -> throw ExecutiveException
	                //					 Sinon -> ok, continue.
	                for (int i = 0; i < tmdbIds.size(); i++) {
	                    try {
	                        cs.take().get();
	                    } catch (ExecutionException ee) {
	                    	
	                    	// incrémentation du compteur de fails + Logs des échecs
	                        fail.incrementAndGet();	                       
	                        Throwable c = ee.getCause();
	                        Log.warn("Task failed: %s (%s)", c.getMessage(), c.getClass().getName());
	                        
	                        // Logs de Débugage ************************************ DEVELOPMENT ONLY *********************************** 
	                        c.printStackTrace();                  
	                        if (c instanceof SQLException se) Log.warn("SQLState=%s code=%d", se.getSQLState(), se.getErrorCode());
	                    }
	                }
	            }

	            // Log de fin
	            Log.info("Done. ok=%d, failed=%d, total=%d", ok.get(), fail.get(), tmdbIds.size());

	        } finally {
	        	// Cleanup de fin de programme
	            executor.shutdownNow();
	            Database.shutdown();
	        }
	    }

	   // ------------------------------------------------------------
	   // Fetch popular list par pagination TMDB.
	   // À déplacer potentiellement dans un service (services.PopularIdsService genre) *********************** REFACTORING (TODO) *****************************
	   // ------------------------------------------------------------
	   private static List<Integer> fetchTopPopularIds(TmdbClient tmdb, SimpleRateLimiter limiter, int topX, String locale)
	            throws Exception {

	        List<Integer> ids = new ArrayList<>(topX);
	        int page = 1;

	        while (ids.size() < topX) {
	            limiter.acquire();

	            TmdbPopularPageDto resp = tmdb.getPopularMovies(page, locale);
	            for (TmdbMovieListItemDto item : resp.results()) {
	                ids.add(item.id());
	                if (ids.size() == topX) break;
	            }
	            if (page >= resp.totalPages()) break;
	            page++;
	        }
	        return ids;
	    }

	   // ------------------------------------------------------------
	   // Import “everything”
	   // À déplacer éventuellement dans un service (services.MovieGraphImportService) avec la méthode step() ************* REFACTORING (TODO) ***************
	   // ------------------------------------------------------------
	   private static void importMovieEverything(
	            SimpleRateLimiter limiter,
	            TmdbClient tmdb,
	            MovieRepository movieRepo,
	            MovieCardRepository cardRepo,
	            GenreRepository genreRepo,
	            CompanyRepository companyRepo,
	            CountryRepository countryRepo,
	            LanguageRepository languageRepo,
	            MovieCastRepository castRepo,
	            MovieCrewRepository crewRepo,
	            PeopleRepository peopleRepo,
	            JobRepository jobRepo,
	            CollectionRepository collectionRepo,
	            int tmdbId,
	            String locale
	    ) throws Exception {

	    	// Fetch Réseau Movie + Crédits
	    	limiter.acquire();
	        TmdbMovieDto movie = tmdb.fetchMovieById(tmdbId, locale);
	        limiter.acquire();
	        TmdbCreditsResponse credits = tmdb.fetchCredits(tmdbId);

	        // Transaction DB (plusieurs étapes).
	        Database.inTransaction(conn -> {
	            int movieId = movieRepo.upsertStubIfMissing(conn, tmdbId);

	            step("collection", () -> {
	                Integer collectionId = null;
	                TmdbCollectionDto col = movie.getBelongsToCollection();
	                if (col != null) collectionId = collectionRepo.upsert(conn, col);
	                movieRepo.updateFromTmdb(conn, movieId, movie, collectionId);
	            });

	            step("card", () -> cardRepo.upsertCardTranslation(conn, movieId, locale, movie));
	            step("genres", () -> genreRepo.upsertLinksForMovie(conn, movieId, movie.getGenres()));
	            step("companies", () -> companyRepo.upsertCompaniesAndLinks(conn, movieId, movie.getProductionCompanies()));
	            step("countries", () -> countryRepo.upsertCountriesAndLinks(conn, movieId, movie.getProductionCountries()));
	            step("languages", () -> languageRepo.upsertLanguagesAndLinks(conn, movieId, movie.getSpokenLanguages()));
	            step("trailer", () -> movieRepo.updateTrailerKey(conn, movieId, movie));

	            step("cast", () -> {
	                for (TmdbCastMember c : credits.cast()) {
	                	long personId = peopleRepo.upsertCast(conn, c);
	                	if (personId == 0) continue;
	                    castRepo.insertIfNotExists(conn, movieId, personId, c.character(), c.order());
	                }
	            });

	            step("crew", () -> {
	                for (TmdbCrewMember cr : credits.crew()) {
	                    if (cr.job() == null || cr.job().isBlank()) continue;
	                    long personId = peopleRepo.upsertCrew(conn, cr);
	                    if (personId == 0) continue;
	                    
	                    String dept = cr.department();
	                    if (dept == null || dept.isBlank()) dept = "Other";
	                    long jobId = jobRepo.getOrCreateJob(conn, cr.job(), dept);

	                    crewRepo.insertIfNotExists(conn, movieId, personId, jobId);
	                }
	            });
	        });
	    }


	    // ------------------------------------------------------------
	    // Importation avec retry wrapper.
	    // Si l'importation échoue pour l'une de ces raisons :
	    // - Erreur serveur (TMDB) 
	    // - Deadlocks SQL
	    // - Dépassement du Rate Delimiter
	    // On fait un backoff de __ ms pour ensuite réessayer jusqu'à __ essaies.
	    // ------------------------------------------------------------
	    private static void importOneWithRetry(
	            SimpleRateLimiter limiter,
	            TmdbClient tmdb,
	            MovieRepository movieRepo,
	            MovieCardRepository cardRepo,
	            GenreRepository genreRepo,
	            CompanyRepository companyRepo,
	            CountryRepository countryRepo,
	            LanguageRepository languageRepo,
	            MovieCastRepository castRepo,
	            MovieCrewRepository crewRepo,
	            PeopleRepository peopleRepo,
	            JobRepository jobRepo,
	            CollectionRepository collectionRepo,
	            int tmdbId,
	            String locale
	    ) throws Exception {

	    	// Maximum de tentatives : 6         			*************** MODIFICATION POTENTIELLE *********************
	    	// Backoff : 500 ms (durée exponentiel lors d'échecs consecutifs)
	        int maxAttempts = 6;
	        long backoffMs = 500;

	        // Tentative(s) d'importation (wrapper)
	        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
	            try {
	                importMovieEverything(limiter, tmdb, movieRepo, cardRepo,
	                        genreRepo, companyRepo, countryRepo, languageRepo,
	                        castRepo, crewRepo,
	                        peopleRepo, jobRepo,
	                        collectionRepo,
	                        tmdbId, locale);
	                return;

	            } catch (TmdbHttpException e) {
	                int sc = e.getStatusCode();

	                // Status Code 429 -> Dépassement du Rate Delimiter
	                if (sc == 429) {
	                    long waitSec = e.getRetryAfterSeconds() != null ? e.getRetryAfterSeconds() : 2;
	                    Log.warn("429 for movie tmdb_id=%d (attempt %d/%d). Waiting %ds",
	                            tmdbId, attempt, maxAttempts, waitSec);
	                    Thread.sleep(waitSec * 1000);
	                    continue;
	                }
	                
	                // Status Code 5xx -> Erreur HTTP serveur (TMDB)
	                if (sc >= 500 && sc <= 599) {
	                    Log.warn("TMDb %d for movie tmdb_id=%d (attempt %d/%d). Backoff %dms",
	                            sc, tmdbId, attempt, maxAttempts, backoffMs);
	                    Thread.sleep(backoffMs);
	                    backoffMs = Math.min(backoffMs * 2, 8000);
	                    continue;
	                }

	                throw e;

	            } catch (Exception e) {
	                Throwable root = rootCause(e);

	                Log.warn("Task failed root: %s (%s)", root.getMessage(), root.getClass().getName());
	                if (root instanceof SQLException se) {
	                    Log.warn("SQLState=%s code=%d", se.getSQLState(), se.getErrorCode());

	                    // On capte ici les deadlocks des transactions SQL throwés dans step()
	                    boolean deadlock =
	                            "40001".equals(se.getSQLState()) ||
	                            (se.getErrorCode() == 1213) ||
	                            (se.getMessage() != null && se.getMessage().contains("Deadlock found"));

	                    if (deadlock) {
	                        if (attempt == maxAttempts) throw se;
	                        Log.warn("Deadlock movie tmdb_id=%d (attempt %d/%d). Backoff %dms",
	                                tmdbId, attempt, maxAttempts, backoffMs);
	                        Thread.sleep(backoffMs);
	                        backoffMs = Math.min(backoffMs * 2, 8000);
	                        continue;
	                    }

	                    throw se;
	                }

	                throw e;
	            }
	        }

	        throw new RuntimeException("Failed after retries movie tmdb_id=" + tmdbId);
	    }

	    private static int parseIntOr(String s, int fallback) {
	        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
	    }
	    
	    // Wrapper de transactions SQL (étape)
	    private static void step(String label, SqlRunnable r) throws Exception {
	        try {
	            r.run();	        
	        } catch (SQLException e) {
	        	// On propage les exceptions SQLs pour que le retry deadlock fonctionne dans importOneWithRetry()
	            throw e;
	        } catch (Exception e) {
	            throw new RuntimeException(label + " -> " + e.getMessage(), e);
	        }
	    }
	    @FunctionalInterface private interface SqlRunnable { void run() throws Exception; }
	    
	    
	 // ------------------------------------------------------------
	 // Prewarm (tables de références) pour réduir les deadlocks
	 // À déplacer éventuellement dans un service également                 *********************** REFACTORING (TODO) *****************************
	 // ------------------------------------------------------------
	 private static void prewarmJobsAndCompanies(
	         SimpleRateLimiter limiter,
	         TmdbClient tmdb,
	         List<Integer> tmdbIds,
	         String locale,
	         JobRepository jobRepo,
	         CompanyRepository companyRepo
	 ) throws Exception {

	     for (int tmdbId : tmdbIds) {

	         // --- jobs (credits) ---
	         limiter.acquire();
	         TmdbCreditsResponse credits = tmdb.fetchCredits(tmdbId);

	         Database.inTransaction(conn -> {
	             // crew => jobs
	             for (TmdbCrewMember cr : credits.crew()) {
	                 if (cr == null) continue;
	                 String job = cr.job();
	                 if (job == null || job.isBlank()) continue;

	                 String dept = cr.department();
	                 if (dept == null || dept.isBlank()) dept = "Other";

	                 jobRepo.getOrCreateJob(conn, job, dept);
	             }
	         });

	         // --- companies (movie details) ---
	         limiter.acquire();
	         TmdbMovieDto movie = tmdb.fetchMovieById(tmdbId, locale);

	         Database.inTransaction(conn -> {
	             var companies = movie.getProductionCompanies();
	             if (companies == null) return;

	             for (var c : companies) {
	                 if (c == null) continue;

	                 // IMPORTANT: skip blank name (continue, pas return)
	                 if (c.getName() == null || c.getName().isBlank()) {
	                     Log.warn("Prewarm: skip company tmdb_id=%d (blank name)", c.getId());
	                     continue;
	                 }

	                 companyRepo.upsertFromTmdb(conn, c);
	             }
	         });
	     }
	 }
	 
	 private static Throwable rootCause(Throwable t) {
		    Throwable cur = t;
		    while (cur.getCause() != null && cur.getCause() != cur) cur = cur.getCause();
		    return cur;
		}


}
