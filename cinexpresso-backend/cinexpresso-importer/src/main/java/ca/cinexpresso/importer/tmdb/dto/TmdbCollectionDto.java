package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbCollectionDto : DTO représentant la réponse JSON du champ belongs_to_collection faisant partie de la réponse 
//					   de l'endpoint : GET /movie/{id}
//
// Data Transfer Object (DTO) : représentation brute des données JSON d’une API externe.
// Responsabilités :
//  - Servir d’objet intermédiaire entre la couche API (TmdbClient) et la couche métier.
//  - Ne contient AUCUNE logique métier.
//
// Portée / intention : Objet purement structurel utilisé pour la désérialisation JSON (sans transformation de données).
//
// Notes :
//  - Les annotations @JsonProperty permettent de mapper les champs JSON snake_case vers des propriétés Java camelCase.
//  - Peut être null si le film ne fait pas partie d’une collection.
//  - Représente une structure partielle (résumé) d’une collection, pas nécessairement tous ses détails.
//  - Utilisé principalement pour résoudre / upsert la collection avant l’insertion du film.
//
// Utilisation typique :
//	    TmdbCollectionDto collection = dto.getBelongsToCollection();		// dto -> TmdbMovieDto
//		...

public class TmdbCollectionDto {

    private int id;
    private String name;
    private String overview;

    @JsonProperty("poster_path")
    private String posterPath;

    @JsonProperty("backdrop_path")
    private String backdropPath;


    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getOverview() {
        return overview;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public String getBackdropPath() {
        return backdropPath;
    }
}
