<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Repository;

use Cinexpresso\Web\Database;
use Cinexpresso\Web\Tmdb\TmdbImage;
use Cinexpresso\Web\Http\PeopleSearch;
use PDO;

/**
 * PeopleRepository : Repository responsable de l'accès aux données des personnes.
 * Cette classe encapsule les requêtes SQL liées aux fiches personnes
 *
 * Responsabilités principales :
 * - recherche paginée de personnes
 * - comptage des résultats pour pagination
 * - récupération des informations détaillées d'une personne
 * - récupération de la filmographie groupée par rôle
 */
final class PeopleRepository
{
    private PDO $pdo;

    // Initialise le repository avec la connexion PDO partagée.
    public function __construct()
    {
        $this->pdo = Database::pdo();
    }

    /**
     * Exécute une recherche paginée de personnes selon les critères fournis.
     *
     * La méthode :
     * - construit les filtres SQL à partir de PeopleSearch
     * - applique le tri et la pagination
     * - récupère les films principaux associés à chaque personne
     *
     * @return array<int, array<string,mixed>>
     */
    public function search(PeopleSearch $s, string $locale): array
    {
        $perPage = $s->perPage;
        $offset  = $s->offset();

        // Construit dynamiquement les clauses WHERE et les paramètres bindés.
        [$whereSql, $bind, $role] = $this->buildSearchParts($s);

        // Détermine le tri SQL à appliquer selon les paramètres de recherche.
        [$orderBy, $orderDir] = $this->orderBySql($s->sort, $s->dir);

        // Jointure spécialisée permettant de compter les films associés à chaque personne selon le rôle sélectionné
        $movieCountJoin = $this->movieCountJoinSql($role);

        $sqlList = <<<SQL
SELECT
  p.person_id,
  p.tmdb_id,
  p.name,
  p.profile_path,
  COALESCE(cnt.movie_count, 0) AS movie_count,

  CASE
    WHEN p.person_id IN (
      SELECT DISTINCT mcr.person_id
      FROM Movie_Crews mcr
      JOIN Jobs j ON j.job_id = mcr.job_id
      WHERE j.name = 'Director'
    ) THEN 'Director'

    WHEN p.person_id IN (
      SELECT DISTINCT mcr.person_id
      FROM Movie_Crews mcr
      JOIN Jobs j ON j.job_id = mcr.job_id
      WHERE j.name = 'Writer'
    ) THEN 'Writer'

    WHEN p.person_id IN (
      SELECT DISTINCT mcr.person_id
      FROM Movie_Crews mcr
      JOIN Jobs j ON j.job_id = mcr.job_id
      WHERE j.name = 'Composer'
    ) THEN 'Composer'

    WHEN p.person_id IN (SELECT DISTINCT mc.person_id FROM Movie_Casts mc) THEN 'Actor'
    WHEN p.person_id IN (SELECT DISTINCT mcr.person_id FROM Movie_Crews mcr) THEN 'Crew'
    ELSE 'Person'
  END AS known_for

FROM Peoples p
$movieCountJoin
$whereSql
ORDER BY $orderBy $orderDir
LIMIT :limit OFFSET :offset
SQL;

        $st = $this->pdo->prepare($sqlList);

        foreach ($bind as $k => $v) {
            $st->bindValue($k, $v);
        }

        $st->bindValue(':limit', $perPage, PDO::PARAM_INT);
        $st->bindValue(':offset', $offset, PDO::PARAM_INT);

        $st->execute();

        $people = $st->fetchAll(PDO::FETCH_ASSOC) ?: [];

        $personIds = array_map(static fn($r) => (int)$r['person_id'], $people);

        // Récupère un sous-ensemble des films principaux pour enrichir les cartes personnes dans la page de résultats
        $topMoviesMap = $personIds
            ? $this->fetchTopMoviesForPeople($personIds, $locale, $role !== '' ? $role : null)
            : [];

        foreach ($people as &$row) {
            $pid = (int)$row['person_id'];
            $row['top_movies'] = $topMoviesMap[$pid]['top'] ?? [];
            $row['top_movies_total'] = $topMoviesMap[$pid]['total'] ?? count($row['top_movies']);
        }
        unset($row);

        return $people;
    }

