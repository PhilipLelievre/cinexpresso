# Documentation cinexpresso-backend

# 1. Rôle du projet Backend

La partie **`cinexpresso-backend`** du projet, regroupe les outils de gestion et d’alimentation des données de Cinexpresso. Il sert à construire et maintenir les données nécessaires au fonctionnement de la base de données centrale de Cinexpresso. Ce projet est développé en **Java**, sous forme de **projet Maven** permettant une structure standardisée, une gestion claire des dépendances et une bonne extensibilité. À ce jour, cinexpress-backend ne contient qu’un seul outil principal :

* **cinexpresso-importer**

# 2. Importer Cinexpresso (**cinexpresso-importer**)

## 2.1. Description de cinexpresso-importer

Le module **`cinexpresso-importer`** est l’outil d’ingestion de données permettant d’importer et transformer les données cinématographiques à partir de l’**API TMDB (The Movie Database)** vers la base de données relationnelle Cinexpresso. Il assure donc les étapes suivantes :

* Récupération des données  
* Leur transformation vers le modèle interne  
* Insertion et mise à jour des données

Ce module constitue le cœur opérationnel du backend et permet de construire un dataset complet, cohérent et extensible qui pourra être exploité par les autres sous-projets. Ses responsabilités principales sont :

* Consommer l’API Tmdb  
* Mapper les données externes  
* Persister les données en base  
* Gérer les dépendances de données  
* Contrôler les performances (imports massifs)

Cet importer Tmdb offre présentement ces services (avec utilisation du parallélisme pour l’importation en batch) :

* L’importation d’un film individuel  
* L’importation en batch des films les plus populaires présentement  
* L’importation en batch des films avec le plus de notes  
* L’importation des détails sur les personnes

## 2.2. Architecture générale de l’importer

Le module **cinexpresso-importer** est construit comme un pipeline d’ingestion de données structuré, ce qui permet de traiter efficacement de grands volumes de données provenant de l’**API Tmdb**. Il s’appuie sur une architecture modulaire séparant les responsabilités entre la récupération / transformation / persistance des données. Pour l’**optimisation des performances** lors de l’importation en batch, l’importer utilise le **parallélisme** (via un **pool de threads**) afin de traiter simultanément plusieurs requêtes et opérations, en intégrant également des mécanismes de contrôle tels que le **rate limiting** qui permet de respecter les contraintes externes de l’API externe.  Cette approche permet, avec le contrôle des différentes configurations (nombre de requêtes par seconde et nombre de threads), de concilier performance, fiabilité et maintenabilité dans un contexte d’import massif.

### **Architecture Globale**

![Architecture Backend Globale](./assets/backend_architecture_globale.svg)

### **Architecture Interne de l’Importer**

![Architecture Importer](./assets/importer_architecture_interne.svg)

### 2.2.1. Point d’entrée (CLI / Main)

Les opérations d’import Tmdb sont déclenchées via des classes exécutables (main), qui s’occupent d’initialiser la configuration du projet, d’établir une connexion avec la base de données et ensuite de lancer le service d’importation approprié avec les paramètres d’exécution associés. Ces commandes permettent d’utiliser différents type d’import : 

* *`ImportSingleMovie`* : Importation d’un film individuel avec comme arguments : son ID Tmdb et le code de langage locale désiré (“en-US”, “fr-CA”)  
* *ImportBatchTopMovies* : Importation du Top X des films les plus populaires selon le système de popularité courante de Tmdb.  
* *ImportBatchTopVotedMovies* : Importation du Top X des films les plus quantitativement notés sur Tmdb.  
* *ImportAllPeopleDetailsParallel* : Importation de tous les détails supplémentaires pour les personnes (cast & crew) dans la base de données. À utiliser après l’importation des films (qui ne fait qu’un remplissage partiel des informations disponibles à partir du endpoint utilisé).

### 2.2.2. Import Services

Les services d’import sont responsables de l’orchestration complète du processus d’importation. C’est la couche centrale de la logique métier pour l’importation. Leur gestion comporte :

