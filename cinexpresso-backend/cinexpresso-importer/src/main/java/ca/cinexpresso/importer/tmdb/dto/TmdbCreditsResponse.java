package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

// TmdbCreditsResponse : DTO représentant la réponse JSON de l'endpoint : GET /movie/{id}/credits
//
// Data Transfer Object (DTO) : représentation brute des données JSON d’une API externe.
// Responsabilités :
//  - Servir d’objet intermédiaire entre la couche API (TmdbClient) et la couche métier.
//  - Ne contient AUCUNE logique métier.
//
// Portée / intention : Objet purement structurel utilisé pour la désérialisation JSON (sans transformation de données).
//
// Notes :
//  - Représente la réponse complète des crédits d’un film.
//  - Contient deux listes distinctes : "cast" (acteurs) et "crew" (équipe technique).
//  - Le champ "id" correspond à l’id TMDB du film.
//  - Utilisé pour importer les personnes (People), les rôles (Job) et les relations Movie <-> Cast / Crew.
//  - Conçu comme record (immutable, structure purement descriptive).
//  - Peut contenir des listes null ou vides.
//  - Ne contient aucune logique métier ni logique de persistance.
//
// Utilisation typique :
//  	TmdbCreditsResponse credits = tmdbClient.fetchCredits(tmdbId);
//  	for (TmdbCastMember c : credits.cast()) { ... }
//  	for (TmdbCrewMember cr : credits.crew()) { ... }

public record TmdbCreditsResponse(
        int id,
        List<TmdbCastMember> cast,
        List<TmdbCrewMember> crew
) {}