    /**
     * Retourne le nombre total de personnes correspondant aux critères de recherche (utilisé pour la pagination).
     */
    public function count(PeopleSearch $s, string $locale): int
    {
        [$whereSql, $bind] = $this->buildSearchParts($s);

        $sqlTotal = "SELECT COUNT(*) FROM Peoples p $whereSql";
        $st = $this->pdo->prepare($sqlTotal);

        foreach ($bind as $k => $v) {
            $st->bindValue($k, $v);
        }

        $st->execute();
        return (int)$st->fetchColumn();
    }

    /**
     * Construit les fragments SQL nécessaires à la recherche.
     *
     * Retourne :
     * - la clause WHERE
     * - les paramètres à binder
     * - le rôle normalisé
     */
    private function buildSearchParts(PeopleSearch $s): array
    {
        $where = [];
        $bind  = [];

        if ($s->q !== '') {
            $where[] = "p.name LIKE :q";
            $bind[':q'] = '%' . $s->q . '%';
        }

        // Filtre selon le type principal de participation dans les films
        $role = $s->role ?? '';
        if ($role !== '') {
            switch ($role) {
                case 'actor':
                    $where[] = "p.person_id IN (SELECT DISTINCT mc.person_id FROM Movie_Casts mc)";
                    break;

                case 'crew':
                    $where[] = "p.person_id IN (SELECT DISTINCT mcr.person_id FROM Movie_Crews mcr)";
                    break;

                case 'director':
                case 'writer':
                case 'composer':
                    $bind[':job_name'] = $this->roleToJobName($role);
                    $where[] = <<<SQL
p.person_id IN (
  SELECT DISTINCT mcr.person_id
  FROM Movie_Crews mcr
  JOIN Jobs j ON j.job_id = mcr.job_id
  WHERE j.name = :job_name
)
SQL;
                    break;
            }
        }

        $whereSql = $where ? ('WHERE ' . implode(' AND ', $where)) : '';

        return [$whereSql, $bind, $role];
    }

    /**
     * Convertit un rôle applicatif en intitulé de job SQL.
     *
     * Exemple :
     * - director -> Director
     * - writer   -> Writer
     */
    private function roleToJobName(string $role): string
    {
        return match ($role) {
            'director' => 'Director',
            'writer'   => 'Writer',
            'composer' => 'Composer',
            default    => 'Director',
        };
    }

    /**
     * Retourne le champ SQL et la direction de tri à utiliser.
     * Certains tris utilisent un alias calculé dans le SELECT
     * (ex. movie_count).
     */
    private function orderBySql(string $sort, string $dir): array
    {
        $dir = (strtolower($dir) === 'desc') ? 'DESC' : 'ASC';

        return match ($sort) {
            'movies' => ['movie_count', $dir],  // alias SELECT -> OK en ORDER BY
            default  => ['p.name', $dir],
        };
    }

    /**
     * Construit la jointure SQL permettant de compter les films associés à une personne selon le rôle demandé.
     *
     * Le comptage varie selon qu'on filtre :
     * - le cast
     * - le crew
     * - un job précis
     * - ou l'ensemble des crédits
     */
    private function movieCountJoinSql(?string $role): string
    {
        return match ($role) {
            'actor' => <<<SQL
LEFT JOIN (
  SELECT mc.person_id, COUNT(DISTINCT mc.movie_id) AS movie_count
  FROM Movie_Casts mc
  GROUP BY mc.person_id
) cnt ON cnt.person_id = p.person_id
SQL,

            'crew' => <<<SQL
LEFT JOIN (
  SELECT mcr.person_id, COUNT(DISTINCT mcr.movie_id) AS movie_count
  FROM Movie_Crews mcr
  GROUP BY mcr.person_id
) cnt ON cnt.person_id = p.person_id
SQL,

            'director', 'writer', 'composer' => <<<SQL
LEFT JOIN (
  SELECT mcr.person_id, COUNT(DISTINCT mcr.movie_id) AS movie_count
  FROM Movie_Crews mcr
  JOIN Jobs j ON j.job_id = mcr.job_id
  WHERE j.name = :job_name
  GROUP BY mcr.person_id
) cnt ON cnt.person_id = p.person_id
SQL,

            default => <<<SQL
LEFT JOIN (
  SELECT t.person_id, COUNT(DISTINCT t.movie_id) AS movie_count
  FROM (
    SELECT mc.person_id, mc.movie_id FROM Movie_Casts mc
    UNION ALL
    SELECT mcr.person_id, mcr.movie_id FROM Movie_Crews mcr
  ) t
  GROUP BY t.person_id
) cnt ON cnt.person_id = p.person_id
SQL
        };
    }

