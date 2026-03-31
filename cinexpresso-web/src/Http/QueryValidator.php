<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Http;

/**
 * QueryValidator : Valide et normalise les paramêtres de requête HTTP.
 * La classe sert à centraliser les règles de validation (query params) dans l'url
 * (page, tri, filtres...)
 *
 * But :
 * - Éviter de répéter la validation dans les controleurs
 * - Normalisation des variables avant leur utilisation applicative
 */
final class QueryValidator
{
    /** Paramêtres bruts de la requête
     *  @var array<string,mixed> */
    private array $query;

    /** Liste des erreurs de validation par champ
     *  @var array<string,string> */
    private array $errors = [];

    /** @param array<string,mixed> $query */
    public function __construct(array $query)
    {
        $this->query = $query;
    }

    /** Retourne la liste des erreurs cumulées
     * @return array<string,string> */
    public function errors(): array
    {
        return $this->errors;
    }

    /** Enregistre une erreur de validation pour un champ.
     *  On garde volontairement une seule erreur par champ pour eviter la redondance.
     */
    public function error(string $field, string $message): void
    {
        // garder 1 erreur par champ (simple)
        $this->errors[$field] = $message;
    }

    /** Valide (normalise) une chaine de caractères
     * @param string $default : Retourne cette valeur par défaut si le champ est absent ou vide.
     * @param bool $trim : Option de trim (ou non) la valeur
     * @param int $maxLen : Tronque la chaîne si elle dépasse la longueur maximale
     */
    public function string(string $key, int $maxLen, bool $trim, string $default): string
    {
        // Retourne la valeur par défaut si le champ est vide ou absent.
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return $default;
        }
        if (!is_string($raw)) {
            $this->error($key, 'Valeur invalide.');
            return $default;
        }

        // Trim
        $val = $trim ? trim($raw) : $raw;

        // Tronquage (longueur max)
        if (mb_strlen($val) > $maxLen) {
            $val = mb_substr($val, 0, $maxLen);
        }
        return $val;
    }

    /** Valide (normalise) un entier avec bornes
     * @param int $default : Retourne cette valeur par défaut si le champ est absent, vide ou invalide.
     * @param int $min, $max : Bornes minimale & maximale
     */
    public function int(string $key, int $min, int $max, int $default): int
    {
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return $default;
        }
        $n = $this->toInt($raw);
        if ($n === null) {
            $this->error($key, 'Doit être un entier.');
            return $default;
        }
        if ($n < $min || $n > $max) {
            $this->error($key, "Doit être entre $min et $max.");
            return $default;
        }
        return $n;
    }

    /** Valide (normalise) un entier optionnel avec bornes.
     *  Retourne la valeur null si le champ est absent, vide ou invalide.
     * @param int $min, $max : Borne minimale & maximale
     */
    public function intNullable(string $key, int $min, int $max): ?int
    {
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return null;
        }
        $n = $this->toInt($raw);
        if ($n === null) {
            $this->error($key, 'Doit être un entier.');
            return null;
        }
        if ($n < $min || $n > $max) {
            $this->error($key, "Doit être entre $min et $max.");
            return null;
        }
        return $n;
    }

    /** Valide une liste d'entiers
     *  Formats acceptés :
     *  - genreIds=1,2,3
     *  ou
     *  - genreIds[]=1&genreIds[]=2
     *
     * @param int $min, $max : Bornes Min/Max
     * @param int $maxCount : Nombre Max d'éléments
     * @return int[]
     */
    public function intList(string $key, int $min, int $max, int $maxCount): array
    {
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return [];
        }

        $items = [];
        if (is_array($raw)) {
            $items = $raw;
        } elseif (is_string($raw)) {
            $items = preg_split('/[,\s]+/', trim($raw)) ?: [];
        } else {
            $this->error($key, 'Liste invalide.');
            return [];
        }

        $out = [];
        foreach ($items as $it) {
            if ($it === '' || $it === null) {
                continue;
            }
            $n = $this->toInt($it);
            if ($n === null) {
                $this->error($key, 'Liste contient une valeur non entière.');
                return [];
            }
            if ($n < $min || $n > $max) {
                $this->error($key, "Liste contient un id hors bornes ($min..$max).");
                return [];
            }
            $out[] = $n;
            if (count($out) > $maxCount) {
                $this->error($key, "Maximum $maxCount éléments.");
                return [];
            }
        }

        // Déduplique et trie la liste pour obtenir une représentation stable Déduplique
        // et trie la liste pour obtenir une représentation stable
        $out = array_values(array_unique($out));
        sort($out);

        return $out;
    }

    /** Valide une valeur parmis une liste de choix permis.
     *  Utile pour les champs comme le tri ou le rôle.
     */
    public function enum(string $key, array $allowed, string $default): string
    {
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return $default;
        }
        if (!is_string($raw)) {
            $this->error($key, 'Valeur invalide.');
            return $default;
        }
        if (!in_array($raw, $allowed, true)) {
            $this->error($key, 'Valeur non permise.');
            return $default;
        }
        return $raw;
    }

    /** Valide une chaîne optionnelle à l'aide d'un REGEX (expression régulière)
     * @param string $pattern : REGEX Pattern
     * @param string|null $normalize : 'lower' / 'upper'
     * @return string|null
     */
    public function regexNullable(string $key, string $pattern, ?string $normalize = null): ?string
    {
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return null;
        }
        if (!is_string($raw)) {
            $this->error($key, 'Valeur invalide.');
            return null;
        }

        $val = trim($raw);
        if ($normalize === 'lower') $val = mb_strtolower($val);
        if ($normalize === 'upper') $val = mb_strtoupper($val);

        if (!preg_match($pattern, $val)) {
            $this->error($key, 'Format invalide.');
            return null;
        }
        return $val;
    }

    /** Convertit une valeur brute en entier (si son format est valide)
     *
     */
    private function toInt(mixed $raw): ?int
    {
        if (is_int($raw)) return $raw;
        if (!is_string($raw)) return null;
        $s = trim($raw);
        if ($s === '') return null;

        // accepte +123 mais refuse "12abc"
        if (!preg_match('/^[+-]?\d+$/', $s)) return null;

        // cast safe (PHP int)
        return (int)$s;
    }

    /** Valide et normalise les paramètres de recherche pour la page People.
     *  Retourne :
     *  - Un tableau des valeurs prêtes à être réutilisées par l'application.
     *  - Un tableau d'erreurs éventuelles
     */
    public static function people(array $q): array
    {
        $v = new self($q);

        $out = [
            'q'       => $v->string('q', 200, true, ''),
            'role'    => $v->enum('role', ['actor','director','writer','composer','crew'], ''),
            'sort'    => $v->enum('sort', ['name','movies','popularity'], 'name'),
            'dir'     => $v->enum('dir', ['asc','desc'], 'asc'),
            'page'    => $v->int('page', 1, 1000000, 1),
            'perPage' => $v->int('perPage', 1, 96, 24),
        ];

        $out['role'] = ($out['role'] === '') ? null : $out['role'];

        return [$out, $v->errors()];
    }


}
