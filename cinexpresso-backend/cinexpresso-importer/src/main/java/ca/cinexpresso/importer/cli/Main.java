package ca.cinexpresso.importer.cli;

import ca.cinexpresso.importer.config.Config;
import ca.cinexpresso.importer.db.MovieDao;
import ca.cinexpresso.importer.tmdb.TmdbClient;

public class Main {

	public static void main(String[] args) throws Exception {
		// TODO Auto-generated method stub
//        if (args.length < 1) {
//            System.out.println("Usage: <tmdb_id> [language]");
//            return;
//        }
//
//        int tmdbId = Integer.parseInt(args[0]);
//        String language = (args.length >= 2) ? args[1] : "en-US";
//
//        Config config = Config.getInstance();       // Singleton
//
//        TmdbClient client = new TmdbClient(config);
//        MovieDao movieDao = new MovieDao();
//
//        TmdbImporter importer = new TmdbImporter(client, movieDao);
//        importer.importMovie(tmdbId, language);
		Config config = Config.getInstance();
		TmdbClient tmdb = new TmdbClient(config);
		var credits = tmdb.fetchCredits(808);
		System.out.println(credits.cast().size());
		System.out.println(credits.crew().size());

        

	}

}
