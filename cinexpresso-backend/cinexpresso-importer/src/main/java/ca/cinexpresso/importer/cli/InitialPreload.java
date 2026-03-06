package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;

import ca.cinexpresso.importer.models.Country;
import ca.cinexpresso.importer.models.Language;

import ca.cinexpresso.importer.repository.CountryRepository;
import ca.cinexpresso.importer.repository.LanguageRepository;
import ca.cinexpresso.importer.repository.GenreRepository;

import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.dto.TmdbCountryDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbLanguageDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbGenreDto;

import java.util.List;

public class InitialPreload {

    public static void main(String[] args) {
        Log.info("=== Cinexpresso Initial Preload (TMDB reference data) ===");

        try {
            // 1. Charger la configuration
            Config config = Config.getInstance();

            // 2. Construire les services DB et TMDB
            TmdbClient tmdb = new TmdbClient(config);

            CountryRepository countryRepo = new CountryRepository();
            LanguageRepository languageRepo = new LanguageRepository();
            GenreRepository genreRepo = new GenreRepository();

            // 3. Import Countries
            preloadCountries(tmdb, countryRepo);

            // 4. Import Languages
            preloadLanguages(tmdb, languageRepo);

            // 5. Import Genres
            preloadGenres(tmdb, genreRepo);

            Log.info("=== InitialPreload completed successfully ===");

        } catch (Exception e) {
            Log.error("InitialPreload failed: %s", e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    // ---------------------------------------------------------------
    //   IMPORT COUNTRIES
    // ---------------------------------------------------------------

    private static void preloadCountries(TmdbClient tmdb, CountryRepository repo)
            throws Exception {

        Log.info("Fetching TMDB configuration: countries...");

        List<TmdbCountryDto> countries = tmdb.fetchConfigurationCountries();

        int count = 0;
        for (TmdbCountryDto c : countries) {
            if (c.getIso31661() == null || c.getIso31661().isBlank()) continue;

            Country country = new Country();
            country.setIso2(c.getIso31661());
            country.setName(c.getEnglishName());

            repo.upsert(country);
            count++;
        }

        Log.info("Countries imported/updated: %d", count);
    }

    // ---------------------------------------------------------------
    //   IMPORT LANGUAGES
    // ---------------------------------------------------------------

    private static void preloadLanguages(TmdbClient tmdb, LanguageRepository repo)
            throws Exception {

        Log.info("Fetching TMDB configuration: languages...");

        List<TmdbLanguageDto> langs = tmdb.fetchConfigurationLanguages();

        int count = 0;
        for (TmdbLanguageDto l : langs) {
            if (l.getIso6391() == null || l.getIso6391().isBlank()) continue;

            Language lang = new Language();
            lang.setIso639_1(l.getIso6391());
            lang.setName(l.getEnglishName());

            repo.upsert(lang);
            count++;
        }

        Log.info("Languages imported/updated: %d", count);
    }

    // ---------------------------------------------------------------
    //   IMPORT GENRES
    // ---------------------------------------------------------------

    private static void preloadGenres(TmdbClient tmdb, GenreRepository repo)
            throws Exception {

        Log.info("Fetching TMDB configuration: movie genres...");

        List<TmdbGenreDto> genres = tmdb.fetchMovieGenres("en-US");

        int count = 0;
        for (TmdbGenreDto g : genres) {
            repo.upsertFromTmdb(g.getId(), g.getName());
            count++;
        }

        Log.info("Movie genres imported/updated: %d", count);
    }
}