* La récupération des données (avec ou sans pagination) depuis l’API Tmdb   
* Le **multithreading** via ***ExecutorService*** (distribution des tâches en parallèle)  
* La coordination des étapes : fetching, mapping et persistance.  
* L’ordre logique d’importation

Services Principaux :

* *BatchMovieImportService* : Service pour l’importation parallèle en batch de films (comporte les méthodes *importTopPopularMovies* et *importMostVotedMovies*).   
* *CreditsImportService* : Service pour l’importation (séquentielle) des crédits  
* *MovieGraphImportService* : Service métier responsable de l’importation complète du graphe d’un film (utilisé par *BatchMovieImportService*).  
* *MovieImportService* : Service pour l’importation (séquentielle) d’un film individuel  
* *PeopleDetailsImportService* : Service pour l’importation en parallèle des détails complémentaires des personnes. L’import des personnes est volontairement scindé en deux phases : un upsert minimal lors de l’import des films afin de garantir l’intégralité des relations, suivi d’un enrichissement complet via un import des détails dédié.

### 2.2.3. TmdbClient

***TmdbClient*** encapsule les appels HTTP vers l’API Tmdb. Son but est d’isoler complètement la dépendance à Tmdb du reste du système. Ses responsabilités sont :

* Construire les requêtes vers les endpoints Tmdb  
* Gérer la désérialisation JSON vers **DTO** (Data Transfer Object)  
* Appliquer le **rate limiting** pour éviter de dépasser la limite de l’API  
* Gérer les erreurs HTTP (réseau ou réponse invalide)

### 2.2.4. DTO Tmdb

Les DTO (**Data Transfer Objects**) sont des objets représentant fidèlement les réponses JSON de l’API Tmdb. Ils sont donc, des objets intermédiaires entre les données externes JSON et le modèle interne Cinexpresso. Ils ne contiennent aucune logique métier.

### 2.2.5. Mapper

Les mappers convertissent les DTO Tmdb en entité du modèle interne objet Java (fidèle au modèle de la BD relationnelle MariaDB). Ses responsabilités sont de normaliser les données, d’adapter les champs au schéma de la Base de données et extraire des informations (ex: trailer youtube). Cette couche permet d’isoler complètement le modèle interne de l’API externe.

### 2.2.6. Repository

Les repositories constituent la couche d’accès aux données. Ils permettent d’encapsuler l’ensemble des opérations SQL et de centraliser complètement la logique de persistance afin d’assurer une interaction cohérente avec la base de données. Ils assurent :

* L’insertion et mise à jour des données  
* La gestion des relations  
* L’accès aux différentes tables du schéma

### 2.2.7. Database

La couche Database gère de manière centralisée les connexions à MariaDB et optimise les accès aux données. Elle utilise un pool de connexions **HikariCP**. Ses responsabilités sont : 

* Centraliser la configuration **JDBC** et les paramètres de pool  
* Exposer une méthode *getConnection()* pour obtenir une connexion issue du pool  
* Fournir un helper de transaction *getTransaction()* pour exécuter une unité de travail atomique

### 2.2.8. Performances et Parallélisme

L’importer est conçu pour traiter efficacement de grandes quantités de données avec l’utilisation de :

* **Multithreading** : Traitement parallèle des requêtes Tmdb avec l’utilisation de *ExecutorService*.  
* **Rate Limiting** : Implémentation d’un limiteur de débit (*SimpleRateLimiter*) pour éviter de dépasser les limites de l’API et garantir la stabilité des imports.  
* **Batch Processing** : Traitement des données par lots (batchs) afin de réduire le nombre d’accès à la base de données et une meilleure utilisation des ressources.

## 2.3. Patterns et principes utilisés

Le module **`cinexpresso-importer`** repose sur plusieurs patrons de conception et principes d'architecture visant à assurer une bonne séparation des responsabilités, une bonne maintenabilité pour un développement continu et des performances adaptées aux imports massifs.

