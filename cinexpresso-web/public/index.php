<?php
declare(strict_types=1); // Évite les conversions implécites

// Configuration Erreurs (mode développement)                             ***********************************
ini_set('display_errors', '1');
ini_set('display_startup_errors', '1');
error_reporting(E_ALL);

// Autoload Composer : Charge automatiquement les classes et dépendances
require dirname(__DIR__) . '/vendor/autoload.php';

use Cinexpresso\Web\View\TwigFactory;
use Cinexpresso\Web\Database;


// Bootstrap variables d'environnement (.env) : Permet de charger la config locale avec Dotenv
if (class_exists(\Dotenv\Dotenv::class)) {
    \Dotenv\Dotenv::createImmutable(dirname(__DIR__))->safeLoad();
}

// Environnement Twig (rendu des vues)
$twig = TwigFactory::create();

// ------------------------------------------------------------
// Front Controller (router minimal)
// ------------------------------------------------------------

// Extraction du chemin de l'URL (ex: /movie/505)
$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';

// Log Hit (Logging simple des requêtes)
$logFile = dirname(__DIR__) . '/storage/logs/hit.log';
@file_put_contents($logFile, date('c') . " " . $path . PHP_EOL, FILE_APPEND);

// Table de Routes
// Chaque route contient :
// - Méthode HTTP
// - Pattern regex
// - Handler : callback traitement
$routes = [
    // 0. Page d'accueil
    [
        'method' => 'GET',
        'pattern' => '#^/$#',
        'handler' => function () use ($twig): string {
            $pdo = Database::pdo();
            $dbVersion = $pdo->query('SELECT VERSION() AS v')->fetchColumn();

            return $twig->render('home.html.twig', [
                'title'      => 'Cinexpresso Web (Twig + DB OK)',
                'db_version' => $dbVersion,
            ]);
        },
    ],
    // 1. Routes Movies
    // 1.1 Liste des films
    [
        'method' => 'GET',
        'pattern' => '#^/movies$#',
        'handler' => function () use ($twig): string {
            $controller = new \Cinexpresso\Web\Controller\MovieController($twig);
            return $controller->index();
        },
    ],
    // 1.2 Page (détails) d'un film par ID
    [
        'method' => 'GET',
        'pattern' => '#^/movies/(\d+)$#',
        'handler' => function (array $matches) use ($twig): string {
            $movieId = (int) $matches[1];
            $controller = new \Cinexpresso\Web\Controller\MovieController($twig);
            return $controller->show($movieId);
        },
    ],
    // 2. Routes Peoples
    // 2.1 Liste des personnes (avec filtres)
    [
        'method' => 'GET',
        'pattern' => '#^/people$#',
        'handler' => function () use ($twig): string {
            $controller = new \Cinexpresso\Web\Controller\PeopleController($twig);
            return $controller->index($_GET);
        },
    ],
    // 2.2 Page (détails) d'une personne par ID
    [
        'method' => 'GET',
        'pattern' => '#^/people/(\d+)$#',
        'handler' => function (array $matches) use ($twig): string {
            $personId = (int) $matches[1];
            $controller = new \Cinexpresso\Web\Controller\PeopleController($twig);
            return $controller->show($personId, $_GET);
        },
    ],
];

// Dispatch : Trouve la route correspondante puis exécute son handler
try {
    foreach ($routes as $route) {
        if ($method !== $route['method']) {
            continue;
        }

        if (!preg_match($route['pattern'], $path, $matches)) {
            continue;
        }

        $response = $route['handler']($matches);
        echo $response;
        exit;
    }

    // Route non trouvée : Fallback 404
    http_response_code(404);
    echo $twig->render('home.html.twig', [
        'title' => '404 – Page introuvable',
    ]);
    exit;
} catch (Throwable $e) {
    // Gestion globale des erreurs
    http_response_code(500);
    header('Content-Type: text/plain; charset=utf-8');
    echo $e; // message + file/line + stacktrace
    exit;
}
