<?php
declare(strict_types=1);

ini_set('display_errors', '1');
ini_set('display_startup_errors', '1');
error_reporting(E_ALL);

// Autoload Composer
require dirname(__DIR__) . '/vendor/autoload.php';

use Cinexpresso\Web\View\TwigFactory;
use Cinexpresso\Web\Database;

// ------------------------------------------------------------
// Bootstrap .env (optionnel, mais safe)
// ------------------------------------------------------------
if (class_exists(\Dotenv\Dotenv::class)) {
    \Dotenv\Dotenv::createImmutable(dirname(__DIR__))->safeLoad();
}

// ------------------------------------------------------------
// Services
// ------------------------------------------------------------
$twig = TwigFactory::create();

// ------------------------------------------------------------
// Router minimal
// ------------------------------------------------------------
$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';

try {
    // DEBUG: log hit (assure-toi que storage/logs existe et est writable)
    $logFile = dirname(__DIR__) . '/storage/logs/hit.log';
    @file_put_contents($logFile, date('c') . " " . $path . PHP_EOL, FILE_APPEND);

    $method = $_SERVER['REQUEST_METHOD'] ?? 'GET';

    if ($method === 'GET' && $path === '/movies') {
        $controller = new \Cinexpresso\Web\Controller\MovieController($twig);
        echo $controller->index(); // rend movies/index.html.twig
        exit;
    }

    if ($method === 'GET' && preg_match('#^/movies/(\d+)$#', $path, $m)) {
        $movieId = (int) $m[1];

        if (!class_exists(\Cinexpresso\Web\Controller\MovieController::class)) {
            header('Content-Type: text/plain; charset=utf-8');
            echo "MovieController NOT FOUND";
            exit;
        }

        $controller = new \Cinexpresso\Web\Controller\MovieController($twig);
        echo $controller->show($movieId);
        exit;
    }

    if ($method === 'GET' && $path === '/people') {
        $controller = new \Cinexpresso\Web\Controller\PeopleController($twig);
        echo $controller->index($_GET);
        exit;
    }

    if ($method === 'GET' && preg_match('#^/people/(\d+)$#', $path, $m)) {
        $personId = (int)$m[1];
        $controller = new \Cinexpresso\Web\Controller\PeopleController($twig);
        echo $controller->show($personId, $_GET);
        exit;
    }



    switch ($path) {
        case '/':
            $pdo = Database::pdo();
            $dbVersion = $pdo->query('SELECT VERSION() AS v')->fetchColumn();

            echo $twig->render('home.html.twig', [
                'title'      => 'Cinexpresso Web (Twig + DB OK)',
                'db_version' => $dbVersion,
            ]);
            break;

        default:
            http_response_code(404);
            echo $twig->render('home.html.twig', [
                'title' => '404 – Page introuvable',
            ]);
    }
} catch (Throwable $e) {
    http_response_code(500);
    header('Content-Type: text/plain; charset=utf-8');
    echo $e; // message + file/line + stacktrace
    exit;
}
