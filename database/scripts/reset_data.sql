USE cinexpresso_v2;

SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- VIDAGE COMPLET (sauf tables de référence à conserver)
-- Tables conservées :
-- Jobs, Countries, Languages, Locale_Languages, Genres, Parent_Genre_Relations
-- ---------------------------------------------------------------------

TRUNCATE TABLE Movie_Crews;
TRUNCATE TABLE Movie_Casts;

TRUNCATE TABLE People_AlternativeNames;

TRUNCATE TABLE MovieCard_Translations;

TRUNCATE TABLE Movie_Audio_Languages;
TRUNCATE TABLE Movie_Genres;
TRUNCATE TABLE Movie_Countries;
TRUNCATE TABLE Movie_Companies;

TRUNCATE TABLE Peoples;
TRUNCATE TABLE Movies;

TRUNCATE TABLE Production_Companies;
TRUNCATE TABLE Collections;

SET FOREIGN_KEY_CHECKS = 1;
