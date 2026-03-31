# Documentation Base de Données 

# 1. Rôle de la base de données

La base de données constitue la source de vérité centrale pour les données cinématographiques du système Cinexpresso. Elle est responsable de la persistance, de la structuration et des relations de ces données. Cette base de données agit comme une couche partagée indépendante, utilisée par :

* le backend (`cinexpresso-backend`) : insertion et mise à jour des données  
* le frontend (`cinexpresso-web`) : lecture et exploration des données

# 2. Modèle global (diagramme)

![Database Diagram](./assets/cinexpresso_v2.png)

# 3. Principes de conception

## 3.1. Identifiants internes vs externes

Chaque entité possède :

* Son propre **ID interne** (auto-incrémenté) utilisé pour les relations SQL.  
* Un **tmdb\_id** utilisé pour l’intégration avec TMDb.

Cela permet de conserver une idempotence et une indépendance vis-à-vis de l’API externe.

## 3.2. **Gestion des traductions (localisation)**

Les données textuelles (titre, overview et slogan) pour les films sont séparées dans une table de traduction **MovieCard\_Translations**. Cela permet au système une gestion multi-langue facile pour les cartes de présentation des films (association faite par code de langue locale : `US-en`, `CA-fr`...). La carte originale du film est identifiée par le flag is\_original, ce qui permet au système de sélectionner une version de repli lorsque la traduction demandée n’est pas disponible.

## 3.3. Idempotence et upsert

Les opérations d’import sont conçues pour être idempotentes grâce à :

* `UNIQUE` (tmdb\_id)  
* `ON DUPLICATE KEY UPDATE`

# 4. Entités principales

## 4.1. Movies

C’est l’entité centrale du modèle.  
Contient :

* Date de sortie  
* Budget & Revenue  
* Popularité / Votes  
* Lien média (poster, backdrop, clé vidéo youtube)  
* ID TMDb  
* Via les cartes de translations :  
  * Titre  
  * Overview  
  * Slogan (tagline)

## 4.2. Peoples

Représente les individus (acteurs, réalisateurs, cinématographes…)  
Contient :

* Nom  
* Nom Original / Noms Alternatifs  
* Date de naissance / décès  
* Biographie  
* Lien média (photo de profil, page web personnelle)  
* Genre  
* Origine (endroit de naissance)  
* Département  
* ID TMDb / ID IMDb

## 4.3. Genres

Catégorisation des films.  
Peut supporter les relations hiérarchiques parents/enfants.  
Contient :

* Nom / slug  
* source (TMDb ou autres) / ID TMDb  
* isNiche : Flag pour la gestion future des **genres nichées** (exemples : western spaghetti, giallo, found footage…)

## 4.4. Production\_Companies

Sociétés de production associées aux films.  
Contient :

* Nom  
* Lien média (logo, page web)  
* Siège social / pays d’origine  
* ID TMDb

## 4.5. Collections

Regroupe les films appartenant à une même franchise.  
Contient :

* Nom  
* Overview  
* Lien média (poster, backdrop)  
* ID TMDb

# 5. Relations clés

## 5.1. Movie ↔ People

Deux relations distinctes permettant une modélisation précise des rôles :

* **Movie\_Casts** (acteurs)  
* **Movie\_Crews** (autres membres)

## 5.2. Movie ↔ Genre

## 5.3. Movie ↔ Company

## 5.4. Movie ↔ Langues / Pays

* **Movie\_Audio\_Languages**  
* **Movie\_Countries**

# 6. Flux de données

## 6.1. Import (backend)

1. Appel TMDb  
2. Mapping DTO → entités  
3. Upsert dans la BD  
4. Création des relations

## 6.2. Lecture (web)

1. Requête SQL optimisée  
2. Jointures \+ fallback locale  
3. Hydratation pour affichage

# 7. Développement futur

* Nouvelles sources de données (IMDb)  
* Système de recommandation (ML)  
* Filtres avancés