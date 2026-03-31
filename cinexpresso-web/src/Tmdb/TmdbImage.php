<?php
declare(strict_types=1);

namespace Cinexpresso\Web\Tmdb;

/**
 * TmdbImage : Helper utilitaire pour générer les URLs d'images provenant de l'API Tmdb.
 *
 * Tmdb stocke uniquement les chemins d'images (ex: "/abc123.jpg").
 * Cette classe reconstruit l'URL complète en combinant :
 * - Base URL de TMDb
 * - Taille d'image souhaitée
 * - Chemin retourné par l'API.
 */
final class TmdbImage
{
    // URL de base du CDN (Content Delivery Network) d'images TMDb
    private const BASE = 'https://image.tmdb.org/t/p/';

    /**
     * Génère l'URL complète d'une affiche de film (poster).
     *
     * @param string|null $path : Chemin retourné par l'API TMDb
     * @param string $size : Taille de l'image (ex: w342, w500, original)
     */
    public static function poster(?string $path, string $size = 'w500'): ?string
    {
        return $path ? self::BASE . $size . $path : null;
    }

    // Génère l'URL complète d'une photo de profil (personne).
    public static function profile(?string $path, string $size = 'w185'): ?string
    {
        return $path ? self::BASE . $size . $path : null;
    }

    // Génère l'URL complète d'une image de fond (backdrop).
    public static function backdrop(?string $path, string $size = 'w780'): ?string
    {
        return $path ? self::BASE . $size . $path : null;
    }
}
