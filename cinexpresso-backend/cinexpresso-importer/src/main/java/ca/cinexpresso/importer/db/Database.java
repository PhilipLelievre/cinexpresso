package ca.cinexpresso.importer.db;

import ca.cinexpresso.importer.config.Config;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

// Database : Point d’entrée unique pour l’accès BD (MariaDB) via un pool HikariCP.
// 
// Responsabilités :
// - Centralise la configuration JDBC (URL/user/mdp) et les paramètres de pool.
// - Expose une méthode getConnection() pour obtenir une Connection issue du pool.
// - Fournit un helper de transaction (inTransaction) pour exécuter un "unit of work" atomique (commit/rollback).
// 
// Portée / Intention :
// - Cette classe NE contient aucune logique métier et ne dépend d’aucun Repository.
// - Gère exclusivement l’infrastructure d’accès à la base de données.
// - Évite la duplication de boilerplate (commit/rollback/close).
// - Offre un point d’accès unique, stable et cohérent pour les Repository.
//
// Cycle de vie :
// - init(Config) doit être appelé UNE seule fois au démarrage (avant tout Repository).
// - shutdown() doit être appelé à la fin du process pour fermer proprement le pool.
//
// Notes de perf/sécurité :
// - Les settings MySQL (cachePrepStmts, useServerPrepStmts, etc.) activent des bons par defauts pour réduire l’overhead 
//   lors des requêtes répétitives (PreparedStatements).
// - maximumPoolSize doit être ajusté selon le workload (nombre de workers, latence TMDB, capacité DB). 
//   Trop haut = contention DB / connexions inutiles.
//
// Conventions d’utilisation :
// - Toujours utiliser try-with-resources avec Connection/Statement/ResultSet : 
//		try (Connection conn = Database.getConnection()) {
//			...
//		}
// - Pour des opérations multi-repos atomiques : 
//		Database.inTransaction(conn -> { ... });
// - Ne jamais conserver une Connection en champ d’instance. Les connexions ne sont pas thread-safe et doivent être 
//	 obtenues et fermées dans un scope court (retour automatique au pool).

public final class Database {

    private static HikariDataSource ds;

    private Database() {}

	// ------------------------------------------------------------
    // Init : Initialise le pool HikariCP.
    // - Appelé UNE fois au démarrage (Idempotent : si déjà initialisé, ne fait rien).
	// ------------------------------------------------------------
    public static void init(Config config) {
        if (ds != null) return;

        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(config.dbUrl());
        hc.setUsername(config.dbUser());
        hc.setPassword(config.dbPass());

        hc.setMaximumPoolSize(50);      // À AJUSTER ****************************
        hc.setMinimumIdle(4);
        hc.setConnectionTimeout(10_000);
        hc.setIdleTimeout(60_000);
        hc.setMaxLifetime(30 * 60_000);

        // Paramètres de performance pour la mise en cache des PreparedStatements
        hc.addDataSourceProperty("cachePrepStmts", "true");
        hc.addDataSourceProperty("prepStmtCacheSize", "250");
        hc.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hc.addDataSourceProperty("useServerPrepStmts", "true");

        ds = new HikariDataSource(hc);
    }

	// ------------------------------------------------------------
    // Get Connection : Retourne une Connection du pool (à fermer via try-with-resources).
    // Exemple :
    // 		try (Connection conn = Database.getConnection()) { ... }
	// ------------------------------------------------------------
    public static Connection getConnection() throws SQLException {
        if (ds == null) {
            throw new IllegalStateException("Database not initialized. Call Database.init(config) first.");
        }
        return ds.getConnection();
    }

	// ------------------------------------------------------------
    // Shutdown : Ferme le pool HikariCP (à appeler à la fin du process).
	// ------------------------------------------------------------
    public static void shutdown() {
        if (ds != null) {
            ds.close();
            ds = null;
        }
    }
    
	// ------------------------------------------------------------
    // In Transaction : Exécute un bloc de travail dans une transaction JDBC.
    // - Permet d’orchestrer plusieurs opérations Repository dans une même unité atomique.
    // - Comportement :
    // 		- Obtient une Connection depuis le pool.
    //  	- Désactive l’auto-commit.
    //  	- Exécute le travail fourni.
    //  	- Commit si succès (Rollback en cas d’exception).
    //  	- Restaure l’état initial de la connexion et Ferme la connexion (retour au pool).
    // - La Connection fournie au lambda (conn -> { ... }) ne doit jamais être fermée manuellement. 
    //	 Son cycle de vie (commit / rollback / close) est entièrement géré par cette méthode.
    //	 Le pool, lui, est fermé globalement via Database.shutdown() à l’arrêt du processus.
    // - Toutes les opérations impliquées doivent utiliser cette même Connection.
    // - Exemple d'utilisation :
    //		Database.inTransaction(conn -> { ... });
	// ------------------------------------------------------------
    public static void inTransaction(SqlWork work) throws Exception {
        Objects.requireNonNull(work, "work");

        try (Connection conn = getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                work.run(conn);
                conn.commit();
            } catch (Throwable t) {
                try { conn.rollback(); } catch (SQLException ignored) {}
                throw t;
            } finally {
                try { conn.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
            }
        }
    }

}
