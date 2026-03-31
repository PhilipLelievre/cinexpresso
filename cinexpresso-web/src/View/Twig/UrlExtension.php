<?php
declare(strict_types=1);

namespace Cinexpresso\Web\View\Twig;

use Twig\Extension\AbstractExtension;
use Twig\TwigFunction;

/**
 * UrlExtension : Extension Twig fournissant des fonctions utilitaires liées aux URLs.
 * Permet de générer facilement des URLs contenant des paramètres de requête directement depuis les templates Twig.
 */
final class UrlExtension extends AbstractExtension
{
    // Enregistre les fonctions Twig exposées aux templates.
    public function getFunctions(): array
    {
        return [
            // Fonction Twig permettant de reconstruire une URL avec paramètres GET
            new TwigFunction('path_with_query', [$this, 'pathWithQuery']),
        ];
    }

    /**
     * Construit une URL en y ajoutant des paramètres de requête.
     *
     * Exemple :
     * path_with_query('/movies', {page: 2, q: 'alien'})
     * → /movies?page=2&q=alien
     *
     * @param array<string,mixed> $query
     */
    public function pathWithQuery(string $path, array $query): string
    {
        // Enlève null / '' (paramètres inutiles)
        $query = array_filter(
            $query,
            static fn($v) => $v !== null && $v !== ''
        );

        // Construit la chaîne de requête URL (query string)
        $qs = http_build_query($query);

        if ($qs === '') {
            return $path;
        }

        // Ajoute la query string au chemin en respectant la présence éventuelle d'un '?'
        return $path . (str_contains($path, '?') ? '&' : '?') . $qs;
    }
}
