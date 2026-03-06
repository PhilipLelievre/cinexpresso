<?php
declare(strict_types=1);

namespace Cinexpresso\Web\View\Twig;

use Twig\Extension\AbstractExtension;
use Twig\TwigFunction;

final class UrlExtension extends AbstractExtension
{
    public function getFunctions(): array
    {
        return [
            new TwigFunction('path_with_query', [$this, 'pathWithQuery']),
        ];
    }

    /**
     * @param array<string,mixed> $query
     */
    public function pathWithQuery(string $path, array $query): string
    {
        // Enlève null / '' mais garde 0, "0", false (selon ton goût)
        $query = array_filter(
            $query,
            static fn($v) => $v !== null && $v !== ''
        );

        $qs = http_build_query($query);

        if ($qs === '') {
            return $path;
        }

        return $path . (str_contains($path, '?') ? '&' : '?') . $qs;
    }
}
