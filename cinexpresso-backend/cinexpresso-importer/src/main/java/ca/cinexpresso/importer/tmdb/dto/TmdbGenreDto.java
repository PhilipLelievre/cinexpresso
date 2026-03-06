package ca.cinexpresso.importer.tmdb.dto;

// TmdbGenreDto : DTO représentant la réponse JSON des endpoints : GET /genre/movie/list
//																   GET /movie/{id} (inclus dans "genres")
//
// Data Transfer Object (DTO) : représentation brute des données JSON d’une API externe.
// Responsabilités :
//  - Servir d’objet intermédiaire entre la couche API (TmdbClient) et la couche métier.
//  - Ne contient AUCUNE logique métier.
//
// Portée / intention : Objet purement structurel utilisé pour la désérialisation JSON (sans transformation de données).
//
// Notes :
//  - Représente un genre TMDB (id + nom localisé).
//  - Le champ "name" dépend du paramètre language envoyé à l’API.
//  - L’id TMDB est stable et sert de clé de référence interne.
//  - Utilisé pour upsert la table Genres et créer les relations Movie <-> Genre.
//
// Utilisation typique :
// 		for (TmdbGenreDto g : dto.getGenres()) {
//      	int genreId = genreRepo.getOrCreateFromTmdb(g.getId(), g.getName());
//      	movieGenreRTRepo.insertIfNotExists(movieId, genreId);
//  	}

public class TmdbGenreDto {

    private int id;
    private String name;

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
