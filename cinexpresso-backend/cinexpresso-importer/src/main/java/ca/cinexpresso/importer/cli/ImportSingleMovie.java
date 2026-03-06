package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.services.MovieImportService;

// Usage (exemple) :
// mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportSingleMovie" -Dexec.args="550 en-US"

public class ImportSingleMovie {

    public static void main(String[] args) {
        try {
        	
            if (args.length < 1) {
                System.err.println("Usage: mvn exec:java -Dexec.mainClass=\"ca.cinexpresso.importer.cli.ImportSingleMovie\" -Dexec.args=\"<tmdbId> [locale]\"");
                System.exit(1);
            }

            int tmdbId = Integer.parseInt(args[0]);
            String locale = args.length >= 2 ? args[1] : "en-US";

            Config config = Config.getInstance();
            Database.init(config);
            
            MovieImportService svc = new MovieImportService(config);

            int movieId = svc.importMovie(tmdbId, locale);
            Log.info("Done. Internal movie_id=%d", movieId);

        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
        Database.shutdown();
    }
}
