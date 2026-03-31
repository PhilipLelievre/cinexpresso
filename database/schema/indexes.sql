CREATE INDEX IF NOT EXISTS idx_movies_release_date ON Movies (release_date);
CREATE INDEX IF NOT EXISTS idx_movies_runtime      ON Movies (runtime);

CREATE INDEX IF NOT EXISTS idx_mc_title_locale ON MovieCard_Translations (locale_lang_id, title);
CREATE INDEX IF NOT EXISTS idx_mc_original     ON MovieCard_Translations (movie_id, is_original);

CREATE INDEX IF NOT EXISTS idx_mg_genre ON Movie_Genres (genre_id, movie_id);
CREATE INDEX IF NOT EXISTS idx_mco_country ON Movie_Countries (countries_id, movie_id);

CREATE INDEX IF NOT EXISTS idx_mal_primary_lang ON Movie_Audio_Languages (language_id, is_primary, movie_id);
