<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Controller;

use Cinexpresso\Web\Http\PeopleSearch;
use Cinexpresso\Web\Repository\PeopleRepository;
use Twig\Environment;

/**
 * PeopleController : Contrôleur responsable des pages liées aux personnes.
 *
 * 1. Reçoit les requêtes HTTP provenant du routeur,
 * 2. Orchestre la récupération des données via MovieRepository,
 * 3. Délègue le rendu des pages à Twig.
 *
 * Pages gérées :
 * - liste des personnes (/people)
 * - page détail d'une personne (/people/{id})
 */
final class PeopleController
{
    // Environnement Twig utilisé pour le rendu des vues.
    private Environment $twig;
    // Repository d'accès aux données des personnes.
    private PeopleRepository $repo;

    // Repository d'accès aux données des personnes.
    public function __construct(Environment $twig)
    {
        $this->twig = $twig;
        $this->repo = new PeopleRepository();
    }

    /**
     * Affiche la page de recherche et de navigation des personnes.
     *
     * Cette méthode :
     * - récupère et valide les paramètres de recherche
     * - interroge le repository pour obtenir les résultats
     * - transmet les données au template Twig pour affichage.
     */
    public function index(array $query): string
    {
        // Normalisation de la locale utilisée pour les traductions (en-US par défaut)
        $locale = $this->sanitizeLocale($query['locale'] ?? 'en-US');

        // Validation et normalisation des paramètres de recherche
        [$search, $errors] = PeopleSearch::fromQuery($query);

        // Récupération des résultats et du nombre total pour la pagination
        $people = $this->repo->search($search, $locale);
        $total  = $this->repo->count($search, $locale);

        // Rendu de la page Twig
        return $this->twig->render('people/index.html.twig', [
            'locale'  => $locale,
            'people'  => $people,
            'total'   => $total,
            'page'    => $search->page,
            'perPage' => $search->perPage,
            'search'  => $search,
            'errors'  => $errors,
        ]);
    }

    /**
     * Affiche la page détaillée d'une personne. (/people/{id})
     *
     * Cette méthode récupère :
     * - les informations principales de la personne
     * - sa filmographie regroupée par rôle.
     */
    public function show(int $personId, array $query): string
    {
        // Normalisation de la locale utilisée pour les traductions (en-US par défaut)
        $locale = $this->sanitizeLocale($query['locale'] ?? 'en-US');

        // Récupération des informations de la personne
        $person = $this->repo->getPerson($personId, $locale);

        // Si la personne n'existe pas dans la base, retourner une page 404
        if ($person === null) {
            http_response_code(404);
            return $this->twig->render('home.html.twig', [
                'title' => '404 – Person not found',
            ]);
        }

        // Récupération de la filmographie groupée par rôle
        $moviesByJob = $this->repo->getMoviesByJob($personId, $locale);

        // Rendu de la page Twig
        return $this->twig->render('people/show.html.twig', [
            'locale'        => $locale,
            'person'        => $person,
            'movies_by_job' => $moviesByJob,
        ]);
    }

    /**
     * Valide et normalise la locale utilisée dans l'application.
     *
     * Le format attendu est : xx-YY (ex: en-US, fr-CA).
     * Si la valeur est invalide, la locale par défaut est utilisée.
     */
    private function sanitizeLocale(mixed $locale): string
    {
        $locale = (string)$locale;
        return preg_match('~^[a-z]{2}-[A-Z]{2}$~', $locale) ? $locale : 'en-US';
    }
}
