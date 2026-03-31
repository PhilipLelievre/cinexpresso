<?php
declare(strict_types=1);

namespace Cinexpresso\Web\View;

use Twig\Environment;
use Twig\Loader\FilesystemLoader;
use Twig\Extension\DebugExtension;
use Cinexpresso\Web\View\Twig\UrlExtension;
use Cinexpresso\Web\View\Twig\PeopleExtension;
use Twig\TwigFunction;

/**
 * TwigFactory : Factory responsable de la création et configuration de l'environnement Twig.
 *
 * Cette classe centralise l'initialisation du moteur de templates utilisé par l'application web Cinexpresso.
 *
 * Elle configure :
 * - le loader de templates
 * - les options d'environnement Twig
 * - les extensions Twig personnalisées
 * - certaines fonctions utilitaires (ex : images Tmdb)
 */
final class TwigFactory
{
    /**
     * Crée et retourne une instance configurée de l'environnement Twig.
     *
     * Cette méthode initialise :
     * - Système de chargement des templates
     * - Options d'exécution Twig (cache, debug, reload)
     * - Extensions personnalisées de l'application
     */
    public static function create(): Environment
    {
        // Détermine si l'application est exécutée en environnement de développement
        $isDev = ($_ENV['APP_ENV'] ?? 'prod') === 'dev';

        // Loader Twig pointant vers le dossier contenant les templates
        $loader = new FilesystemLoader(__DIR__ . '/../../templates');

        // Configuration de base de l'environnement Twig
        $twig = new Environment($loader, [
            'cache' => false,          // plus tard: __DIR__.'/../../storage/cache/twig'
            'debug' => true,
            'auto_reload' => true,
        ]);

        // Ajoute les fonctionnalités de debug Twig (dump(), etc.) en mode développement
        if ($isDev) {
            $twig->addExtension(new DebugExtension());
        }

        // Extensions Twig spécifiques à l'application Cinexpresso
        $twig->addExtension(new UrlExtension());
        $twig->addExtension(new PeopleExtension());

        // Helpers (fonctions) Twig utilitaires pour générer des URLs d'images TMDb
        // - tmdb_profile : Génère l'URL d'une image de profil provenant de TMDb.
        $twig->addFunction(new TwigFunction('tmdb_profile',
            static function (?string $path, int $w = 185, ?string $fallback = '/assets/img/profile-placeholder.png'):
            string {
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
