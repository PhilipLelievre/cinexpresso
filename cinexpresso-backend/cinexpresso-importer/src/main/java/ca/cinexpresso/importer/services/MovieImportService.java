package ca.cinexpresso.importer.services;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.models.Movie;
import ca.cinexpresso.importer.models.MovieCard;
import ca.cinexpresso.importer.repository.*;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;
import ca.cinexpresso.importer.tmdb.mappers.TmdbMovieMapper;
import ca.cinexpresso.importer.tmdb.dto.*;

// Service pour l'importation de film.
// - importMovie : Importation d'un film individuel
// - importMovies : Importation d'une liste de film (liste d'id TMDB + locale code global)
public class MovieImportService {
	
	// Client Tmdb
    private final TmdbClient tmdbClient;

    // Repositories : Encapsulent l'accès à la base de données
    private final MovieRepository movieRepo;
    private final MovieCardRepository movieCardRepo;
    private final GenreRepository genreRepo;
    private final CompanyRepository companyRepo;
    private final MovieGenreRTRepository movieGenreRTRepo;
    private final MovieCompanyRTRepository movieCompanyRTRepo;
    private final MovieCountryRTRepository movieCountryRTRepo;
    private final MovieAudioLanguageRepository movieAudioLangRepo;
    private final PeopleRepository peopleRepo;
    private final MovieCastRepository movieCastRepo;
    private final MovieCrewRepository movieCrewRepo;
    private final JobRepository jobRepo;
    private final CreditsImportService creditsService;
    private final CollectionRepository collectionRepo;

    
    public MovieImportService(Config config) {
        this.tmdbClient = new TmdbClient(config);

        this.movieRepo = new MovieRepository();
        this.movieCardRepo = new MovieCardRepository();
        this.genreRepo = new GenreRepository();
        this.companyRepo = new CompanyRepository();
        this.movieGenreRTRepo = new MovieGenreRTRepository();
        this.movieCompanyRTRepo = new MovieCompanyRTRepository();
        this.movieCountryRTRepo = new MovieCountryRTRepository();
        this.movieAudioLangRepo = new MovieAudioLanguageRepository();
        
        this.peopleRepo = new PeopleRepository();
        this.movieCastRepo = new MovieCastRepository();
        this.movieCrewRepo = new MovieCrewRepository();
        this.jobRepo = new JobRepository();

        this.creditsService = new CreditsImportService(
                tmdbClient,
                peopleRepo,
                movieCastRepo,
                movieCrewRepo,
                jobRepo
        );
        this.collectionRepo = new CollectionRepository();

    }

	// ----------------------------------------------------------------------------
	// Import Movie : importer un film selon son id Tmdb & code de language locale.
	// ----------------------------------------------------------------------------
    public int importMovie(int tmdbId, String locale) throws Exception {
    	
    	// Normalisation du code locale
        String loc = (locale == null || locale.isBlank()) ? "en-US" : locale;
        Log.info("Importing movie tmdbId=%d, locale=%s", tmdbId, loc);

        // 1) Fetch TMDB vers le Movie DTO (Data Transfer Object)
        TmdbMovieDto dto = tmdbClient.fetchMovieById(tmdbId, loc);
        
        // 1.5) Si le film fait parti d'une collection : Upsert la collection
        Integer collectionId = null;
        TmdbCollectionDto col = dto.getBelongsToCollection();
        if (col != null && col.getId() > 0) {
            collectionId = collectionRepo.upsert(col);
        }

        // 2) Upsert dans la table Movie
        Movie movie = TmdbMovieMapper.toMovieEntity(dto);
        movie.setCollectionId(collectionId);
        int movieId = movieRepo.insert(movie);
        Log.info("Movie upserted with movie_id=%d", movieId);


        // 3) Upsert MovieCard pour la locale
        boolean isOriginalCard = isOriginalLocale(dto.getOriginalLanguage(), loc);
        MovieCard card = TmdbMovieMapper.toMovieCard(dto, movieId, loc, isOriginalCard);
        movieCardRepo.upsert(card);

        // 4) Countries (relations seulement, pas d’upsert)
        if (dto.getProductionCountries() != null) {
            for (TmdbProductionCountryDto c : dto.getProductionCountries()) {
                String code = c.getIso31661();
                if (code == null || code.isBlank()) {
                    continue;
                }

                try {
                	movieCountryRTRepo.insertIfNotExists(movieId, code, false);
                } catch (SQLException e) {
                    // Si jamais le code n'existe pas en FK -> log & skip
                    Log.warn("Could not link country %s to movie_id=%d: %s",
                             code, movieId, e.getMessage());
                }
            }
        }


        // 5) Genres (upsert + relation)
        if (dto.getGenres() != null) {
            for (TmdbGenreDto g : dto.getGenres()) {
                int genreId = genreRepo.getOrCreateFromTmdb(g.getId(), g.getName());
                movieGenreRTRepo.insertIfNotExists(movieId, genreId);
            }
        }
        
        // 6) Companies (upsert + relation)
        if (dto.getProductionCompanies() != null) {
            for (TmdbProductionCompanyDto comp : dto.getProductionCompanies()) {
                int companyId = companyRepo.upsertFromTmdb(comp);
                movieCompanyRTRepo.insertIfNotExists(movieId, companyId);
            }
        }


        // 7) Audio languages (relations seulement, pas d’upsert)
        String originalLang = dto.getOriginalLanguage();
        if (dto.getSpokenLanguages() != null) {
            for (TmdbSpokenLanguageDto sl : dto.getSpokenLanguages()) {
                String code = sl.getIso6391();
                if (code == null || code.isBlank()) {
                    continue;
                }

                boolean primary = originalLang != null &&
                                  originalLang.equalsIgnoreCase(code);

                try {
                    movieAudioLangRepo.insertIfNotExists(movieId, code, primary);
                } catch (SQLException e) {
                    Log.warn("Could not link audio language %s to movie_id=%d: %s",
                             code, movieId, e.getMessage());
                }
            }
        }
        
        // 8) Crédits (People + Cast + Crew + Jobs)
        creditsService.importCreditsForMovie(movieId, tmdbId);


        Log.info("Movie import completed for tmdbId=%d, movie_id=%d", tmdbId, movieId);
        return movieId;
    }
    
	// ----------------------------------------------------------------------------
	// Import Movies : importer une liste de films TMDb pour une locale donnée.
    //                 Méthode séquentielle (sans gestion de retry, de parallélisme ou de rate limiting).
	// ----------------------------------------------------------------------------
    public List<Integer> importMovies(
            List<Integer> tmdbIds,
            String locale
    ) throws Exception {

        List<Integer> movieIds = new ArrayList<>(tmdbIds.size());

        for (int tmdbId : tmdbIds) {
            try {
                int movieId = importMovie(tmdbId, locale);
                movieIds.add(movieId);
            } catch (Exception e) {
                Log.warn("Failed to import movie tmdbId=%d: %s", tmdbId, e.getMessage());
            }
        }

        return movieIds;
    }

	// ----------------------------------------------------------------------------
	// Is Original Locale : outil pour vérifier si le locale code est l'original du film.
	// ----------------------------------------------------------------------------
    private boolean isOriginalLocale(String originalLang, String localeCode) {
        if (originalLang == null || localeCode == null) return false;
        int dash = localeCode.indexOf('-');
        String langPart = dash > 0 ? localeCode.substring(0, dash) : localeCode;
        return originalLang.equalsIgnoreCase(langPart);
    }
}
