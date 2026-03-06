package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.models.MovieRef;
import ca.cinexpresso.importer.repository.*;
import ca.cinexpresso.importer.services.CreditsImportService;
import ca.cinexpresso.importer.tmdb.TmdbClient;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ImportAllCredits {

    public static void main(String[] args) throws Exception {
        Config config = Config.getInstance();
        TmdbClient tmdbClient = new TmdbClient(config);

        MovieRepository movieRepo = new MovieRepository();
        PeopleRepository peopleRepo = new PeopleRepository();
        MovieCastRepository castsRepo = new MovieCastRepository();
        MovieCrewRepository crewsRepo = new MovieCrewRepository();
        JobRepository jobsRepo = new JobRepository();

        CreditsImportService creditsService = new CreditsImportService(
                tmdbClient,
                peopleRepo,
                castsRepo,
                crewsRepo,
                jobsRepo
        );

        List<MovieRef> movies = movieRepo.findAllWithTmdbId();
        Log.info("Found %d movies with tmdb_id to import credits for", movies.size());

        if (movies.isEmpty()) {
            return;
        }

        // Taille du pool : arg[0] si présent, sinon 4
        int poolSize = 4;
        if (args.length >= 1) {
            try {
                poolSize = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
            }
        }

        Log.info("Using worker pool size = %d", poolSize);

        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        AtomicInteger successCount = new AtomicInteger(0);

        for (MovieRef movie : movies) {
            executor.submit(() -> {
                int movieId = movie.movieId();
                int tmdbId  = movie.tmdbId();
                try {
                    Log.info("Importing credits for movie_id=%d, tmdb_id=%d", movieId, tmdbId);
                    creditsService.importCreditsForMovie(movieId, tmdbId);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    Log.error("Error importing credits for movie_id=%d, tmdb_id=%d : %s",
                            movieId, tmdbId, e.getMessage());
                }
            });
        }

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.HOURS);

        Log.info("Done. Credits imported for %d / %d movies.",
                successCount.get(), movies.size());
    }
}
