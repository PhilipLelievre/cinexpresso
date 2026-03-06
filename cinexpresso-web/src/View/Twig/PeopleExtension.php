<?php
declare(strict_types=1);

namespace Cinexpresso\Web\View\Twig;

use DateTimeImmutable;
use Exception;
use Twig\Extension\AbstractExtension;
use Twig\TwigFunction;


final class PeopleExtension extends AbstractExtension
{
    public function getFunctions(): array
    {
        return [
            new TwigFunction('age', [$this, 'age']),
        ];
    }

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
