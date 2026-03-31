DROP DATABASE IF EXISTS cinexpresso_v2;
CREATE DATABASE cinexpresso_v2 CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE cinexpresso_v2;
-- =====================================================================
--  Base Cinexpresso - Schéma Films / TMDb
-- =====================================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
--  TABLES DE RÉFÉRENCE
-- ---------------------------------------------------------------------

CREATE TABLE Countries (
    iso_2 CHAR(2) PRIMARY KEY,
    name  VARCHAR(65) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Languages (
    iso639_1 CHAR(2) PRIMARY KEY,
    name     VARCHAR(25) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Locale_Languages (
    code        CHAR(5) PRIMARY KEY,           -- ex: 'fr-CA', 'en-US'
    language_id CHAR(2) NOT NULL,
    region      CHAR(2) NULL,                  -- ex: 'CA', 'US'
    name        VARCHAR(40) NOT NULL,
    CONSTRAINT fk_locale_languages_lang
        FOREIGN KEY (language_id) REFERENCES Languages(iso639_1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Jobs (
    job_id      INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    department 	VARCHAR(30) NOT NULL,
    UNIQUE KEY uq_jobs (department, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
--  description	TEXT NULL											(Éventuellement -> Version Editoriale)

CREATE TABLE Genres (
    genre_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tmdb_id  INT UNSIGNED UNIQUE NULL,
    name     VARCHAR(40) NOT NULL,
    slug     VARCHAR(60) NOT NULL UNIQUE,
    isNiche  TINYINT(1) NOT NULL DEFAULT 0,
    source   VARCHAR(40) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Parent_Genre_Relations (
    child_id  INT UNSIGNED NOT NULL,
    parent_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (child_id, parent_id),
    CONSTRAINT fk_pgr_child
        FOREIGN KEY (child_id)  REFERENCES Genres(genre_id),
    CONSTRAINT fk_pgr_parent
        FOREIGN KEY (parent_id) REFERENCES Genres(genre_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
--  ENTITÉS PRINCIPALES
-- ---------------------------------------------------------------------
CREATE TABLE Collections (													-- v2
    collection_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tmdb_id        INT UNSIGNED NOT NULL,
    name           VARCHAR(150) NULL,
    overview	   TEXT NULL,
    poster_path    VARCHAR(255) NULL,
    backdrop_path  VARCHAR(255) NULL,
    UNIQUE KEY uq_collections_tmdb (tmdb_id),
    KEY idx_collections_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


CREATE TABLE Production_Companies (
    company_id        INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tmdb_id           INT UNSIGNED UNIQUE NULL,
    name              VARCHAR(200) NULL,
    logo_path		  VARCHAR(255) NULL,									-- v2
    homepage		  VARCHAR(255) NULL,									-- v2
    headquarters	  VARCHAR(150) NULL,									-- v2
    parent_comp_id	  INT UNSIGNED NULL,									-- v2
    origin_country_id CHAR(2) NULL,
    CONSTRAINT fk_prod_comp_country
        FOREIGN KEY (origin_country_id) REFERENCES Countries(iso_2)
        ON DELETE SET NULL,
    CONSTRAINT fk_companies_parent											-- v2
        FOREIGN KEY (parent_comp_id) 
        REFERENCES Production_Companies(company_id)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
--  overview	 	  TEXT NULL										(Éventuellement -> Version Editoriale)

CREATE TABLE Movies (
    movie_id        INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tmdb_id         INT UNSIGNED UNIQUE NULL,
    release_date    DATE NULL,
    runtime         SMALLINT UNSIGNED NULL,
    budget          BIGINT UNSIGNED NULL,
    revenue         BIGINT UNSIGNED NULL,
    poster_path     VARCHAR(255) NULL,
    backdrop_path   VARCHAR(255) NULL,
    trailer_youtube_k VARCHAR(20) NULL,
    homepage		VARCHAR(255) NULL,										-- v2
    vote_average 	DECIMAL(4,2) NULL,										-- v2
	vote_count   	INT UNSIGNED NULL,										-- v2
	popularity 		DECIMAL(8,3) NULL,										-- v2
    collection_id 	INT UNSIGNED NULL,										-- v2
    imdb_id			CHAR(32) UNIQUE NULL,									-- v2
	CONSTRAINT fk_movies_collection											-- v2
  		FOREIGN KEY (collection_id) REFERENCES Collections(collection_id)
  		ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Peoples (
    person_id     		INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tmdb_id       		INT UNSIGNED UNIQUE NULL,
    name          		VARCHAR(200) NOT NULL,
    birthday     		DATE NULL,
    deathday      		DATE NULL,
    biography     		TEXT NULL,
    profile_path  		VARCHAR(255) NULL,
    original_name 		VARCHAR(200) NULL,
    gender        		TINYINT UNSIGNED NULL,  -- 0,1,2,3 selon TMDb
    place_of_birth		VARCHAR(100) NULL,									-- v2
    homepage			VARCHAR(255) NULL,									-- v2
    known_for_department VARCHAR(20) NULL,									-- v2
    popularity			DECIMAL(8,3) NULL,									-- V2
    imdb_id				CHAR(32) UNIQUE NULL								-- v2
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
--  RELATIONS MOVIE <-> AUTRES
-- ---------------------------------------------------------------------

CREATE TABLE Movie_Companies (
    movie_id   INT UNSIGNED NOT NULL,
    company_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (movie_id, company_id),
    CONSTRAINT fk_movie_comp_movie
        FOREIGN KEY (movie_id)   REFERENCES Movies(movie_id),
    CONSTRAINT fk_movie_comp_company
        FOREIGN KEY (company_id) REFERENCES Production_Companies(company_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Movie_Countries (
    movie_id     INT UNSIGNED NOT NULL,
    countries_id CHAR(2) NOT NULL,
    is_original  TINYINT(1) NOT NULL DEFAULT 0,								-- v2
    PRIMARY KEY (movie_id, countries_id),
    CONSTRAINT fk_movie_countries_movie
        FOREIGN KEY (movie_id)     REFERENCES Movies(movie_id),
    CONSTRAINT fk_movie_countries_country
        FOREIGN KEY (countries_id) REFERENCES Countries(iso_2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Movie_Genres (
    movie_id INT UNSIGNED NOT NULL,
    genre_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (movie_id, genre_id),
    CONSTRAINT fk_movie_genres_movie
        FOREIGN KEY (movie_id) REFERENCES Movies(movie_id),
    CONSTRAINT fk_movie_genres_genre
        FOREIGN KEY (genre_id) REFERENCES Genres(genre_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Movie_Audio_Languages (
    movie_id   INT UNSIGNED NOT NULL,
    language_id CHAR(2) NOT NULL,          -- FK vers Languages
    is_primary TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (movie_id, language_id),
    CONSTRAINT fk_movie_audio_movie
        FOREIGN KEY (movie_id)   REFERENCES Movies(movie_id),
    CONSTRAINT fk_movie_audio_lang
        FOREIGN KEY (language_id) REFERENCES Languages(iso639_1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE MovieCard_Translations (
    movie_id       INT UNSIGNED NOT NULL,
    locale_lang_id CHAR(5) NOT NULL,       -- ex: fr-CA
    title          VARCHAR(200) NOT NULL,
    overview       TEXT NULL,
    tagline        VARCHAR(255) NULL,
    is_original    TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (movie_id, locale_lang_id),
    CONSTRAINT fk_moviecard_movie
        FOREIGN KEY (movie_id)       REFERENCES Movies(movie_id),
    CONSTRAINT fk_moviecard_locale
        FOREIGN KEY (locale_lang_id) REFERENCES Locale_Languages(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
--  RELATIONS PEOPLES <-> AUTRES
-- ---------------------------------------------------------------------
CREATE TABLE People_AlternativeNames (	-- Also Known As ...					v2
	name			VARCHAR(200) NOT NULL,
	person_id		INT UNSIGNED NOT NULL,
	PRIMARY KEY (name, person_id),
	CONSTRAINT fk_alternativename_person
        FOREIGN KEY (person_id) REFERENCES Peoples(person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
--  CAST & CREW
-- ---------------------------------------------------------------------

CREATE TABLE Movie_Casts (
    movie_id       INT UNSIGNED NOT NULL,
    person_id      INT UNSIGNED NOT NULL,
    character_name VARCHAR(200) NOT NULL DEFAULT '',
    cast_order     SMALLINT UNSIGNED NULL,
    PRIMARY KEY (movie_id, person_id, character_name),
    CONSTRAINT fk_movie_casts_movie
        FOREIGN KEY (movie_id)  REFERENCES Movies(movie_id),
    CONSTRAINT fk_movie_casts_person
        FOREIGN KEY (person_id) REFERENCES Peoples(person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE Movie_Crews (
    movie_id  INT UNSIGNED NOT NULL,
    person_id INT UNSIGNED NOT NULL,
    job_id    INT UNSIGNED NOT NULL,
    PRIMARY KEY (movie_id, person_id, job_id),
    CONSTRAINT fk_movie_crews_movie
        FOREIGN KEY (movie_id)  REFERENCES Movies(movie_id),
    CONSTRAINT fk_movie_crews_person
        FOREIGN KEY (person_id) REFERENCES Peoples(person_id),
    CONSTRAINT fk_movie_crews_job
        FOREIGN KEY (job_id)    REFERENCES Jobs(job_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET FOREIGN_KEY_CHECKS = 1;
