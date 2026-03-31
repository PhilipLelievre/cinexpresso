package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.core.SimpleRateLimiter;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.PersonRef;
import ca.cinexpresso.importer.repository.PeopleRepository;
import ca.cinexpresso.importer.services.PeopleDetailsImportService;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.TmdbHttpException;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

// Usage (exemple) :
// mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportAllPeopleDetailsParallel" -Dexec.args="40 250 0 en-US"

// TODO : Déplacer la logique métier vers un service.

public class ImportAllPeopleDetailsParallel {

    public static void main(String[] args) throws Exception {
    	
        // args: [poolSize] [rps] [limit] [locale]
        int poolSize = 8;
        int rps = 3;       // safe default
        int limit = 0;     // 0 = no limit
        String locale = "en-US";

        if (args.length >= 1) poolSize = parseIntOr(args[0], poolSize);
        if (args.length >= 2) rps = parseIntOr(args[1], rps);
        if (args.length >= 3) limit = parseIntOr(args[2], limit);
        if (args.length >= 4) locale = args[3];
        
        

        Config config = Config.getInstance();
        Database.init(config);						// POOL de Connexions
        
        
        TmdbClient tmdbClient = new TmdbClient(config);
        PeopleRepository peopleRepo = new PeopleRepository();
        PeopleDetailsImportService service = new PeopleDetailsImportService(tmdbClient, peopleRepo);

        List<PersonRef> targets = peopleRepo.findAllNeedingDetails(limit);
        Log.info("Targets=%d | pool=%d | rps=%d | limit=%d | locale=%s",
                targets.size(), poolSize, rps, limit, locale);

        if (targets.isEmpty()) return;

        AtomicInteger ok = new AtomicInteger(0);
        AtomicInteger fail = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(poolSize);

        try (SimpleRateLimiter limiter = new SimpleRateLimiter(rps)) {

            CompletionService<Void> cs = new ExecutorCompletionService<>(executor);

            for (PersonRef p : targets) {
            	final String finalLocale = locale;
                cs.submit(() -> {
                    importOneWithRetry(service, limiter, p.personId(), p.tmdbId(), finalLocale);
                    int done = ok.incrementAndGet();
                    if (done % 25 == 0) {
                        Log.info("Progress: %d / %d", done, targets.size());
                    }
                    return null;
                });
            }

            // Collect results
            for (int i = 0; i < targets.size(); i++) {
                try {
                    cs.take().get();
                } catch (ExecutionException ee) {
                    fail.incrementAndGet();
                    Throwable cause = ee.getCause();
                    Log.warn("Task failed: %s", cause == null ? ee.getMessage() : cause.getMessage());
                }
            }
        } finally {
            executor.shutdownNow();
        }

        Log.info("Done. Updated ok=%d, failed=%d, total=%d",
                ok.get(), fail.get(), targets.size());
    }

    private static void importOneWithRetry(
            PeopleDetailsImportService service,
            SimpleRateLimiter limiter,
            int personId,
            int tmdbId,
            String locale
    ) throws Exception {

        int maxAttempts = 6;
        long backoffMs = 500;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                limiter.acquire();
                service.importPersonDetails(personId, tmdbId, locale);
                return;

            } catch (TmdbHttpException e) {
                int sc = e.getStatusCode();

                // 429 rate limit: respect Retry-After if present
                if (sc == 429) {
                    long waitSec = e.getRetryAfterSeconds() != null ? e.getRetryAfterSeconds() : 2;
                    Log.warn("429 for tmdb_id=%d (attempt %d/%d). Waiting %ds",
                            tmdbId, attempt, maxAttempts, waitSec);
                    Thread.sleep(waitSec * 1000);
                    continue;
                }

                // 5xx retry
                if (sc >= 500 && sc <= 599) {
                    Log.warn("TMDb %d for tmdb_id=%d (attempt %d/%d). Backoff %dms",
                            sc, tmdbId, attempt, maxAttempts, backoffMs);
                    Thread.sleep(backoffMs);
                    backoffMs = Math.min(backoffMs * 2, 8000);
                    continue;
                }

                // 404 etc: don't retry
                throw e;

            } catch (java.io.IOException e) {
                // network hiccup retry
                if (attempt == maxAttempts) throw e;
                Log.warn("IO error tmdb_id=%d (attempt %d/%d). Backoff %dms: %s",
                        tmdbId, attempt, maxAttempts, backoffMs, e.getMessage());
                Thread.sleep(backoffMs);
                backoffMs = Math.min(backoffMs * 2, 8000);
            }
        }
        Database.shutdown();									// Fin du POOL de Connexions
        throw new RuntimeException("Failed after retries tmdb_id=" + tmdbId);
    }

    private static int parseIntOr(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
    }
}