### 2.3.1. Repository Pattern

<img src="./assets/backend_design_pattern_repository.png" width="800"> [1]

[1] Martin Fowler, *Patterns of Enterprise Application Architecture*,  
Chapitre 13 — Repository, Addison-Wesley, 2002.

[2] Robert C. Martin, *Clean Architecture*,  
Chapitre 22 — The Clean Architecture, Prentice Hall, 2017.

### 2.3.2. Mapper Pattern

<img src="./assets/backend_design_pattern_mapper.png" width="600"> [3]

[1] Martin Fowler, *Patterns of Enterprise Application Architecture*,  
Chapter 10 — Data Mapper, Addison-Wesley, 2002.

### 2.3.3. Service Layer Pattern

<img src="./assets/backend_design_pattern_service_layer.png" width="400"> [1]

[1] Martin Fowler, *Patterns of Enterprise Application Architecture*,  
Chapter 9 — Service Layer, Addison-Wesley, 2002.

### 2.3.4. Concurrency Pattern (ExecutorService)

* Thread Pool Pattern
* Executor Pattern

L’utilisation d’un Thread Pool via `ExecutorService` permet de découpler la soumission des tâches de leur exécution, tout en optimisant l’utilisation des ressources et en limitant le coût de création des threads.

Documentation Officielle (Executor Framework) : https://docs.oracle.com/javase/tutorial/essential/concurrency/executors.html

[1] Brian Goetz et al., *Java Concurrency in Practice*,  
Chapter 6 — Task Execution, Chapter 8 — Applying Thread Pools, Addison-Wesley, 2006.

[2] Doug Lea, *Concurrent Programming in Java*, Addison-Wesley, 2000.

### 2.3.5. Rate Limiting

[1] Google, *Site Reliability Engineering*,  
Chapter 21 — Handling Overload, O'Reilly, 2016.

### 2.3.6. Séparation des Responsabilités

* `TmdbClient` : Communication avec l'API
* DTO : Représentation des données externes
* Mapper : Transformation
* Repository : Persistance
* Service : Orchestration

## 2.4. Guide de setup de Développement

Cette section décrit les étapes nécessaires pour configurer un environnement de développement fonctionnel pour `cinexpresso-backend`.

### 2.4.1. Prérequis

Avant d'utiliser l'importer, ces éléments doivent être installés et configurés :

