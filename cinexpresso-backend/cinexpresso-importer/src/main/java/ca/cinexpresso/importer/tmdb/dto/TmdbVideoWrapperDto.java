package ca.cinexpresso.importer.tmdb.dto;

import java.util.List;

// TmdbVideoWrapperDto : DTO représentant l’objet imbriqué "videos" renvoyé par TMDB lorsque l’option 
//						 append_to_response=videos est utilisée.
//
// Endpoint concerné : GET /movie/{id}?api_key=...&language=en-US&append_to_response=videos
//
// Pourquoi cette classe existe ? : TMDB ne retourne PAS directement une liste de vidéos.
// La structure JSON est imbriquée comme suit :
//
//	{
//   	"id": 550,
//   	"title": "...",
//   	...
//   	"videos": {
//       	"results": [
//           	{ "site": "YouTube", "key": "...", "type": "Trailer", "official": true },
//           	...
//       	]
//   	}
//	}
//
//	Donc :
//	- Le champ "videos" est un objet qui contient une propriété "results" (qui contient la liste des vidéos).
//  - Ce wrapper est nécessaire pour permettre à Jackson de désérialiser correctement cette structure JSON imbriquée.
//
// Responsabilités :
//  - Encapsuler la liste des TmdbVideoDto.
//  - Représenter fidèlement la structure JSON intermédiaire.
//  - Ne contient aucune logique métier.
//
// Pourquoi ne pas mettre directement List<TmdbVideoDto> ?
// Parce que la structure JSON n’est pas : "videos": [ ... ]
// Mais bien : "videos": { "results": [ ... ] }
// Donc sans wrapper, la désérialisation échouerait.
//
// Cycle d’utilisation dans le projet :
//   	TmdbMovieDto dto = tmdbClient.fetchMovieById(id, "en-US");
//   	TmdbVideoWrapperDto wrapper = dto.getVideos();
//
//   	if (wrapper != null && wrapper.getResults() != null) {
//       	for (TmdbVideoDto video : wrapper.getResults()) {
//    		// appliquer filtre : YouTube + Trailer + official
//      	}
//   	}
//
// Notes :
//  - Peut être null si append_to_response=videos n’est pas utilisé.
//  - results peut être null ou vide.
//  - Structure purement descriptive (pas de transformation).
//  - Compatible avec FAIL_ON_UNKNOWN_PROPERTIES = false.

public class TmdbVideoWrapperDto {
	 private List<TmdbVideoDto> results;
	 
	 public List<TmdbVideoDto> getResults() { return results; }
}
