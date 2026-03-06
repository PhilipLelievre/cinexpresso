package ca.cinexpresso.importer.tmdb.dto;

// TmdbMovieListItemDto : DTO représentant la réponse JSON de l'endpoint : GET /movie/popular
//						 				-> https://api.themoviedb.org/3/movie/popular?api_key=...&language=en-US&page=1
//
// Notes :
//  - Représente un élément minimal de la liste des films populaires.
//  - Seul le champ "id" est conservé car utilisé pour déclencher un fetch détaillé ultérieur.
//  - Conçu comme record (immutable) car structure simple et purement descriptive.
//  - Utilisé dans un contexte de pagination pour récupérer les TMDB IDs à importer.
//  - Ne contient aucune logique métier ni logique de persistance.
//
// Utilisation typique :
//  	TmdbPopularPageDto page = tmdbClient.getPopularMovies(1, "en-US");
//  	for (TmdbMovieListItemDto item : page.results()) {
//      	int tmdbId = item.id();
//  	}

public record TmdbMovieListItemDto (int id) {
}
