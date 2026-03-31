<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Controller;

use Cinexpresso\Web\Http\MovieSearch;
use Cinexpresso\Web\Repository\MovieRepository;
use Twig\Environment;

/**
 * MovieController : Contrôleur responsable des pages liées aux films.
 *
 * 1. Reçoit les requêtes HTTP provenant du routeur,
 * 2. Orchestre la récupération des données via MovieRepository,
 * 3. Délègue le rendu des pages à Twig.
 *
 * Responsabilités :
 * - Afficher la page de recherche de films (/movies)
 * - Afficher la page détaillée d'un film (/movies/{id})
 */
final class MovieController
{

    // Initialise le contrôleur avec l'environnement Twig
    public function __construct(private Environment $twig) {}

    /**
     * Affiche la page de recherche et de navigation des films. (/Movies)
     *
     * Cette méthode :
     * - récupère les paramètres de recherche depuis la requête HTTP
     * - valide et normalise ces paramètres via MovieSearch
     * - interroge le repository pour récupérer les films correspondants
     * - transmet les résultats au template Twig.
     */
    public function index(): string
    {
        $repo = new MovieRepository();

        // Locale par défaut : en-US
        $locale = $_GET['locale'] ?? 'en-US';

        // Validation et normalisation des paramètres de recherche
        [$search, $errors] = MovieSearch::fromQuery($_GET);

        // Récupération des résultats et du nombre total pour la pagination
        $movies = $repo->search($search, $locale);
        $total  = $repo->count($search, $locale);

        // Rendu de la page via Twig
        return $this->twig->render('movies/index.html.twig', [
            'title'   => 'Films',
            'locale'  => $locale,
            'search'  => $search,
            'errors'  => $errors,
            'movies'  => $movies,
            'total'   => $total,
            'page'    => $search->page,
            'perPage' => $search->perPage,
        ]);
    }

    /**
     * Affiche la page détaillée d'un film. (/Movies/{id})
     *
     * Cette méthode récupère toutes les informations nécessaires pour construire la page film
     * (casting, genres, langues, etc.) via MovieRepository.
     */
    public function show(int $movieId): string
    {
        $repo = new MovieRepository();

        // Locale par défaut : en-US
        $locale = $_GET['locale'] ?? 'en-US';

        // Récupération des données complètes du film
        $page = $repo->getMoviePage($movieId, $locale);

        // Si le film n'existe pas dans la base, retourner une page 404
        if ($page === null) {
            http_response_code(404);
            return $this->twig->render('movies/show.html.twig', [
                'title' => 'Film introuvable',
                'movie' => null,
            ]);
        }

        // Rendu de la page film
        return $this->twig->render('movies/show.html.twig', [
            'title' => $page['card']['title'] ?? 'Movie',
            'movie' => $page,
            'locale' => $locale,
        ]);
    }
}
