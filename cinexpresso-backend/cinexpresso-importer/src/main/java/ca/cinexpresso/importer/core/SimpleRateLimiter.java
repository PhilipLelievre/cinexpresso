package ca.cinexpresso.importer.core;

import java.util.concurrent.*;

// SimpleRateLimiter : limiteur de débit simple basé sur un système de permits.
//
// Rôle :
//	- Contrôler le nombre d’opérations autorisées par seconde.
//	- Protéger les appels externes (ex: API TMDB) contre le dépassement de quota.
//
// Implémentation :
//	- Utilise un Semaphore pour représenter les "permits" disponibles.
//	- Recharge automatiquement les permits chaque seconde via un scheduler.
//
// Usage typique :
//		limiter.acquire();
//		... (appeler l’API TMDB)
//
// Implémente AutoCloseable afin de permettre un arrêt propre du scheduler.

public class SimpleRateLimiter implements AutoCloseable {

	// Nombre maximal d’opérations autorisées par seconde.
    private final int permitsPerSecond;
    
    // Sémaphore représentant les permissions disponibles à l’instant T.
    private final Semaphore semaphore;
    
    // Scheduler chargé de recharger les permits chaque seconde.
    private final ScheduledExecutorService scheduler;

    // ------------------------------------------------------------
    // Constructeur : Initialise le rate limiter.
    //
    // Comportement :
    //  - Valide que permitsPerSecond > 0.
    //  - Initialise le sémaphore avec le nombre maximal de permits.
    //  - Crée un scheduler mono-thread (daemon) chargé de recharger les permits.
    //  - Toutes les secondes, restaure les permits manquants.
    // ------------------------------------------------------------
    public SimpleRateLimiter(int permitsPerSecond) {
        if (permitsPerSecond <= 0) throw new IllegalArgumentException("permitsPerSecond must be > 0");
        this.permitsPerSecond = permitsPerSecond;
        this.semaphore = new Semaphore(permitsPerSecond);

        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rate-limiter-refill");
            t.setDaemon(true);
            return t;
        });

        // Tâche périodique exécutée toutes les secondes :
        //  - Calcule le nombre de permits manquants.
        //  - Recharge uniquement les permits consommés.
        //  - Garantit un plafond strict de permitsPerSecond.
        this.scheduler.scheduleAtFixedRate(() -> {
            int missing = permitsPerSecond - semaphore.availablePermits();
            if (missing > 0) {
                semaphore.release(missing);
            }
        }, 1, 1, TimeUnit.SECONDS);
    }

    // ------------------------------------------------------------
    // Acquire : Bloque jusqu’à l’obtention d’un permit.
    // 			 Utilisé pour limiter un appel individuel (1 unité).
    // ------------------------------------------------------------
    public void acquire() throws InterruptedException {
        semaphore.acquire();
    }
    
    // ------------------------------------------------------------
    // Acquire avec # permits : Bloque jusqu’à l’obtention du nombre de permits demandé.
    // 							Implémentation simple : acquiert un permit à la fois.
    // ------------------------------------------------------------
    public void acquire(int permits) throws InterruptedException {
        for (int i = 0; i < permits; i++) semaphore.acquire();
    }

    // ------------------------------------------------------------
    // Close : Arrêt propre du scheduler.
    //
    // - Doit être appelé pour libérer le thread interne.
    // - Compatible avec try-with-resources grâce à AutoCloseable.
    // ------------------------------------------------------------
    @Override
    public void close() {
        scheduler.shutdownNow();
    }
}
