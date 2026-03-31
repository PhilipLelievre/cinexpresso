package ca.cinexpresso.importer.services;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.core.SimpleRateLimiter;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.repository.*;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.TmdbHttpException;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbCastMember;
import ca.cinexpresso.importer.tmdb.dto.TmdbCollectionDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbCreditsResponse;
import ca.cinexpresso.importer.tmdb.dto.TmdbCrewMember;

import java.sql.SQLException;

// MovieGraphImportService : Service métier responsable de l'importation complète du graphe d'un film à partir d'un tmdbId.
//
// Responsabilités :
// - Récupérer les données TMDB d'un film (détails + crédits).
// - Exécuter l'importation transactionnelle en base de données.
// - Upsert les entités et relations associées au film.
// - Gérer les retries sur erreurs transitoires (429, 5xx, deadlocks SQL).
//
// Note : Ce service ignore complètement la provenance du tmdbId (popular, most voted, top rated, import manuel, etc.)

public class MovieGraphImportService {

    private final TmdbClient tmdb;
    private final MovieRepository movieRepo;
    private final MovieCardRepository cardRepo;
    private final GenreRepository genreRepo;
    private final CompanyRepository companyRepo;
    private final CountryRepository countryRepo;
    private final LanguageRepository languageRepo;
    private final MovieCastRepository castRepo;
    private final MovieCrewRepository crewRepo;
    private final PeopleRepository peopleRepo;
    private final JobRepository jobRepo;
    private final CollectionRepository collectionRepo;

    public MovieGraphImportService(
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
            CollectionRepository collectionRepo
    ) {
        this.tmdb = tmdb;
        this.movieRepo = movieRepo;
        this.cardRepo = cardRepo;
        this.genreRepo = genreRepo;
        this.companyRepo = companyRepo;
        this.countryRepo = countryRepo;
        this.languageRepo = languageRepo;
        this.castRepo = castRepo;
        this.crewRepo = crewRepo;
        this.peopleRepo = peopleRepo;
        this.jobRepo = jobRepo;
        this.collectionRepo = collectionRepo;
    }

    // ------------------------------------------------------------
    // Importation avec retry wrapper.
    // Si l'importation échoue pour l'une de ces raisons :
    // - Erreur serveur (TMDB) 
    // - Deadlocks SQL
    // - Dépassement du Rate Delimiter
    // On fait un backoff de __ ms pour ensuite réessayer jusqu'à __ essaies.
    // ------------------------------------------------------------
    public void importOneWithRetry(SimpleRateLimiter limiter, int tmdbId, String locale) throws Exception {
    	
    	// Maximum de tentatives : 6         			*************** MODIFICATION POTENTIELLE *********************
    	// Backoff : 500 ms (durée exponentiel lors d'échecs consecutifs)
        int maxAttempts = 6;
        long backoffMs = 500;

        // Tentative(s) d'importation (wrapper)
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                importMovieEverything(limiter, tmdbId, locale);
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
    
    // ------------------------------------------------------------
	// Import “everything”
    // ------------------------------------------------------------
    private void importMovieEverything(SimpleRateLimiter limiter, int tmdbId, String locale) throws Exception {
        limiter.acquire();
        TmdbMovieDto movie = tmdb.fetchMovieById(tmdbId, locale);

        limiter.acquire();
        TmdbCreditsResponse credits = tmdb.fetchCredits(tmdbId);

        Database.inTransaction(conn -> {
            int movieId = movieRepo.upsertStubIfMissing(conn, tmdbId);

            step("collection", () -> {
                Integer collectionId = null;
                TmdbCollectionDto col = movie.getBelongsToCollection();
                if (col != null) {
                    collectionId = collectionRepo.upsert(conn, col);
                }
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

    // Wrapper de transactions SQL (étape)
    private static void step(String label, SqlRunnable r) throws Exception {
        try {
            r.run();
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(label + " -> " + e.getMessage(), e);
        }
    }

    private static Throwable rootCause(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur;
    }

    @FunctionalInterface
    private interface SqlRunnable {
        void run() throws Exception;
    }
}