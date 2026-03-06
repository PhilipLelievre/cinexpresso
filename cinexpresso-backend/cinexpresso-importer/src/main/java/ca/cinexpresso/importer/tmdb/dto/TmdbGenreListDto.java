package ca.cinexpresso.importer.tmdb.dto;

import java.util.List;

// TmdbGenreListDto : DTO représentant la réponse JSON de l'endpoint : GET /genre/movie/list
//
// Notes :
//  - TMDB retourne un objet contenant une propriété "genres" (et non une liste brute).
//  - Sert d’objet intermédiaire avant d’extraire la liste réelle de TmdbGenreDto.
//
// Utilisation typique :
//  	TmdbGenreListDto wrapper = mapper.readValue(json, TmdbGenreListDto.class);
//  	List<TmdbGenreDto> genres = wrapper.getGenres();

public class TmdbGenreListDto {
    private List<TmdbGenreDto> genres;

    public List<TmdbGenreDto> getGenres() {
        return genres;
    }
}
