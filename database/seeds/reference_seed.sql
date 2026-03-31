-- =====================================================================
-- Cinexpresso_v2 – Seed corrective UPDATE (safe, idempotent)
-- À exécuter APRÈS ton ancien script
-- ** IMPORTANT ** : Les chemins vers les fichiers CSV pour languages et countries doivent être modifier.
-- =====================================================================
SET NAMES utf8mb4;
USE cinexpresso_v2;

-- -------------------------------
-- 1) LANGUAGES (ISO 639-1) via CSV
-- -------------------------------
ALTER TABLE Languages
  MODIFY name VARCHAR(64) NOT NULL;

-- ** IMPORTANT ** : 
-- Adapter le chemin vers /database/seeds/csv/ selon l'environnement local (mettre le path absolu)
LOAD DATA LOCAL INFILE '[À ADAPTER]/Dev/cinexpresso/database/seeds/csv/languages.csv'
INTO TABLE Languages
FIELDS TERMINATED BY ','
ENCLOSED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 ROWS
(iso639_1, name);

-- -------------------------------
-- 2) COUNTRIES (ISO 3166-1 alpha-2) via CSV
-- -------------------------------
ALTER TABLE Countries
  MODIFY name VARCHAR(64) NOT NULL;

-- ** IMPORTANT ** : 
-- Adapter le chemin vers /database/seeds/csv/ selon l'environnement local (mettre le path absolu)
LOAD DATA LOCAL INFILE '[À ADAPTER]/cinexpresso/database/seeds/csv/countries.csv'
INTO TABLE Countries
FIELDS TERMINATED BY ','
ENCLOSED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 ROWS
(iso_2, name);

-- -------------------------------
-- 3) LOCALE_LANGUAGES (set "site" raisonnable)
-- (idempotent, MySQL 8+ safe)
-- -------------------------------
INSERT INTO Locale_Languages (code, language_id, region, name) VALUES
('en-US', 'en', 'US', 'English (United States)'),
('en-GB', 'en', 'GB', 'English (United Kingdom)'),
('en-CA', 'en', 'CA', 'English (Canada)'),
('fr-CA', 'fr', 'CA', 'Français (Canada)'),
('fr-FR', 'fr', 'FR', 'Français (France)'),
('es-ES', 'es', 'ES', 'Español (España)'),
('es-MX', 'es', 'MX', 'Español (México)'),
('it-IT', 'it', 'IT', 'Italiano (Italia)'),
('de-DE', 'de', 'DE', 'Deutsch (Deutschland)'),
('pt-BR', 'pt', 'BR', 'Português (Brasil)'),
('pt-PT', 'pt', 'PT', 'Português (Portugal)'),
('nl-NL', 'nl', 'NL', 'Nederlands (Nederland)'),
('sv-SE', 'sv', 'SE', 'Svenska (Sverige)'),
('no-NO', 'no', 'NO', 'Norsk (Norge)'),
('da-DK', 'da', 'DK', 'Dansk (Danmark)'),
('fi-FI', 'fi', 'FI', 'Suomi (Suomi)'),
('pl-PL', 'pl', 'PL', 'Polski (Polska)'),
('cs-CZ', 'cs', 'CZ', 'Čeština (Česko)'),
('hu-HU', 'hu', 'HU', 'Magyar (Magyarország)'),
('tr-TR', 'tr', 'TR', 'Türkçe (Türkiye)'),
('ru-RU', 'ru', 'RU', 'Русский (Россия)'),
('uk-UA', 'uk', 'UA', 'Українська (Україна)'),
('el-GR', 'el', 'GR', 'Ελληνικά (Ελλάδα)'),
('he-IL', 'he', 'IL', 'עברית (ישראל)'),
('ar-SA', 'ar', 'SA', 'العربية (السعودية)'),
('hi-IN', 'hi', 'IN', 'हिन्दी (भारत)'),
('th-TH', 'th', 'TH', 'ไทย (ไทย)'),
('zh-CN', 'zh', 'CN', '中文 (中国)'),
('zh-TW', 'zh', 'TW', '中文 (台灣)'),
('ja-JP', 'ja', 'JP', '日本語 (日本)'),
('ko-KR', 'ko', 'KR', '한국어 (대한민국)')
ON DUPLICATE KEY UPDATE
  language_id = VALUES(language_id),
  region      = VALUES(region),
  name        = VALUES(name);


-- ---------------------------------------------------------------------
-- GENRES : corriger les champs v2 sans casser les IDs
-- IMPORTANT : on update PAR SLUG (stable), pas par tmdb_id
-- ---------------------------------------------------------------------
UPDATE Genres
SET
  tmdb_id = 27,
  name    = 'Horror',
  isNiche = 0,
  source  = 'tmdb'
WHERE slug = 'horror';

UPDATE Genres
SET
  tmdb_id = 53,
  name    = 'Thriller',
  isNiche = 0,
  source  = 'tmdb'
WHERE slug = 'thriller';

UPDATE Genres
SET
  tmdb_id = NULL,
  name    = 'Giallo',
  isNiche = 1,
  source  = 'manual'
WHERE slug = 'giallo';

UPDATE Genres
SET
  tmdb_id = 28,
  name    = 'Action',
  isNiche = 0,
  source  = 'tmdb'
WHERE slug = 'action';

UPDATE Genres
SET
  tmdb_id = 12,
  name    = 'Adventure',
  isNiche = 0,
  source  = 'tmdb'
WHERE slug = 'adventure';

UPDATE Genres
SET
  tmdb_id = 16,
  name    = 'Animation',
  isNiche = 0,
  source  = 'tmdb'
WHERE slug = 'animation';

-- ---------------------------------------------------------------------
-- GENRES MANQUANTS (au cas où ton seed initial était incomplet)
-- ---------------------------------------------------------------------
INSERT IGNORE INTO Genres (tmdb_id, name, slug, isNiche, source) VALUES
(35, 'Comedy', 'comedy', 0, 'tmdb'),
(18, 'Drama', 'drama', 0, 'tmdb'),
(80, 'Crime', 'crime', 0, 'tmdb');

-- ---------------------------------------------------------------------
-- PARENT_GENRE_RELATIONS : sécuriser (idempotent)
-- ---------------------------------------------------------------------
INSERT IGNORE INTO Parent_Genre_Relations (child_id, parent_id)
SELECT child.genre_id, parent.genre_id
FROM Genres AS child
JOIN Genres AS parent
  ON parent.slug IN ('horror', 'thriller')
WHERE child.slug = 'giallo';