    /**
     * Récupère les principaux films associés à un ensemble de personnes.
     * Cette méthode est utilisée pour enrichir les cartes de résultats avec quelques titres
     * représentatifs de leur filmographie.
     *
     * Le comportement varie selon le rôle sélectionné :
     * - actor
     * - crew
     * - director / writer / composer / etc
     */
    private function fetchTopMoviesForPeople(array $personIds, string $locale, ?string $role): array
    {
        $personIds = array_values(array_map('intval', $personIds));
        if (!$personIds) return [];

        $in = implode(',', array_fill(0, count($personIds), '?'));
        $needsJob = in_array($role, ['director','writer','composer'], true);

        // Construit dynamiquement la sous-requête associant personnes et films selon le rôle filtré
        if ($role === 'actor') {
            $personMovieSql = "SELECT DISTINCT mc.person_id, mc.movie_id FROM Movie_Casts mc WHERE mc.person_id IN ($in)";
        } elseif ($role === 'crew') {
            $personMovieSql = "SELECT DISTINCT mcr.person_id, mcr.movie_id FROM Movie_Crews mcr WHERE mcr.person_id IN ($in)";
        } elseif ($needsJob) {
            $personMovieSql = <<<SQL
SELECT DISTINCT mcr.person_id, mcr.movie_id
FROM Movie_Crews mcr
JOIN Jobs j ON j.job_id = mcr.job_id
WHERE mcr.person_id IN ($in) AND j.name = ?
SQL;
        } else {
            // Cas Cast + Crew
            $personMovieSql = <<<SQL
SELECT person_id, movie_id FROM (
  SELECT mc.person_id, mc.movie_id FROM Movie_Casts mc WHERE mc.person_id IN ($in)
  UNION
  SELECT mcr.person_id, mcr.movie_id FROM Movie_Crews mcr WHERE mcr.person_id IN ($in)
) t
SQL;
        }

        $sql = <<<SQL
SELECT
  pm.person_id,
  pm.movie_id,
  m.release_date,
  m.poster_path,
  COALESCE(t_loc.title, t_org.title) AS title,
  COUNT(*) OVER (PARTITION BY pm.person_id) AS total_movies
FROM ( $personMovieSql ) pm
    
JOIN Movies m ON m.movie_id = pm.movie_id
    
LEFT JOIN MovieCard_Translations t_loc
  ON t_loc.movie_id = pm.movie_id AND t_loc.locale_lang_id = ?
    
LEFT JOIN MovieCard_Translations t_org
  ON t_org.movie_id = pm.movie_id AND t_org.is_original = 1

ORDER BY
  pm.person_id ASC,
  title ASC,                -- TODO: remplacer par m.vote_count DESC
  pm.movie_id ASC;
SQL;

        $st = $this->pdo->prepare($sql);

        $i = 1;

        // Bind personIds autant de fois que "?" apparaît dans personMovieSql
        // Lie les identifiants de personnes à tous les placeholders nécessaires
        $numPidPlaceholders = substr_count($personMovieSql, '?');
        $times = (int)($numPidPlaceholders / max(1, count($personIds)));

        for ($t = 0; $t < $times; $t++) {
            foreach ($personIds as $pid) {
                $st->bindValue($i++, $pid, PDO::PARAM_INT);
            }
        }

        // Bind job_name si présent (director/writer/composer)
        if ($needsJob) {
            $st->bindValue($i++, $this->roleToJobName((string)$role));
        }

        // Bind locale (toujours)
        $st->bindValue($i++, $locale);

        $st->execute();
        $rows = $st->fetchAll(PDO::FETCH_ASSOC) ?: [];

        // Regroupe les films par personne et conserve seulement les 5 premiers
        $out = [];
        foreach ($rows as $r) {
            $pid = (int)$r['person_id'];

            $out[$pid] ??= [
                'total' => (int)$r['total_movies'],
                'top'   => []
            ];

            if (count($out[$pid]['top']) < 5) {
                $out[$pid]['top'][] = [
                    'movie_id' => (int)$r['movie_id'],
                    'title' => $r['title'],
                    'release_date' => $r['release_date'],
                    'poster_url' => TmdbImage::poster($r['poster_path'], 'w342'),
                ];
            }
        }

        return $out;
    }

