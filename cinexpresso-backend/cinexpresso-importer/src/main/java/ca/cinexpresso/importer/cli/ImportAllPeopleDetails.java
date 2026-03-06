package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.models.PersonRef;
import ca.cinexpresso.importer.repository.PeopleRepository;
import ca.cinexpresso.importer.services.PeopleDetailsImportService;
import ca.cinexpresso.importer.tmdb.TmdbClient;

import java.util.List;

public class ImportAllPeopleDetails {

    public static void main(String[] args) throws Exception {
        int limit = 0;           // no limit
        String locale = "en-US";

        if (args.length >= 1) {
            try { limit = Integer.parseInt(args[0]); } catch (NumberFormatException ignored) {}
        }
        if (args.length >= 2) {
            locale = args[1];
        }

        Config config = Config.getInstance();
        TmdbClient tmdbClient = new TmdbClient(config);
        PeopleRepository peopleRepo = new PeopleRepository();

        PeopleDetailsImportService service = new PeopleDetailsImportService(tmdbClient, peopleRepo);

        List<PersonRef> targets = peopleRepo.findAllNeedingDetails(limit);
        Log.info("Found %d people needing details (limit=%d)", targets.size(), limit);

        int ok = 0;
        for (PersonRef p : targets) {
            try {
                service.importPersonDetails(p.personId(), p.tmdbId(), locale);
                ok++;
                if (ok % 25 == 0) {
                    Log.info("Progress: %d / %d", ok, targets.size());
                }
            } catch (Exception e) {
                Log.warn("Failed person_id=%d tmdb_id=%d : %s", p.personId(), p.tmdbId(), e.getMessage());
            }
        }

        Log.info("Done. Updated %d / %d people.", ok, targets.size());
    }
}
