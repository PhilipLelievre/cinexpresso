<?php
declare(strict_types=1);

namespace Cinexpresso\Web\View\Twig;

use DateTimeImmutable;
use Exception;
use Twig\Extension\AbstractExtension;
use Twig\TwigFunction;

/**
 * PeopleExtension : Extension Twig fournissant des fonctions utilitaires liées aux personnes.
 * Propose des helpers permettant de simplifier certains calculs directement dans les templates Twig.
 */
final class PeopleExtension extends AbstractExtension
{
    // Enregistre les fonctions Twig disponibles dans les templates.
    public function getFunctions(): array
    {
        return [
            // Fonction Twig permettant de calculer l'âge d'une personne
            new TwigFunction('age', [$this, 'age']),
        ];
    }

    // Calcule l'âge entre deux dates.
    public function age(?string $from, ?string $to = null): ?int
    {
        if ($from === null || trim($from) === '') {
            return null;
        }

        try {
            $start = new DateTimeImmutable($from);
            $end = ($to && trim($to) !== '')
                ? new DateTimeImmutable($to)
                : new DateTimeImmutable('now');

            return $start->diff($end)->y;
        } catch (Exception) {
            return null;
        }
    }
}
