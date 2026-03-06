<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Http;

final class QueryValidator
{
    /** @var array<string,mixed> */
    private array $query;

    /** @var array<string,string> */
    private array $errors = [];

    /** @param array<string,mixed> $query */
    public function __construct(array $query)
    {
        $this->query = $query;
    }

    /** @return array<string,string> */
    public function errors(): array
    {
        return $this->errors;
    }

    public function error(string $field, string $message): void
    {
        // garder 1 erreur par champ (simple)
        $this->errors[$field] = $message;
    }

    public function string(string $key, int $maxLen, bool $trim, string $default): string
    {
        $raw = $this->query[$key] ?? null;
        if ($raw === null || $raw === '') {
            return $default;
        }
        if (!is_string($raw)) {
            $this->error($key, 'Valeur invalide.');
            return $default;
        }
        $val = $trim ? trim($raw) : $raw;
        if (mb_strlen($val) > $maxLen) {
            $val = mb_substr($val, 0, $maxLen);
        }
        return $val;
    }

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

    /**
     * Accepte genreIds=1,2,3 OU genreIds[]=1&genreIds[]=2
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

        // unique + tri pour stabilité (et cache)
        $out = array_values(array_unique($out));
        sort($out);

        return $out;
    }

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

    public static function people(array $q): array
    {
        // 🟡 MODIFIÉ: on réutilise le vrai système QueryValidator (instance)
        $v = new self($q);

        $out = [
            'q'       => $v->string('q', 200, true, ''),
            'role'    => $v->enum('role', ['actor','director','writer','composer','crew'], ''),
            'sort'    => $v->enum('sort', ['name','movies','popularity'], 'name'),
            'dir'     => $v->enum('dir', ['asc','desc'], 'asc'),
            'page'    => $v->int('page', 1, 1000000, 1),
            'perPage' => $v->int('perPage', 1, 96, 24),
        ];

        // 🟢 AJOUTÉ: normalisation — "" => null pour le repo
        $out['role'] = ($out['role'] === '') ? null : $out['role'];

        return [$out, $v->errors()];
    }


}
