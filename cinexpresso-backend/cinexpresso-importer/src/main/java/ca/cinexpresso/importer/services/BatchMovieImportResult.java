package ca.cinexpresso.importer.services;


// Objet résultat représentant le résumé d'un import batch de films.
//
// Contient :
// - le nombre total de films ciblés
// - le nombre d'importations réussies
// - le nombre d'importations échouées
//
// Cet objet sert au reporting de fin d'exécution.

public record BatchMovieImportResult(
        int totalTargets,
        int successCount,
        int failureCount
) {}