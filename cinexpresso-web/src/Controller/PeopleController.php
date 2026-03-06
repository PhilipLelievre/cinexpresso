<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Controller;

use Cinexpresso\Web\Http\QueryValidator;
use Cinexpresso\Web\Repository\PeopleRepository;
use Twig\Environment;

final class PeopleController
{
    private Environment $twig;
    private PeopleRepository $repo;

    public function __construct(Environment $twig)
    {
        $this->twig = $twig;
        $this->repo = new PeopleRepository();
    }

    public function index(array $query): string
    {
        $locale = $this->sanitizeLocale($query['locale'] ?? 'en-US');

        [$filters, $errors] = QueryValidator::people($query);

        $res = $this->repo->searchPeople($filters, $locale);

        return $this->twig->render('people/index.html.twig', [
            'locale'  => $locale,
            'people'  => $res['people'],
            'total'   => $res['total'],
            'page'    => $res['page'],
            'perPage' => $res['perPage'],
            'filters' => $filters,
            'errors'  => $errors,
        ]);
    }

    // Page /people/{id}
    public function show(int $personId, array $query): string
    {
        $locale = $this->sanitizeLocale($query['locale'] ?? 'en-US');

        // repo methods à créer ensuite
        $person = $this->repo->getPerson($personId, $locale);
        if ($person === null) {
            http_response_code(404);
            return $this->twig->render('home.html.twig', [
                'title' => '404 – Person not found',
            ]);
        }

        $moviesByJob = $this->repo->getMoviesByJob($personId, $locale);

        return $this->twig->render('people/show.html.twig', [
            'locale'        => $locale,
            'person'        => $person,
            'movies_by_job' => $moviesByJob,
        ]);
    }

    private function sanitizeLocale(mixed $locale): string
    {
        $locale = (string)$locale;
        return preg_match('~^[a-z]{2}-[A-Z]{2}$~', $locale) ? $locale : 'en-US';
    }
}
