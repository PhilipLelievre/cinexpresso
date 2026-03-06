package ca.cinexpresso.importer.tmdb.dto;

import java.util.List;

// TmdbPopularPageDto : DTO représentant une réponse paginée de l’endpoint GET /movie/popular
//											-> https://api.themoviedb.org/3/movie/popular?api_key=...&language=en-US&page=1
//
// Description :
//  - TMDB ne retourne PAS tous les films populaires en une seule requête.
//  - La réponse est paginée : chaque appel retourne une "page" contenant un nombre limité de résultats.
//
// Structure JSON typique :
// {
//  "page": 1,
//  "results": [ { "id": 550 }, { "id": 155 }, ... ],
//  "total_pages": 500,
//  "total_results": 10000
// }
//
// Explication des champs :
//  - page : numéro de la page actuellement retournée.
//  - results : liste des films de cette page (structure minimale).
//  - total_pages : nombre total de pages disponibles côté TMDB.
//
// Pourquoi la pagination est importante :
//  - L’API limite le nombre d’éléments retournés par requête.
//  - Pour récupérer les X films les plus populaires, il faut itérer page par page.
//  - On s’arrête lorsque : on a collecté suffisamment d’IDs (ex: topX) ou  on atteint total_pages.
//
// Exemple d’utilisation dans le batch importer :
//
// 		int page = 1;
//		while (ids.size() < topX) {
//			TmdbPopularPageDto resp = tmdbClient.getPopularMovies(page, "en-US");
//
//			for (TmdbMovieListItemDto item : resp.results()) {
//				ids.add(item.id());
//				if (ids.size() == topX) break;
//			}
//
//			if (page >= resp.totalPages()) break;
//			page++;
//		}	
//
// Design choice :
//  - Implémenté comme record car objet purement descriptif et immutable.
//
// Notes :
//  - Le champ JSON "total_pages" est mappé tel quel.
//  - La méthode totalPages() est un alias pour améliorer la lisibilité côté Java.
//  - Ne contient aucune logique métier ni logique de persistance (DTO).

public record TmdbPopularPageDto (
        int page,
        List<TmdbMovieListItemDto> results,
        int total_pages
) {
    public int totalPages() {
        return total_pages;
    }
}
