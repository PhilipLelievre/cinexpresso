<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Http;

final class MovieSearch
{
    public function __construct(
        public readonly string $q,
        public readonly ?int $yearMin,
        public readonly ?int $yearMax,
        public readonly ?int $runtimeMin,
        public readonly ?int $runtimeMax,
        /** @var int[] */
        public readonly array $genreIds,
        public readonly ?string $lang,       // ex: 'en', 'fr'
        public readonly ?string $country,    // ex: 'US', 'CA'
        public readonly string $sort,        // whitelist
        public readonly string $dir,         // 'asc'|'desc'
        public readonly int $page,
        public readonly int $pageSize,
    ) {}

    /**
     * @param array<string, mixed> $query $_GET
     * @return array{0: MovieSearch, 1: array<string,string>} [search, errors]
     */
    public static function fromQuery(array $query): array
    {
        $v = new QueryValidator($query);

        $q = $v->string('q', maxLen: 120, trim: true, default: '');
        // Optionnel: normaliser espaces multiples
        $q = preg_replace('/\s+/', ' ', $q) ?? $q;

        $yearMin = $v->intNullable('yearMin', min: 1870, max: 2100);
        $yearMax = $v->intNullable('yearMax', min: 1870, max: 2100);

        if ($yearMin !== null && $yearMax !== null && $yearMin > $yearMax) {
            $v->error('yearMin', 'yearMin doit être ≤ yearMax.');
        }

        $runtimeMin = $v->intNullable('runtimeMin', min: 1, max: 600);
        $runtimeMax = $v->intNullable('runtimeMax', min: 1, max: 600);

        if ($runtimeMin !== null && $runtimeMax !== null && $runtimeMin > $runtimeMax) {
            $v->error('runtimeMin', 'runtimeMin doit être ≤ runtimeMax.');
        }

        $genreIds = $v->intList('genreIds', min: 1, max: 1_000_000, maxCount: 25);

        $lang = $v->regexNullable('lang', pattern: '/^[a-z]{2}$/', normalize: 'lower');
        $country = $v->regexNullable('country', pattern: '/^[A-Z]{2}$/', normalize: 'upper');

        $sort = $v->enum('sort', allowed: [
            'release_date',
            'runtime',
            'revenue',
            'budget',
            'title',
        ], default: 'release_date');

        $dir = $v->enum('dir', allowed: ['asc', 'desc'], default: 'desc');

        $page = $v->int('page', min: 1, max: 10_000, default: 1);
        $pageSize = $v->int('pageSize', min: 6, max: 60, default: 24);

        $search = new self(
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
            pageSize: $pageSize,
        );

        return [$search, $v->errors()];
    }

    public function offset(): int
    {
        // page >= 1 garanti
        return ($this->page - 1) * $this->pageSize;
    }
}
