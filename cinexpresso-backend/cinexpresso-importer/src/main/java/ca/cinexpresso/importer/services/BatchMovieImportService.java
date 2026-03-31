package ca.cinexpresso.importer.services;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.core.SimpleRateLimiter;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;



// BatchMovieImportService : Service d'orchestration responsable de l'exécution complète d'un import batch de films.
//
// Workflow :
// - Récupérer les tmdbIds à importer.
// - Préchauffer les tables de référence.
// - Distribuer l'importation des films en parallèle.
// - Collecter les succès / échecs.
// - Produire un résumé d'exécution.
//
// Notes :
// Ce service coordonne les autres services, mais ne contient pas la logique détaillée d'importation d'un film individuel.

public class BatchMovieImportService {

    private final MovieIdFetchService movieIdFetchService;
    private final ReferenceDataPrewarmService referenceDataPrewarmService;
    private final MovieGraphImportService movieGraphImportService;

    public BatchMovieImportService(
            MovieIdFetchService movieIdFetchService,
            ReferenceDataPrewarmService referenceDataPrewarmService,
            MovieGraphImportService movieGraphImportService
    ) {
        this.movieIdFetchService = movieIdFetchService;
        this.referenceDataPrewarmService = referenceDataPrewarmService;
        this.movieGraphImportService = movieGraphImportService;
    }

	// ------------------------------------------------------------
    // Import Top Popular Movies : Exécute un import batch des films TMDB les plus populaires en orchestrant la
    // 							   récupération des IDs, le prewarm des références et l'import parallèle.
    //
    // TopX : Importation du top X des films TMDB les plus populaires selon leur système de popularité courante 
    //		  (qui est la popularité du moment et non la popularité historique).
    //		  Le endpoint tmdb : GET /movie/popular
    //
    // PoolSize : Nombre de threads utilisés pour l'importation des films en parallèle.
    //		  	  Chaque thread traite l'import complet d'un film (Détails + Crédits + Relations).
    //		  	  Une valeur trop haute pourrait augmenter la contention en base de données (deadlocks).
    //
    // RPS : Request Per Seconds. Limite du nombre de requêtes par secondes envoyées à l'API TMDB.
	// ------------------------------------------------------------
    public BatchMovieImportResult importTopPopularMovies(
            int topX,
            int poolSize,
            int rps,
            String locale
    ) throws Exception {

    	// Thread Pool (Exécuteur)
        ExecutorService executor = Executors.newFixedThreadPool(poolSize);

        try {
            // 1) Fetch topX tmdb ids (séquentiel + rate limited)
            List<Integer> tmdbIds;
            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
                tmdbIds = movieIdFetchService.fetchTopPopularIds(limiter, topX, locale);
            }
            
            // 2) Prewarm Tables Jobs + Companies (1 Thread)
            //    But : Diminuer la contention sur ses tables pendant le travail d'importation en parallèle (le grand nombre de deadlocks
            //			causait problème pour la performance).
            //			Bref, on évite qu'une tonne de Threads essaient d'insert Director en même temps.
            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
                referenceDataPrewarmService.prewarmJobsAndCompanies(limiter, tmdbIds, locale);
            }

            // Logs de Débugage ************************************ DEVELOPMENT ONLY ***********************************  
            Log.info("Targets=%d | pool=%d | rps=%d | locale=%s", tmdbIds.size(), poolSize, rps, locale);

            if (tmdbIds.isEmpty()) {
                return new BatchMovieImportResult(0, 0, 0);
            }

            // Compteurs atomiques (utilisées par plusieurs threads concurents) de réussites/échecs.
            AtomicInteger ok = new AtomicInteger(0);
            AtomicInteger fail = new AtomicInteger(0);

            // Création d'un CompletionService (Exécuteur de tâches / Tasks Manager)
            CompletionService<Void> cs = new ExecutorCompletionService<>(executor);

