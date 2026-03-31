<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Repository;

use Cinexpresso\Web\Database;
use Cinexpresso\Web\Tmdb\TmdbImage;
use Cinexpresso\Web\Http\MovieSearch;
use PDO;

/**
 * MovieRepository : Repository responsable de l'accès aux données des films.
 *
 * Cette classe encapsule toutes les requêtes SQL nécessaires pour récupérer et rechercher
 * des films dans la base de données Cinexpresso.
 *
 * Responsabilités principales :
 * - récupération d'une page détaillée de film
 * - recherche paginée de films
 * - comptage des résultats pour pagination
 *
 * Elle agit comme couche d'accès aux données entre la logique applicative (controllers / search objects)
 * et la bd MariaDB.
 */
final class MovieRepository
{
    private PDO $pdo;

    /**
     * Initialise le repository avec la connexion PDO partagée.
     * La connexion est fournie par la classe Database afin de centraliser la configuration et
     * éviter de recréer plusieurs connexions.
     */
    public function __construct()
    {
        $this->pdo = Database::pdo();
    }

    /**
     * Récupère toutes les données nécessaires pour afficher la page d'un film.
     *
     * Cette méthode agrège plusieurs informations liées au film :
     * - données principales du film
     * - traduction de la carte film (avec fallback)
     * - genres
     * - langues audio
     * - pays de production
     * - casting principal
     * - équipe technique
     * - studios de production
     */
    public function getMoviePage(int $movieId, string $locale): ?array
    {
        // 1) Movie + meilleure card (locale fallback) + card originale
        $sql = <<<SQL
SELECT
  m.movie_id,
  m.tmdb_id,
  m.release_date,
  m.runtime,
  m.budget,
  m.revenue,
  m.poster_path,
  m.backdrop_path,
  m.trailer_youtube_k,

  c.title AS card_title,
  c.overview AS card_overview,
  c.tagline AS card_tagline,
  c.locale_lang_id AS card_locale,

  o.title AS orig_title,
  o.overview AS orig_overview,
  o.tagline AS orig_tagline,
  o.locale_lang_id AS orig_locale

FROM Movies m

LEFT JOIN MovieCard_Translations c
  ON c.movie_id = m.movie_id
 AND c.locale_lang_id = :locale

LEFT JOIN MovieCard_Translations o
  ON o.movie_id = m.movie_id
 AND o.is_original = 1

WHERE m.movie_id = :movie_id
LIMIT 1
SQL;

        $st = $this->pdo->prepare($sql);
        $st->execute([
            'movie_id' => $movieId,
            'locale' => $locale,
        ]);
        $row = $st->fetch();

        if (!$row) return null;

        // Fallback si pas de traduction dans la locale demandée:
        // on prend l’originale si dispo, sinon n’importe quelle (min locale)
        if ($row['card_title'] === null) {
            $row = $this->hydrateFallbackCard($row, $movieId);
        }

        // 2) Genres
        $genres = $this->fetchAll(
            "SELECT g.genre_id, g.name, g.slug, g.isNiche
             FROM Movie_Genres mg
             JOIN Genres g ON g.genre_id = mg.genre_id
             WHERE mg.movie_id = :movie_id
             ORDER BY g.isNiche ASC, g.name ASC",
            ['movie_id' => $movieId]
        );

        // 3) Audio languages
        $audioLangs = $this->fetchAll(
            "SELECT l.iso639_1, l.name, mal.is_primary
             FROM Movie_Audio_Languages mal
             JOIN Languages l ON l.iso639_1 = mal.language_id
             WHERE mal.movie_id = :movie_id
             ORDER BY mal.is_primary DESC, l.name ASC",
            ['movie_id' => $movieId]
        );

        // 4) Countries
        $countries = $this->fetchAll(
            "SELECT c.iso_2, c.name
             FROM Movie_Countries mc
             JOIN Countries c ON c.iso_2 = mc.countries_id
             WHERE mc.movie_id = :movie_id
             ORDER BY c.name ASC",
            ['movie_id' => $movieId]
        );

        // 5) Cast (top 20)
        $cast = $this->fetchAll(
            "SELECT p.person_id, p.name, p.profile_path, mc.character_name, mc.cast_order
             FROM Movie_Casts mc
             JOIN Peoples p ON p.person_id = mc.person_id
             WHERE mc.movie_id = :movie_id
             ORDER BY mc.cast_order ASC
             LIMIT 20",
            ['movie_id' => $movieId]
        );
        foreach ($cast as &$p) {
            $p['profile_url'] = TmdbImage::profile($p['profile_path'], 'original');
        }
        unset($p);

        // 6) Crew (focus: Director + Director of Photography + Producer etc.)
        // Tu peux adapter via Jobs.name
        $crew = $this->fetchAll(
            "SELECT p.person_id, p.name, p.profile_path, j.job_id, j.name AS job_name, j.department
             FROM Movie_Crews mc
             JOIN Peoples p ON p.person_id = mc.person_id
             JOIN Jobs j ON j.job_id = mc.job_id
             WHERE mc.movie_id = :movie_id
             ORDER BY
               (j.name = 'Director') DESC,
               (j.name = 'Director of Photography') DESC,
               j.department ASC,
               j.name ASC,
               p.name ASC",
            ['movie_id' => $movieId]
        );
        foreach ($crew as &$p) {
            $p['profile_url'] = TmdbImage::profile($p['profile_path'], 'w185');
        }
        unset($p);

        // 7) Production Companies (Studios)
        $studios = $this->fetchAll(
            "SELECT pc.company_id, pc.name
     FROM Movie_Companies mpc
     JOIN Production_Companies pc ON pc.company_id = mpc.company_id
     WHERE mpc.movie_id = :movie_id
     ORDER BY pc.name ASC",
            ['movie_id' => $movieId]
        );


        return [
            'movie' => [
                'movie_id' => (int)$row['movie_id'],
                'tmdb_id' => $row['tmdb_id'] !== null ? (int)$row['tmdb_id'] : null,
                'release_date' => $row['release_date'],
                'runtime' => $row['runtime'] !== null ? (int)$row['runtime'] : null,
                'budget' => $row['budget'],
                'revenue' => $row['revenue'],
                'poster_url' => TmdbImage::poster($row['poster_path'], 'w500'),
                'backdrop_url' => TmdbImage::backdrop($row['backdrop_path'], 'w780'),
                'trailer_youtube_k' => $row['trailer_youtube_k'],
            ],
            'card' => [
                'locale' => $row['card_locale'],
                'title' => $row['card_title'],
                'overview' => $row['card_overview'],
                'tagline' => $row['card_tagline'],
            ],
            'original_card' => [
                'locale' => $row['orig_locale'],
                'title' => $row['orig_title'],
                'overview' => $row['orig_overview'],
                'tagline' => $row['orig_tagline'],
            ],
            'genres' => $genres,
            'audio_languages' => $audioLangs,
            'countries' => $countries,
            'cast' => $cast,
            'crew' => $crew,
            'production_companies' => $studios,
        ];
    }

