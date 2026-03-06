<?php
declare(strict_types=1);

namespace Cinexpresso\Web\View;

use Twig\Environment;
use Twig\Loader\FilesystemLoader;
use Twig\Extension\DebugExtension;
use Cinexpresso\Web\View\Twig\UrlExtension;
use Cinexpresso\Web\View\Twig\PeopleExtension;
use Twig\TwigFunction;


final class TwigFactory
{
    public static function create(): Environment
    {
        $isDev = ($_ENV['APP_ENV'] ?? 'prod') === 'dev';
        $loader = new FilesystemLoader(__DIR__ . '/../../templates');
        $twig = new Environment($loader, [
            'cache' => false,          // plus tard: __DIR__.'/../../storage/cache/twig'
            'debug' => true,
            'auto_reload' => true,
        ]);
        if ($isDev) {
            $twig->addExtension(new DebugExtension());
        }
        $twig->addExtension(new UrlExtension());
        $twig->addExtension(new PeopleExtension());

        // -----------------------------------------------------------------
        // TMDb image helpers
        // -----------------------------------------------------------------
        $twig->addFunction(new TwigFunction('tmdb_profile', static function (?string $path, int $w = 185, ?string $fallback = '/assets/img/profile-placeholder.png'): string {
            $path = $path ? trim($path) : '';
            if ($path === '') {
                return (string)$fallback;
            }
            // TMDb paths commencent par "/...", on garde tel quel
            return "https://image.tmdb.org/t/p/w{$w}{$path}";
        }));

        return $twig;
    }
}
