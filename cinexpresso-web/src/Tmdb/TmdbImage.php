<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Tmdb;

final class TmdbImage
{
    private const BASE = 'https://image.tmdb.org/t/p/';

    public static function poster(?string $path, string $size = 'w500'): ?string
    {
        return $path ? self::BASE . $size . $path : null;
    }

    public static function profile(?string $path, string $size = 'w185'): ?string
    {
        return $path ? self::BASE . $size . $path : null;
    }

    public static function backdrop(?string $path, string $size = 'w780'): ?string
    {
        return $path ? self::BASE . $size . $path : null;
    }
}
