package ca.cinexpresso.importer.tmdb;

// TmdbHttpException : Exception spécifique aux erreurs HTTP provenant de l’API TMDB.
//
// Responsabilités :
//  - Exposer le statusCode HTTP (retourné par TMDB) pour permettre une gestion fine des erreurs (429, 5xx, etc.).
//  - Rend accessible le header Retry-After (si présent dans la réponse HTTP) pour gérer le Rate Limiter.
//
// Portée / intention :
//  - Permet aux couches supérieures (services / batch importers) d’implémenter
//    des stratégies de retry et backoff intelligentes.
//
// Cas d’usage typiques :
//  - 429 -> dépassement du rate limit -> attendre retryAfterSeconds.
//  - 5xx -> erreur serveur TMDB -> backoff exponentiel.
//  - 4xx -> erreur client (ID invalide, etc.) -> échec définitif.
//
// Note :
//  - retryAfterSeconds peut être null si le header n’est pas présent.
//  - Cette classe est volontairement simple et immutable.

public class TmdbHttpException extends Exception {

    private final int statusCode;
    private final Long retryAfterSeconds;

    public TmdbHttpException(int statusCode, String message, Long retryAfterSeconds) {
        super(message);
        this.statusCode = statusCode;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
    
    @Override
    public String toString() {
        return "TmdbHttpException{statusCode=" + statusCode +
               ", retryAfterSeconds=" + retryAfterSeconds +
               ", message=" + getMessage() + "}";
    }
}
