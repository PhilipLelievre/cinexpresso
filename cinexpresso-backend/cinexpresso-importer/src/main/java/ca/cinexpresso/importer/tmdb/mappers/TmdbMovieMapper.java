package ca.cinexpresso.importer.tmdb.mappers;

import ca.cinexpresso.importer.models.Movie;
import ca.cinexpresso.importer.models.MovieCard;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;
import ca.cinexpresso.importer.tmdb.dto.TmdbVideoDto;

// TmdbMovieMapper : Mapper responsable de la transformation des DTO TMDB vers les entités internes.
// Responsabilités :
//  - Convertir TmdbMovieDto -> Movie (entité base de données) & MovieCard (traduction / locale).
//  - Appliquer de légères normalisations (dates, strings vides -> null).
//  - Extraire certaines données dérivées (ex: clé YouTube video).
//
// Portée / intention :
//  - Ne fait AUCUN accès à la base de données et ne contient aucune logique d’importation (ça appartient aux Services).
//  - Ne dépend que des DTO et des entités internes.
//
// Pattern utilisé : TMDB JSON → DTO → Mapper → Entité → Repository → DB
//
// Notes :
//  - Classe utilitaire statique (constructeur privé).
//  - Centralise la logique de transformation pour éviter la duplication.
//  - Garantit que les entités internes restent découplées du format JSON TMDB.
//  - Suit le patron de conception : Object Mapper Pattern

public final class TmdbMovieMapper {

    private TmdbMovieMapper() {}
    
	// ------------------------------------------------------------
    // toMovieEntity(..) : Transforme un TmdbMovieDto en entité Movie.
    //  - Mappe les champs structurels.
    //  - Normalise les valeurs (trim, empty -> null).
    //  - Extrait la clé YouTube officielle du trailer si disponible.
    //  - Ne gère PAS la collection (résolue dans le Service) -> collectionId
    //	  collectionId est résolu dans le Service (upsert Collection) puis injecté ici.
    //	  Le Mapper reste volontairement sans dépendance DB.
    // ------------------------------------------------------------
    public static Movie toMovieEntity(TmdbMovieDto dto) {
        Movie movie = new Movie();

        movie.setTmdbId(dto.getId());
        movie.setReleaseDate(normalizeDate(dto.getReleaseDate()));
        movie.setRuntime(dto.getRuntime());
        movie.setBudget(dto.getBudget());
        movie.setRevenue(dto.getRevenue());
        movie.setPosterPath(dto.getPosterPath());
        movie.setBackdropPath(dto.getBackdropPath());
        movie.setTrailerYoutubeKey(extractYoutubeTrailerKey(dto));
        movie.setHomepage(emptyToNull(dto.getHomepage()));
        movie.setVoteAverage(dto.getVoteAverage());   // Double
        movie.setVoteCount(dto.getVoteCount());       // Integer
        movie.setPopularity(dto.getPopularity());     // Double
        movie.setImdbId(emptyToNull(dto.getImdbId())); // String "ttxxxxxxx"

        return movie;
    }

	// ------------------------------------------------------------
    // toMovieCard(..) : Crée une MovieCard correspondant à une locale spécifique.
    //  - movieId : id interne DB.
    //  - localeLangId : code de langue (ex: en-US).
    //  - isOriginal : indique si la carte correspond à la langue originale du film.
    // ------------------------------------------------------------
    public static MovieCard toMovieCard(TmdbMovieDto dto,
                                        int movieId,
                                        String localeLangId,
                                        boolean isOriginal) {

        MovieCard card = new MovieCard();
        card.setMovieId(movieId);
        card.setLocaleLangId(localeLangId);
        card.setTitle(dto.getTitle());
        card.setOverview(emptyToNull(dto.getOverview()));
        card.setTagline(emptyToNull(dto.getTagline()));
        card.setOriginal(isOriginal);
        return card;
    }

	// ------------------------------------------------------------
    // normalizeDate(..) : Retourne null si la chaîne est vide & évite d’insérer des strings vides en base.
    // ------------------------------------------------------------
    private static String normalizeDate(String raw) {
        if (raw == null) return null;
        String t = raw.trim();
        return t.isEmpty() ? null : t;
    }

	// ------------------------------------------------------------
    // emptyToNull(..) : Convertit une chaîne vide ou whitespace en null.
    // ------------------------------------------------------------
    private static String emptyToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
    
	// ------------------------------------------------------------
    // extractYoutubeTrailerKey(..) : Extrait la première clé YouTube correspondant à un Trailer.
    //  - Filtre : site = YouTube
    //  - Filtre : type = Trailer
    //  - Ignore les clés null ou vides
    //  - Retourne null si aucun trailer valide n’est trouvé.
    // ------------------------------------------------------------
    private static String extractYoutubeTrailerKey(TmdbMovieDto dto) {
        if (dto.getVideos() == null || dto.getVideos().getResults() == null) {
            return null;
        }

        for (TmdbVideoDto v : dto.getVideos().getResults()) {
            if (!"YouTube".equalsIgnoreCase(v.getSite())) continue;
            if (!"Trailer".equalsIgnoreCase(v.getType())) continue;
            if (v.getKey() == null || v.getKey().isBlank()) continue;
            return v.getKey();
        }

        return null;
    }
}