    /**
     * Récupère les informations principales d'une personne.
     *
     * Retourne les champs actuellement disponibles en base ainsi que certaines clés supplémentaires prévues
     * pour l'intégration Twig, même si elles ne sont pas encore alimentées par le schéma courant.
     */
    public function getPerson(int $personId, string $locale): ?array
    {
        $sql = <<<SQL
SELECT
  p.person_id,
  p.tmdb_id,
  p.name,
  p.profile_path,

  p.birthday,
  p.deathday,

  p.biography,
  p.original_name

FROM Peoples p
WHERE p.person_id = :pid
LIMIT 1
SQL;

        $st = $this->pdo->prepare($sql);
        $st->bindValue(':pid', $personId, PDO::PARAM_INT);
        $st->execute();

        $row = $st->fetch(PDO::FETCH_ASSOC);
        if (!$row) {
            return null;
        }

        // Champs “à venir BD” : on renvoie quand même les clés pour Twig
        $row['place_of_birth'] = null;
        $row['known_for_department'] = null;
        $row['homepage'] = null;
        $row['also_known_as'] = [];

        // Normalisation légère (optionnel mais pratique) pour simplifier l'utilisation côté Twig
        $row['birthday'] = $row['birthday'] ?: null;
        $row['deathday'] = $row['deathday'] ?: null;
        $row['biography'] = $row['biography'] ?: null;
        $row['original_name'] = $row['original_name'] ?: null;
        $row['profile_url'] = TmdbImage::poster(is_string($row['profile_path']) ? $row['profile_path'] : null,
            'original');
            //TmdbImage::profile($row['profile_path']);

        return $row;
    }