    /**
     * Applique une stratégie de fallback pour la movie card.
     *
     * Ordre de priorité :
     * 1. Traduction originale du film
     * 2. Première traduction disponible
     */
    private function hydrateFallbackCard(array $row, int $movieId): array
    {
        // 1) Original si elle existe déjà dans $row
        if ($row['orig_title'] !== null) {
            $row['card_title'] = $row['orig_title'];
            $row['card_overview'] = $row['orig_overview'];
            $row['card_tagline'] = $row['orig_tagline'];
            $row['card_locale'] = $row['orig_locale'];
            return $row;
        }

        // 2) Sinon: n’importe quelle traduction (ex la première par locale)
        $st = $this->pdo->prepare(
            "SELECT locale_lang_id, title, overview, tagline
             FROM MovieCard_Translations
             WHERE movie_id = :movie_id
             ORDER BY is_original DESC, locale_lang_id ASC
             LIMIT 1"
        );
        $st->execute(['movie_id' => $movieId]);
        $c = $st->fetch();

        if ($c) {
            $row['card_title'] = $c['title'];
            $row['card_overview'] = $c['overview'];
            $row['card_tagline'] = $c['tagline'];
            $row['card_locale'] = $c['locale_lang_id'];
        }

        return $row;
    }

    /**
     * Helper interne simplifiant l'exécution d'une requête SELECT.
     *
     * Prépare la requête, injecte les paramètres et retourne les résultats sous forme de tableau associatif.
     */
    private function fetchAll(string $sql, array $params): array
    {
        $st = $this->pdo->prepare($sql);
        $st->execute($params);
        return $st->fetchAll(PDO::FETCH_ASSOC);
    }

