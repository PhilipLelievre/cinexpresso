<?php
declare(strict_types=1);

namespace Cinexpresso\Web;

use PDO;

/**
 * Database : Gestion centralisée pour la connexion à la BD.
 *
 * Cette classe fournit un point d'accès unique sur l'instance PDO utilisée par l'application.
 * Son mechanisme suit le patron de conception : Singleton
 * Cela permet la réutilisation d'une seule connexion unique durant le cycle d'exécution.
 */

final class Database
{
    // Instance PDO (PHP Data Object) partagée.
    // Elle est initialisée lors du premier appel de la méthode pdo() pour ensuite etre
    // réutilisée dans les appels suivants.
    private static ?PDO $pdo = null;

    // pdo() : Retourne l'instance PDO (instance de la connexion) active.
    public static function pdo(): PDO
    {
        // Si la connexion existe déjà, on la réutilise
        if (self::$pdo) return self::$pdo;

        // Paramêtres de Connexion (Variables d'environnement)
        $host = getenv('DB_HOST') ?: '127.0.0.1';
        $port = getenv('DB_PORT') ?: '3306';
        $db   = getenv('DB_NAME') ?: 'cinexpresso_v2';
        $user = getenv('DB_USER') ?: 'root';
        $pass = getenv('DB_PASS') ?: '';

        // Construction du DSN (Data Source Name) pour MariaDB via les paramêtres de connexion
        $dsn = "mysql:host=$host;port=$port;dbname=$db;charset=utf8mb4";

        // Création de la connexion PDO
        self::$pdo = new PDO($dsn, $user, $pass, [
            // ERRMODE_EXCEPTION : Lève les exceptions en cas d'erreur.
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,

            // FETCH_ASSOC : Retourne les resultats sous forme de tableaux associatifs
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        ]);

        return self::$pdo;
    }
}
