package ca.cinexpresso.importer.db;

import java.sql.Connection;


// SqlWork : Interface fonctionnelle représentant une unité de travail SQL.
//
// Rôle :
//  - Permet de passer un bloc d’opérations JDBC à exécuter dans un contexte transactionnel.
//  - Utilisée par Database.inTransaction(...) pour encapsuler le commit/rollback.
//
// Pourquoi elle existe :
//  - Évite la duplication du boilerplate transactionnel (autoCommit, commit, rollback).
//  - Permet d’exécuter plusieurs opérations Repository dans une même transaction.
//  - Sépare la logique métier (ce qu’on fait) de la gestion technique (transaction).
//
// Concrètement :
//  	Database.inTransaction(conn -> {
// 			movieRepo.insert(conn, movie);
// 			genreRepo.upsertLinksForMovie(conn, movieId, genres);
// 		});
//
// Note : Ici, le cycle de vie de la Connection est géré par Database, 
//		  tandis que le bloc fourni décrit uniquement le travail à effectuer.

@FunctionalInterface
public interface SqlWork {
    void run(Connection conn) throws Exception;
}