    /**
     * Exécute une recherche paginée de films selon les critères fournis.
     * La logique de construction SQL est déléguée à buildSearchSql().
     * Les résultats sont ensuite enrichis avec les URLs d'images TMDB.
     *
     * @return array<int, array<string,mixed>>
     */
    public function search(MovieSearch $s, string $locale): array
    {
        [$sql, $params] = $this->buildSearchSql($s, $locale, withLimit: true);

        $stmt = $this->pdo->prepare($sql);

        foreach ($params as $k => $v) {
            $type = is_int($v) ? PDO::PARAM_INT : PDO::PARAM_STR;
            $stmt->bindValue(':' . $k, $v, $type);
        }

        $stmt->execute();
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        // hydrate images
        foreach ($rows as &$r) {
            $r['poster_url'] = $r['poster_path'] ? TmdbImage::poster($r['poster_path'], 'w342') : null;
            $r['backdrop_url'] = $r['backdrop_path'] ? TmdbImage::backdrop($r['backdrop_path'], 'w780') : null;
        }
        unset($r);

        return $rows;
    }

    /**
     * Retourne le nombre total de films correspondant aux critères de recherche (utilisé pour la pagination).
     */
    public function count(MovieSearch $s, string $locale): int
    {
        [$sql, $params] = $this->buildCountSql($s, $locale);

        $stmt = $this->pdo->prepare($sql);
        foreach ($params as $k => $v) {
            $type = is_int($v) ? PDO::PARAM_INT : PDO::PARAM_STR;
            $stmt->bindValue(':' . $k, $v, $type);
        }

        $stmt->execute();
        return (int)$stmt->fetchColumn();
    }

