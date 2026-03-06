package ca.cinexpresso.importer.tmdb.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbProductionCompanyDto : DTO représentant la réponse JSON du champ production_companies (liste) faisant partie de la 
// 							  réponse de l'endpoint : GET /movie/{id}
//							  Peut également provenir de GET /company/{id}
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
//  - Représente une compagnie de production associée à un film.
//  - Le champ "originCountry" correspond au code ISO 3166-1.
//  - "logoPath" est un chemin relatif à concaténer avec l’URL des images TMDB.
//  - Certains champs (homepage, headquarters, parentCompany) peuvent être null.
//  - Le record interne ParentCompanyDto représente une relation hiérarchique simplifiée.
//  - Utilisé pour upsert la table ProductionCompanies et créer les relations Movie <-> Company.
//
// Utilisation typique :
//  	for (TmdbProductionCompanyDto comp : dto.getProductionCompanies()) {
//      	int companyId = companyRepo.upsertFromTmdb(comp);
//      	movieCompanyRTRepo.insertIfNotExists(movieId, companyId);
//  	}

public class TmdbProductionCompanyDto {

    private int id;
    private String name;

    @JsonProperty("origin_country")
    private String originCountry;

    @JsonProperty("logo_path")
    private String logoPath;

    private String homepage;
    private String headquarters;

    @JsonProperty("parent_company")
    private ParentCompanyDto parentCompany;

    public int getId() { return id; }
    public String getName() { return name; }
    public String getOriginCountry() { return originCountry; }
    public String getLogoPath() { return logoPath; }
    public String getHomepage() { return homepage; }
    public String getHeadquarters() { return headquarters; }
    public ParentCompanyDto getParentCompany() { return parentCompany; }

    public record ParentCompanyDto(int id, String name) {}
}

