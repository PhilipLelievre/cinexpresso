<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Controller;

use Cinexpresso\Web\Http\MovieSearch;
use Cinexpresso\Web\Repository\MovieRepository;
use Twig\Environment;

final class MovieController
{
    public function __construct(private Environment $twig) {}

    public function index(): string
    {
        $repo = new MovieRepository();

        $locale = $_GET['locale'] ?? 'en-US';
        [$search, $errors] = MovieSearch::fromQuery($_GET);

        $movies = $repo->search($search, $locale);
        $total  = $repo->count($search, $locale);

        return $this->twig->render('movies/index.html.twig', [
            'title'  => 'Films',
            'locale' => $locale,
            'search' => $search,
            'errors' => $errors,
            'movies' => $movies,
            'total'  => $total,
            'pages'  => (int)ceil($total / $search->pageSize),
        ]);
    }


    public function show(int $movieId): string
    {
        $repo = new MovieRepository();

        // Même param que index()
        $locale = $_GET['locale'] ?? 'en-US';

        $page = $repo->getMoviePage($movieId, $locale);

        if ($page === null) {
            http_response_code(404);
            return $this->twig->render('movies/show.html.twig', [
                'title' => 'Film introuvable',
                'movie' => null,
            ]);
        }

        return $this->twig->render('movies/show.html.twig', [
            'title' => $page['card']['title'] ?? 'Movie',
            'movie' => $page,
            'locale' => $locale,
        ]);
    }
}