    /**
     * Construit dynamiquement la requête SQL de recherche.
     *
     * Cette méthode applique les filtres suivants :
     * - texte (titre)
     * - année de sortie
     * - durée
     * - pays
     * - langue audio principale
     * - genres
     *
     * Elle applique également :
     * - le tri
     * - la pagination (LIMIT / OFFSET)
     *
     * @return array{0:string,1:array<string,int|string>}
     */
    private function buildSearchSql(MovieSearch $s, string $locale, bool $withLimit): array
    {
        $joins = [];
        $wheres = [];
        $params = [];

        // cards
        $joins[] = "LEFT JOIN MovieCard_Translations mc_loc
                    ON mc_loc.movie_id = m.movie_id AND mc_loc.locale_lang_id = :locale";
        $params['locale'] = $locale;

        $joins[] = "LEFT JOIN MovieCard_Translations mc_org
                    ON mc_org.movie_id = m.movie_id AND mc_org.is_original = 1";

        $sql = "
SELECT
  m.movie_id,
  m.release_date,
  m.runtime,
  m.budget,
  m.revenue,
  m.poster_path,
  m.backdrop_path,
  m.trailer_youtube_k,
  COALESCE(mc_loc.title, mc_org.title) AS card_title,
  COALESCE(mc_loc.overview, mc_org.overview) AS card_overview
FROM Movies m
" . implode("\n", $joins) . "\n";

        // q
        if ($s->q !== '') {
            $wheres[] = "(COALESCE(mc_loc.title, '') LIKE :q OR COALESCE(mc_org.title, '') LIKE :q)";
            $params['q'] = '%' . $s->q . '%';
        }

        // years (index-friendly)
        if ($s->yearMin !== null) {
            $wheres[] = "(m.release_date IS NOT NULL AND m.release_date >= :dateMin)";
            $params['dateMin'] = sprintf('%04d-01-01', $s->yearMin);
        }
        if ($s->yearMax !== null) {
            $wheres[] = "(m.release_date IS NOT NULL AND m.release_date <= :dateMax)";
            $params['dateMax'] = sprintf('%04d-12-31', $s->yearMax);
        }

        // runtime
        if ($s->runtimeMin !== null) {
            $wheres[] = "(m.runtime IS NOT NULL AND m.runtime >= :runtimeMin)";
            $params['runtimeMin'] = $s->runtimeMin;
        }
        if ($s->runtimeMax !== null) {
            $wheres[] = "(m.runtime IS NOT NULL AND m.runtime <= :runtimeMax)";
            $params['runtimeMax'] = $s->runtimeMax;
        }

        // country
        if ($s->country !== null) {
            $sql = str_replace(
                "FROM Movies m\n",
                "FROM Movies m\nINNER JOIN Movie_Countries mco
                 ON mco.movie_id = m.movie_id AND mco.countries_id = :country\n",
                $sql
            );
            $params['country'] = $s->country;
        }

        // lang = audio primary
        if ($s->lang !== null) {
            $sql = str_replace(
                "FROM Movies m\n",
                "FROM Movies m\nINNER JOIN Movie_Audio_Languages mal
                 ON mal.movie_id = m.movie_id AND mal.is_primary = 1 AND mal.language_id = :lang\n",
                $sql
            );
            $params['lang'] = $s->lang;
        }

        // genres (ANY)
        if ($s->genreIds !== []) {
            $in = [];
            foreach ($s->genreIds as $i => $gid) {
                $ph = 'g' . $i; // sans :
                $in[] = ':' . $ph;
                $params[$ph] = $gid;
            }

            $sql = str_replace(
                "FROM Movies m\n",
                "FROM Movies m\nINNER JOIN Movie_Genres mg
                 ON mg.movie_id = m.movie_id AND mg.genre_id IN (" . implode(',', $in) . ")\n",
                $sql
            );
        }

        if ($wheres) {
            $sql .= "WHERE " . implode("\n  AND ", $wheres) . "\n";
        }

        $sql .= "GROUP BY m.movie_id\n";

        $dir = ($s->dir === 'asc') ? 'ASC' : 'DESC';
        $orderBy = match ($s->sort) {
            'runtime'       => "m.runtime $dir, m.movie_id DESC",
            'revenue'       => "m.revenue $dir, m.movie_id DESC",
            'budget'        => "m.budget $dir, m.movie_id DESC",
            'title'         => "card_title $dir, m.movie_id DESC",
            'release_date'  => "m.release_date $dir, m.movie_id DESC",
            default         => "m.release_date DESC, m.movie_id DESC",
        };
        $sql .= "ORDER BY $orderBy\n";

        if ($withLimit) {
            $sql .= "LIMIT :limit OFFSET :offset\n";
            $params['limit'] = $s->perPage;
            $params['offset'] = $s->offset();
        }

        return [$sql, $params];
    }

    /**
     * Construit la requête SQL de comptage des résultats.
     * Cette méthode réutilise la requête de recherche puis la transforme pour retourner uniquement
     * le nombre total de films correspondants.
     *
     * @return array{0:string,1:array<string,int|string>}
     */
    private function buildCountSql(MovieSearch $s, string $locale): array
    {
        [$sql, $params] = $this->buildSearchSql($s, $locale, withLimit: false);

        $sql = preg_replace(
            '/^SELECT[\s\S]*?FROM Movies m/m',
            'SELECT COUNT(DISTINCT m.movie_id) AS cnt FROM Movies m',
            $sql
        ) ?? $sql;

        // enlève GROUP BY + ORDER BY
        $sql = preg_replace('/GROUP BY[\s\S]*$/m', '', $sql) ?? $sql;

        return [$sql, $params];
    }
}
