package ca.cinexpresso.importer.services;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.core.SimpleRateLimiter;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.repository.CompanyRepository;
import ca.cinexpresso.importer.repository.JobRepository;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbCreditsResponse;
import ca.cinexpresso.importer.tmdb.dto.TmdbCrewMember;
import ca.cinexpresso.importer.tmdb.dto.TmdbProductionCompanyDto;

import java.util.List;



// ReferenceDataPrewarmService : Service responsable du prewarm de certaines tables de référence 
// 								 avant l'importation parallèle des films.
//
// Responsabilités :
// - Préinsérer les jobs rencontrés dans les crédits TMDB.
// - Préinsérer les compagnies de production rencontrées dans les détails TMDB.
//
// But :
// - Réduire la contention SQL,
// - Dminuer les risques de deadlocks pendant l'import batch parallèle.
//
// Notes :
// Ce service prépare les données de référence, mais n'importe pas le graphe complet des films.

public class ReferenceDataPrewarmService {

    private final TmdbClient tmdb;
    private final JobRepository jobRepo;
    private final CompanyRepository companyRepo;

    public ReferenceDataPrewarmService(
            TmdbClient tmdb,
            JobRepository jobRepo,
            CompanyRepository companyRepo
    ) {
        this.tmdb = tmdb;
        this.jobRepo = jobRepo;
        this.companyRepo = companyRepo;
    }

	// ------------------------------------------------------------
	// Prewarm (tables de références) pour réduir les deadlocks
    // ------------------------------------------------------------
    public void prewarmJobsAndCompanies(
            SimpleRateLimiter limiter,
            List<Integer> tmdbIds,
            String locale
    ) throws Exception {

        if (tmdbIds == null || tmdbIds.isEmpty()) return;

        for (int tmdbId : tmdbIds) {

            // --- jobs (credits) ---
            limiter.acquire();
            TmdbCreditsResponse credits = tmdb.fetchCredits(tmdbId);

            Database.inTransaction(conn -> {
                if (credits == null || credits.crew() == null) return;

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

                for (TmdbProductionCompanyDto c : companies) {
                    if (c == null) continue;

                    if (c.getName() == null || c.getName().isBlank()) {
                        Log.warn("Prewarm: skip company tmdb_id=%d (blank name)", c.getId());
                        continue;
                    }

                    companyRepo.upsertFromTmdb(conn, c);
                }
            });
        }
    }
}