package ca.cinexpresso.importer.services;

import ca.cinexpresso.importer.repository.*;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.dto.TmdbCreditsResponse;
import ca.cinexpresso.importer.tmdb.dto.TmdbCastMember;
import ca.cinexpresso.importer.tmdb.dto.TmdbCrewMember;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

// Service pour l'importation des crédits (séquentiel).
// - importCreditsForMovie  : importe les crédits (cast + crew) pour un movieId & tmdbId donnés
// - importCreditsForMovies : importe les crédits (cast + crew) pour plusieurs IDs donnés
public class CreditsImportService {

    private final TmdbClient tmdbClient;
    private final PeopleRepository peopleRepository;
    private final MovieCastRepository movieCastsRepository;
    private final MovieCrewRepository movieCrewsRepository;
    private final JobRepository jobsRepository;

    public CreditsImportService(
            TmdbClient tmdbClient,
            PeopleRepository peopleRepository,
            MovieCastRepository movieCastsRepository,
            MovieCrewRepository movieCrewsRepository,
            JobRepository jobsRepository
    ) {
        this.tmdbClient = tmdbClient;
        this.peopleRepository = peopleRepository;
        this.movieCastsRepository = movieCastsRepository;
        this.movieCrewsRepository = movieCrewsRepository;
        this.jobsRepository = jobsRepository;
    }

	// ------------------------------------------------------------
    // Import Credits for Movie : Importation des crédits pour un seul Movie
	// ------------------------------------------------------------
    public void importCreditsForMovie(long movieId, int tmdbMovieId)
            throws IOException, InterruptedException, SQLException {

        TmdbCreditsResponse credits = tmdbClient.fetchCredits(tmdbMovieId);
        
        System.out.printf("[FINE] Importing %d cast, %d crew for movie_id=%d%n",
                credits.cast().size(), credits.crew().size(), movieId);

        // CAST
        for (TmdbCastMember cast : credits.cast()) {
            long personId = peopleRepository.upsertCast(cast);

            movieCastsRepository.insertIfNotExists(
                    movieId,
                    personId,
                    cast.character(),
                    cast.order()
            );
        }

        // CREW
        for (TmdbCrewMember crew : credits.crew()) {
            long personId = peopleRepository.upsertCrew(crew);
            long jobId = jobsRepository.getOrCreateJob(crew.job(), crew.department());

            movieCrewsRepository.insertIfNotExists(
                    movieId,
                    personId,
                    jobId
            );
        }
    }
    
	// ------------------------------------------------------------
    // Import Credits for Movies : Importation des crédits pour plusieurs Movies
    //                             Méthode séquentielle (sans gestion de retry, de parallélisme ou de rate limiting).
	// ------------------------------------------------------------
    public void importCreditsForMovies(
            List<Long> movieIds,
            List<Integer> tmdbMovieIds
    ) throws Exception {

        if (movieIds.size() != tmdbMovieIds.size()) {
            throw new IllegalArgumentException(
                "movieIds and tmdbMovieIds must have the same size"
            );
        }

        for (int i = 0; i < movieIds.size(); i++) {
            long movieId = movieIds.get(i);
            int tmdbId = tmdbMovieIds.get(i);

            importCreditsForMovie(movieId, tmdbId);
        }
    }

}
