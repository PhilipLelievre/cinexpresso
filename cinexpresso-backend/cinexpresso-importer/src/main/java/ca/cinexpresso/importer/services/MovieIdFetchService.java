package ca.cinexpresso.importer.services;

import ca.cinexpresso.importer.core.SimpleRateLimiter;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.dto.TmdbMovieListItemDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbPopularPageDto;

import java.util.ArrayList;
import java.util.List;

// MovieIdFetchService : Service responsable de la récupération de listes de tmdbIds à partir des endpoints 
//						 de découverte / listing TMDB.
//
// Responsabilités :
// - Paginer les endpoints de liste TMDB.
// - Appliquer une limite de volume (top X).
// - Retourner les identifiants TMDB des films à importer.
//
// Notes :
// Ce service ne fait aucun import en base de données. 
// Il sert uniquement de source d'identifiants pour les batch imports.

public class MovieIdFetchService {

	// Client TMDB
    private final TmdbClient tmdb;

    public MovieIdFetchService(TmdbClient tmdb) {
        this.tmdb = tmdb;
    }

	// ------------------------------------------------------------
	// Fetch Popular Movie IDs (par pagination TMDB)
	// ------------------------------------------------------------
    public List<Integer> fetchTopPopularIds(SimpleRateLimiter limiter, int topX, String locale) throws Exception {
        if (topX <= 0) return List.of();

        List<Integer> ids = new ArrayList<>(topX);
        int page = 1;

        while (ids.size() < topX) {
            limiter.acquire();

            TmdbPopularPageDto resp = tmdb.getPopularMovies(page, locale);
            if (resp == null || resp.results() == null || resp.results().isEmpty()) {
                break;
            }

            for (TmdbMovieListItemDto item : resp.results()) {
                if (item == null) continue;
                ids.add(item.id());
                if (ids.size() == topX) break;
            }

            if (page >= resp.totalPages()) break;
            page++;
        }

        return ids;
    }
    
	// ------------------------------------------------------------
	// Fetch Most Voted Movie IDs (par pagination TMDB) : Récupère les tmdbIds des films avec le plus grand 
    // nombre de votes via Discover trié par vote_count décroissant.
	// ------------------------------------------------------------
    public List<Integer> fetchMostVotedMovieIds(SimpleRateLimiter limiter, int topX, String locale) throws Exception {
        if (topX <= 0) return List.of();

        List<Integer> ids = new ArrayList<>(topX);
        int page = 1;

        while (ids.size() < topX) {
            limiter.acquire();

            TmdbPopularPageDto resp = tmdb.discoverMovies(page, locale, "vote_count.desc");

            if (resp == null || resp.results() == null || resp.results().isEmpty()) {
                break;
            }

            for (TmdbMovieListItemDto item : resp.results()) {
                if (item == null || item.id() <= 0) continue;

                ids.add(item.id());
                if (ids.size() == topX) break;
            }

            if (page >= resp.totalPages()) break;
            page++;
        }

        return ids;
    }
}