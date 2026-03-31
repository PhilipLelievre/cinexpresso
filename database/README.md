
# Database – Cinexpresso

Ce dossier contient la structure, les données de référence et les scripts utilitaires pour la base de données `cinexpresso_v2`.

---

## Structure

<img src="./assets/db-files-structure.png" width="400">

## Création de la base de données

Voici les étapes pour l'initalisation complète de la base de données.

### 1. Création de la base de données et tables

Exécuter `schema/schemaV2.sql`

### 2. Création des indexes

Exécuter `schema/indexes.sql`

Les indexes sont utilisés pour ...

### 3. Remplissage des données de référence (seeds)

> <span style="color:orange">**Important**</span>
>
> Avant l’exécution, il est nécessaire de modifier les chemins vers les fichiers CSV dans le fichier :
>
> `seeds/reference_seed.sql`
>
> Les fichiers concernés sont :
> - `seeds/csv/languages.csv`
> - `seeds/csv/countries.csv`

Ensuite, exécuter `seeds/reference_seed.sql`

Ce script effectue le remplissage complet des tables de rérérence préalablement requis (Languages, Countries, Locale_Languages) ainsi qu'un remplissage partiel de la table Genres.

## Utilitaires

### Reset des données (développement)
Pour vider les données sans supprimer la structure et ses tables de référence,
exécuter : `scripts/reset_data.sql`