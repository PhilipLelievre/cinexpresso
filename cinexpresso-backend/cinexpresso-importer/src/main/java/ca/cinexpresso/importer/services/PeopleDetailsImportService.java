package ca.cinexpresso.importer.services;

import ca.cinexpresso.importer.repository.PeopleRepository;
import ca.cinexpresso.importer.tmdb.TmdbClient;
import ca.cinexpresso.importer.tmdb.dto.TmdbPersonDetailsDto;

// Service pour l'importation des détails pour les crédits (Peoples)
// - importPersonDetails : importation des détails dans la bd selon son id db, id tmdb & locale code
public class PeopleDetailsImportService {

    private final TmdbClient tmdbClient;
    private final PeopleRepository peopleRepo;

    public PeopleDetailsImportService(TmdbClient tmdbClient, PeopleRepository peopleRepo) {
        this.tmdbClient = tmdbClient;
        this.peopleRepo = peopleRepo;
    }

    public void importPersonDetails(int personId, int tmdbPersonId, String locale) throws Exception {
        TmdbPersonDetailsDto dto = tmdbClient.fetchPersonById(tmdbPersonId, locale);
        peopleRepo.updateDetailsFromTmdb(personId, dto);
    }
}