- Java
- Maven
- MariaDB
- une [clé API TMDb](#26-api-tmdb)

### 2.4.2. Création de la base de données

Avant d’utiliser l’importer, la base de données doit être créée et initialisée.

Le guide complet d’initialisation est disponible ici : [Database Setup Guide](../database/README.md)

### 2.4.3. Configuration du fichier `.env`

Le backend lit sa configuration depuis un fichier `.env`, avec repli possible sur les variables d’environnement système.

Créer un fichier `.env` à la racine du sous-projet `cinexpresso-backend` avec les variables minimales suivantes :

```env
TMDB_API_KEY=your_api_key
DB_HOST=localhost
DB_PORT=3306
DB_NAME=cinexpresso_v2
DB_USER=root
DB_PASS=your_password
```

### 2.4.4. Compilation du projet

Une fois la base créée et la configuration définie, compiler le projet Maven avec :
```BASH
mvn clean install
```
Cette étape permet de valider que les dépendances sont résolues correctement et que le projet compile avant l’exécution.

## 2.5. Guide d'utilisation

### 2.5.1. Importation film individuel

1. Récuperer l'ID TMDb du film à exporter (sur https://www.themoviedb.org/ ou par une requête API).
2. Se positionner sous `cinexpresso-backend/cinexpresso-importer/`.
3. Exécuter la requête avec le code locale (language) souhaité (`en-US`, `fr-CA`) :
```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportSingleMovie" -Dexec.args="{Movie ID} {Locale Code}"
```

Exemple :
```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportSingleMovie" -Dexec.args="550 en-US""
```

### 2.5.2. Importation batch de films

1. Se positionner sous `cinexpresso-backend/cinexpresso-importer/`.
2. Exécuter la requête avec ces arguments :
* **Top X** : Nombre de films à importer.
* **Pool Size** : Nombre de threads utilisés pour l'importation des films en parallèle. Chaque thread traite l'import complet d'un film (Détails + Crédits + Relations). Une valeur trop haute pourrait augmenter la contention en base de données (deadlocks).
* **RPS** : Requests Per Second. Limite du nombre de requêtes par secondes envoyées à l'API TMDB.
* **Locale** : Détermine la langue de la carte importée dans `MovieCard_Translations`. Exemples : `en-US`, `fr-FR`, `fr-CA`. Actuellement, une seule locale est importée par exécution. Pour récupérer plusieurs versions localisées d’un même film, il faut relancer l’import avec d’autres codes de langue.

### Films les plus votés

```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportBatchTopVotedMovies" -Dexec.args="{Top X} {Pool Size} {RPS} {Locale Code}"
```

Exemple :
```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportBatchTopVotedMovies" -Dexec.args="50 40 160 en-US"
```

### Films les plus populaires (en ce moment)

**Note** : Importation du top X des films TMDB les plus populaires selon leur système de popularité courante (qui est la popularité du moment et non la popularité historique).

```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportBatchTopMovies" -Dexec.args="{Top X} {Pool Size} {RPS} {Locale Code}"
```

Exemple :
```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportBatchTopMovies" -Dexec.args="50 40 160 en-US"
```

### 2.5.3. Importation des détails de personnes

L'importation des détails de personnes se fait à la suite de l'importation des films (ce dernier fait seulement un préfill incomplet pour ces tables).

* **Limite** : Limite du nombre de personnes qu'on souhaite y insérer les détails. La valeur par défaut est 0 (aucune limite).


```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportAllPeopleDetailsParallel" -Dexec.args="{Pool Size} {RPS} {Limite} {Locale Code}"
```

Exemple :
```BASH
mvn exec:java -Dexec.mainClass="ca.cinexpresso.importer.cli.ImportAllPeopleDetailsParallel" -Dexec.args="40 250 0 en-US"
```

### 2.5.4. Conseils de tuning (`poolSize`, `rps`)

Le tuning des paramètres d’import permet d’accélérer le traitement tout en limitant les risques de contention en base de données ou de dépassement du débit autorisé par l’API TMDb.

#### **Pool Size**

`poolSize` détermine le nombre de threads utilisés pour importer plusieurs films en parallèle.  
Chaque thread effectue un import complet de film, incluant les détails, les crédits et les insertions relationnelles en base de données.

Des valeurs relativement élevées peuvent être utilisées sur ce projet. Lors des essais, des configurations comme `24`, `32` et `40` threads ont été testées.

**Repères pratiques :**

[À completéter]

Une valeur trop élevée peut :
- augmenter les conflits d’écriture en base
- provoquer des deadlocks InnoDB
- saturer le pool de connexions ou le CPU
- réduire le gain réel de performance en fin d’import

#### **RPS**

`rps` (**Requests Per Second**) limite le nombre de requêtes envoyées à l’API TMDb par seconde.

Lors des essais, des valeurs comme `60`, `120` et `160` ont été utilisées.

**Repères pratiques :**

[À completéter]

Une valeur trop élevée peut :
- provoquer des erreurs `429 Too Many Requests`
- entraîner des pauses ou ralentissements côté API
- rendre l’import moins stable


#### Combinaisons typiques

| Contexte | poolSize | rps |
|---|---:|---:|
| Import prudent | 24 | 60 |
| Import standard | 32 | 120 |
| Import agressif | 40 | 160 |

## 2.6. API Tmdb

## 2.7. Cycle de vie d’un import

# 3. Développement Futur

## 3.1 Importer TMDb

### Commandes / services à ajouter

* Importation d'un film par nom (premier élément de la pagination).