            // 3) Soumission des tâches avec rate limiter partagé (Limitation globale, et non par thread, 
            //	  du nombre de requêtes par secondes).
            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
            	// On envoie une tâche d'importation par film à l'éxecuteur.
                for (int tmdbId : tmdbIds) {
                    cs.submit(() -> {
                        movieGraphImportService.importOneWithRetry(limiter, tmdbId, locale);

                        int done = ok.incrementAndGet();
                        if (done % 25 == 0) {
                            Log.info("Progress: %d / %d", done, tmdbIds.size());
                        }
                        return null;
                    });
                }

                // 4) Collection des resultats
                // cs.take() : On attend que l'exécution d'une tâche soit terminée.
                // _________.get() : Si la tâche échoue -> throw ExecutiveException
                //					 Sinon -> ok, continue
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
                        if (c instanceof SQLException se) {
                            Log.warn("SQLState=%s code=%d", se.getSQLState(), se.getErrorCode());
                        }
                    }
                }
            }
            
            // Log de fin
            Log.info("Done. ok=%d, failed=%d, total=%d", ok.get(), fail.get(), tmdbIds.size());

            return new BatchMovieImportResult(tmdbIds.size(), ok.get(), fail.get());

        } finally {
        	// Fermeture du Thread Pool (Executeur)
            executor.shutdownNow();
        }
    }
    
    /**
     * Orchestration complète d'un import batch des films TMDB
     * ayant le plus grand nombre de votes.
     */
	// ------------------------------------------------------------
    // Import Most Voted Movies : Exécute un import batch des films TMDB ayant le plus grand nombre de votes en 
    //							  orchestrant la récupération des IDs, le prewarm des références et l'import parallèle.
    //
    // TopX : Importation du top X des films TMDB les plus quantativement notés.
    //		  Le endpoint tmdb : GET /discover/movie?sort_by=vote_count.desc
    //						     (GET /discover/movie avec le parametre sort_by = vote_count.desc).
    //
    // PoolSize : Nombre de threads utilisés pour l'importation des films en parallèle.
    //		  	  Chaque thread traite l'import complet d'un film (Détails + Crédits + Relations).
    //		  	  Une valeur trop haute pourrait augmenter la contention en base de données (deadlocks).
    //
    // RPS : Request Per Seconds. Limite du nombre de requêtes par secondes envoyées à l'API TMDB.
	// ------------------------------------------------------------
    public BatchMovieImportResult importMostVotedMovies(
            int topX,
            int poolSize,
            int rps,
            String locale
    ) throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(poolSize);

        try {
            // 1) Fetch ids
            List<Integer> tmdbIds;
            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
                tmdbIds = movieIdFetchService.fetchMostVotedMovieIds(limiter, topX, locale);
            }

            // 2) Prewarm refs
            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
                referenceDataPrewarmService.prewarmJobsAndCompanies(limiter, tmdbIds, locale);
            }

            Log.info("MostVoted Targets=%d | pool=%d | rps=%d | locale=%s",
                    tmdbIds.size(), poolSize, rps, locale);

            if (tmdbIds.isEmpty()) {
                return new BatchMovieImportResult(0, 0, 0);
            }

            AtomicInteger ok = new AtomicInteger(0);
            AtomicInteger fail = new AtomicInteger(0);

            CompletionService<Void> cs = new ExecutorCompletionService<>(executor);

            // 3) Parallel import
            try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {
                for (int tmdbId : tmdbIds) {
                    cs.submit(() -> {
                        movieGraphImportService.importOneWithRetry(limiter, tmdbId, locale);

                        int done = ok.incrementAndGet();
                        if (done % 25 == 0) {
                            Log.info("Progress: %d / %d", done, tmdbIds.size());
                        }
                        return null;
                    });
                }

                // 4) Collect
                for (int i = 0; i < tmdbIds.size(); i++) {
                    try {
                        cs.take().get();
                    } catch (ExecutionException ee) {
                        fail.incrementAndGet();
                        Throwable c = ee.getCause();
                        Log.warn("Task failed: %s (%s)", c.getMessage(), c.getClass().getName());
                    }
                }
            }

            Log.info("MostVoted Done. ok=%d, failed=%d, total=%d",
                    ok.get(), fail.get(), tmdbIds.size());

            return new BatchMovieImportResult(tmdbIds.size(), ok.get(), fail.get());

        } finally {
            executor.shutdownNow();
        }
    }
}