    /**
     * Récupère la filmographie d'une personne, groupée par rôle.
     *
     * Les films sont séparés entre :
     * - participation comme acteur
     * - crédits techniques regroupés par job (Director, Writer, etc.)
     *
     * Le résultat est organisé pour être exploité directement dans la page détail personne.
     */
    public function getMoviesByJob(int $personId, string $locale): array
    {
        // 1) Filmographie comme acteur
        $sqlActor = <<<SQL
SELECT
  m.movie_id,
  m.release_date,
  m.poster_path,
  COALESCE(t_loc.title, t_org.title) AS title
FROM Movie_Casts mc
JOIN Movies m ON m.movie_id = mc.movie_id
LEFT JOIN MovieCard_Translations t_loc
  ON t_loc.movie_id = m.movie_id AND t_loc.locale_lang_id = :locale
LEFT JOIN MovieCard_Translations t_org
  ON t_org.movie_id = m.movie_id AND t_org.is_original = 1
WHERE mc.person_id = :pid
ORDER BY
  (m.release_date IS NULL) ASC,
  m.release_date DESC,
  m.movie_id DESC
SQL;

        $st = $this->pdo->prepare($sqlActor);
        $st->bindValue(':pid', $personId, PDO::PARAM_INT);
        $st->bindValue(':locale', $locale);
        $st->execute();

        $actorRows = $st->fetchAll(PDO::FETCH_ASSOC) ?: [];

        // Normaliser comme crew (clé poster_path garantie)
        $actor = [];
        foreach ($actorRows as $r) {
            $actor[] = [
                'movie_id'     => (int)$r['movie_id'],
                'title'        => (string)($r['title'] ?? ''),
                'release_date' => $r['release_date'] ?: null,
                'poster_path'  => $r['poster_path'] ?: null,
            ];
        }


        // 2) Crew par job (Director/Writer/Composer/etc.)
        $sqlCrew = <<<SQL
SELECT
  j.name AS job_name,
  m.movie_id,
  m.release_date,
  m.poster_path,
  COALESCE(t_loc.title, t_org.title) AS title
FROM Movie_Crews mcr
JOIN Jobs j ON j.job_id = mcr.job_id
JOIN Movies m ON m.movie_id = mcr.movie_id
LEFT JOIN MovieCard_Translations t_loc
  ON t_loc.movie_id = m.movie_id AND t_loc.locale_lang_id = :locale
LEFT JOIN MovieCard_Translations t_org
  ON t_org.movie_id = m.movie_id AND t_org.is_original = 1
WHERE mcr.person_id = :pid
ORDER BY
  j.name ASC,
  (m.release_date IS NULL) ASC,
  m.release_date DESC,
  m.movie_id DESC
SQL;

        $st = $this->pdo->prepare($sqlCrew);
        $st->bindValue(':pid', $personId, PDO::PARAM_INT);
        $st->bindValue(':locale', $locale);
        $st->execute();
        $crewRows = $st->fetchAll(PDO::FETCH_ASSOC) ?: [];

        // 3) Regroupement des résultats par rôle / job
        $out = [];

        if ($actor) {
            $out['Actor'] = $this->dedupeMovies($actor);
        }

        foreach ($crewRows as $r) {
            $job = (string)($r['job_name'] ?? '');
            if ($job === '') continue;

            $out[$job] ??= [];
            $out[$job][] = [
                'movie_id' => (int)$r['movie_id'],
                'title' => (string)($r['title'] ?? ''),
                'release_date' => $r['release_date'] ?: null,
                'poster_path' => $r['poster_path'] ?: null,
            ];
        }

        // Dédoublonnage par job (si la personne a 2 crédits identiques, etc.)
        foreach ($out as $job => $movies) {
            $out[$job] = $this->dedupeMovies($movies);
        }

        // Option: mettre en avant certains jobs si présents
        $priority = ['Actor', 'Director', 'Writer', 'Producer', 'Executive Producer', 'Composer'];

        // Met en avant certains rôles clés dans l'ordre d'affichage
        uksort($out, static function ($a, $b) use ($priority) {
            $ia = array_search($a, $priority, true);
            $ib = array_search($b, $priority, true);
            $ia = ($ia === false) ? 999 : $ia;
            $ib = ($ib === false) ? 999 : $ib;
            if ($ia !== $ib) return $ia <=> $ib;
            return strcasecmp($a, $b);
        });

        return $out;
    }

    /**
     * Supprime les doublons d'une liste de films et hydrate les URLs d'affiche.
     * Cette étape garantit une structure propre pour l'affichage Twig
     *
     * @param array<int,array<string,mixed>> $movies
     * @return array<int,array<string,mixed>>
     */
    private function dedupeMovies(array $movies): array
    {
        $seen = [];
        $out = [];

        foreach ($movies as $m) {
            $id = (int)($m['movie_id'] ?? 0);
            if ($id <= 0) continue;
            if (isset($seen[$id])) continue;

            $seen[$id] = true;

            $posterPath = $m['poster_path'] ?? null;

            $out[] = [
                'movie_id' => $id,
                'title' => (string)($m['title'] ?? ''),
                'release_date' => $m['release_date'] ?: null,
                'poster_path'  => is_string($posterPath) ? $posterPath : null,
                'poster_url' => TmdbImage::poster(is_string($posterPath) ? $posterPath : null, 'w342'),
            ];
        }

        return $out;
    }

}
