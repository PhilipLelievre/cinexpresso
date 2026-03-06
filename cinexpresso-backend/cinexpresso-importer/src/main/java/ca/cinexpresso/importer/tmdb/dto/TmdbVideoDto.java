package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbVideoDto : DTO représentant la réponse JSON inclus via append_to_response=videos dans GET /movie/{id}
// Exemple : https://api.themoviedb.org/3/movie/{id}?api_key=...&language=en-US&append_to_response=videos
//
// Notes :
//  - Représente une vidéo associée à un film (trailer, teaser, clip, etc.).
//  - Le champ "site" indique la plateforme (ex: YouTube).
//  - "key" correspond à l’identifiant unique de la vidéo sur la plateforme. 
//	  (ex: pour YouTube -> https://www.youtube.com/watch?v={key})
//  - "type" indique la nature de la vidéo ("Trailer", "Teaser", etc.).
//  - "official" indique si la vidéo est marquée comme officielle par TMDB.
//  - Utilisé principalement pour extraire et stocker une clé de trailer.
//  - Peut nécessiter un filtrage (ex: site=YouTube + type=Trailer + official=true).
//  - Ne contient aucune logique métier ni logique de persistance.
//
// Utilisation typique :
//		if ("YouTube".equals(video.getSite())
//     	  && "Trailer".equals(video.getType())
//     	  && video.isOfficial()) {
//			String youtubeKey = video.getKey();
//		}

public class TmdbVideoDto {

    private String site;   // "YouTube"
    private String key;    // youtube key
    private String type;   // "Trailer", "Teaser"...

    @JsonProperty("official")
    private boolean official;

    public String getSite() { return site; }
    public String getKey() { return key; }
    public String getType() { return type; }
    public boolean isOfficial() { return official; }
}
