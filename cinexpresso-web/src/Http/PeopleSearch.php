<?php

declare(strict_types=1);

namespace Cinexpresso\Web\Http;

/**
 * PeopleSearch : Objet représentant les paramètres de recherche pour les personnes
 * Cette classe encapsule les critères de recherche extrait des paramètres HTTP (query params) et
 * normalisés par le QueryValidator.php .
 *
 * Sert aussi d'objet de transfert (DTO) entre la couche HTTP (validation des entrées) et la couche
 * repository (construction des requêtes SQL).
 *
 */
final class PeopleSearch
{
    /**
     * @param string $q : Terme (mot-clée) de recherche
     * @param string|null $role : Rôle de la personne (actor, director, etc)
     * @param string $sort : Champ utilisé pour le tri
     * @param string $dir : Direction du tri (ASC/DESC)
     * @param int $page : Numéro de page
     * @param int $perPage : Nombre d'éléments par page
     */
    public function __construct(
        public readonly string  $q,
        public readonly ?string $role,
        public readonly string  $sort,
        public readonly string  $dir,
        public readonly int     $page,
        public readonly int     $perPage,
    )
    {
    }

    /**
     * Construit un objet PeopleSearch à partir des paramètres HTTP.
     * Cette méthode :
     * - Valide les paramètres via QueryValidator
     * - Normalise les valeurs
     * - Retourne l'objet PeopleSearch (près à être utilisé par la couche repository)
     *
     * @param array<string, mixed> $query
     * @return array{0: PeopleSearch, 1: array<string,string>}
     */
    public static function fromQuery(array $query): array
    {
        $v = new QueryValidator($query);

        // Terme de recherche
        $q = $v->string('q', 200, true, '');

        //Filtre par rôle
        $role = $v->enum('role', ['actor', 'director', 'writer', 'composer', 'crew'], '');

        // Paramètres de tri
        $sort = $v->enum('sort', ['name', 'movies', 'popularity'], 'name');
        $dir = $v->enum('dir', ['asc', 'desc'], 'asc');

        // Pagination
        $page = $v->int('page', 1, 1_000_000, 1);
        $perPage = $v->int('perPage', 1, 96, 24);

        return [
            new self(
                q: $q,
                role: $role === '' ? null : $role,
                sort: $sort,
                dir: $dir,
                page: $page,
                perPage: $perPage,
            ),
            $v->errors()
        ];
    }

    // Calcule l'offset SQL pour la pagination.
    public function offset(): int
    {
        return ($this->page - 1) * $this->perPage;
    }
}