<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Http;

/**
 * MovieSearch : Objet représentant les paramètres de recherche des films
 * Cette classe encapsule les critères de recherche extrait des paramètres HTTP (query params) et
 * normalisés par le QueryValidator.php .
 *
 * Sert aussi d'objet de transfert (DTO) entre la couche HTTP (validation des entrées) et la couche
 * repository (construction des requêtes SQL).
 *
 */
final class MovieSearch
{
    /**
     * @param string $q : Mot-clé (terme) de recherche texte
     * @param int|null $yearMin, $yearMax : Filtres par années
     * @param int|null $runtimeMin, $runtimeMax : Filtres par durée
     * @param array $genreIds : Liste de genres
     * @param string|null $lang, $country : Code ISO Langue / Pays
     * @param string $sort : Champ de tri
     * @param string $dir : Direction de tri (ASC/DESC)
     * @param int $page : Numéro de page
     * @param int $perPage : Nombre d'éléments par page
     */
    public function __construct(
        public readonly string $q,
        public readonly ?int $yearMin,
        public readonly ?int $yearMax,
        public readonly ?int $runtimeMin,
        public readonly ?int $runtimeMax,
        /** @var int[] */
        public readonly array $genreIds,
        public readonly ?string $lang,
        public readonly ?string $country,
        public readonly string $sort,
        public readonly string $dir,
        public readonly int $page,
        public readonly int $perPage,
    ) {}

    /**
     * Construit un objet MovieSearch à partir des paramètres HTTP.
     * Cette méthode :
     * - Valide les paramètres via QueryValidator
     * - Normalise les valeurs
     * - Retourne l'objet MovieSearch (près à être utilisé par la couche repository)
     *
     * @param array<string, mixed> $query
     * @return array{0: MovieSearch, 1: array<string,string>}
     */
    public static function fromQuery(array $query): array
    {
        $v = new QueryValidator($query);

        // terme de recherche (texte)
        $q = $v->string('q', maxLen: 120, trim: true, default: '');
        $q = preg_replace('/\s+/', ' ', $q) ?? $q;

        // Filtres Années
        $yearMin = $v->intNullable('yearMin', min: 1870, max: 2100);
        $yearMax = $v->intNullable('yearMax', min: 1870, max: 2100);

        // Vérifie de la cohérance des bornes
        if ($yearMin !== null && $yearMax !== null && $yearMin > $yearMax) {
            $v->error('yearMin', 'yearMin doit être ≤ yearMax.');
        }

        // Filtres Durée
        $runtimeMin = $v->intNullable('runtimeMin', min: 1, max: 600);
        $runtimeMax = $v->intNullable('runtimeMax', min: 1, max: 600);


        if ($runtimeMin !== null && $runtimeMax !== null && $runtimeMin > $runtimeMax) {
            $v->error('runtimeMin', 'runtimeMin doit être ≤ runtimeMax.');
        }

        // Liste Genres
        $genreIds = $v->intList('genreIds', min: 1, max: 1_000_000, maxCount: 25);

        // Code ISO Langue / Pays
        $lang = $v->regexNullable('lang', pattern: '/^[a-z]{2}$/', normalize: 'lower');
        $country = $v->regexNullable('country', pattern: '/^[A-Z]{2}$/', normalize: 'upper');

        // Paramètres de tri
        $sort = $v->enum('sort', allowed: [
            'release_date',
            'runtime',
            'revenue',
            'budget',
            'title',
        ], default: 'release_date');

        $dir = $v->enum('dir', allowed: ['asc', 'desc'], default: 'desc');

        // Pagination
        $page = $v->int('page', min: 1, max: 10_000, default: 1);
        $perPage = $v->int('perPage', min: 6, max: 60, default: 24);

        return [
            new self(
                q: $q,
                yearMin: $yearMin,
                yearMax: $yearMax,
                runtimeMin: $runtimeMin,
                runtimeMax: $runtimeMax,
                genreIds: $genreIds,
                lang: $lang,
                country: $country,
                sort: $sort,
                dir: $dir,
                page: $page,
                perPage: $perPage,
            ),
            $v->errors(),
        ];
    }

    /**
     * Calcule l'offset sql pour la pagination
     *
     * Exemple :
     * Page 1 -> offset 0
     * Page 2 -> offset 1 * perPage
     */
    public function offset(): int
    {
        return ($this->page - 1) * $this->perPage;
    }
}