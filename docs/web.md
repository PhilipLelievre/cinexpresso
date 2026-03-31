# Documentation cinexpresso-web

# 1. Vue d’Ensemble du Projet Web (/cinexpresso-web)

   ## 1.1. Rôle du Sous-Projet cinexpresso-web

Le module `cinexpresso-web` est l’application web de la plateforme Cinexpresso. Il représente la couche de présentation de l’écosystème et permet aux utilisateurs d’accéder aux données cinématographiques collectées et organisées par la plateforme. 

L’application web permet notamment aux utilisateurs de : 

1. **Consulter et Explorer** les diverses données cinématographiques enregistrées dans la base de données centrale cinexpresso.  
2. <span style="color:purple">**Interagir avec les diverses fonctionnalités de la plateforme médiatique**, incluant la future fonctionnalité qui permettra la publication et consultation d’articles.</span>


Le module prend donc en charge :

* La réception et le traitement des **requêtes HTTP**.  
* L’orchestration de la logique applicative.  
* Le **rendu des vues destinées aux utilisateurs**.

Le projet adopte une **architecture légère inspirée du modèle MVC (Model-View-Controller)**, permettant une séparation entre la logique applicative, l’accès aux données et la présentation.

## 1.2. Stack Technologique

Le projet web s’appuie sur un ensemble de technologies légères et éprouvées, choisie afin de privilégier la performance et un contrôle précis de l’architecture logicielle. 

Langage Serveur (backend) : **PHP**  
Implémente la logique applicative, traite les requêtes HTTP et orchestre les différentes couches du système. Le code est structuré de façon modulaire (s’assurant une séparation claire entre les différentes responsabilités).

Moteur de Templates : **Twig**  
Twig est utilisé comme moteur de templates pour le rendu des vues.   
Il permet : 

* De **séparer la logique applicative de la présentation**.  
* De structurer l’interface à l’aide de **templates réutilisables.**  
* D’utiliser un système d’**héritage de templates** facilitant la maintenance et la cohérence de l’interface.

Documentation Officielle : [https://twig.symfony.com/doc/3.x/](https://twig.symfony.com/doc/3.x/)

Frontend : **HTML**, **JavaScript**, **CSS**  
La couche frontend repose sur des technologies web standards : HTML pour la structure des pages, CSS Pour la mise en forme et JavaScript pour certaines intéractions côté client. L’approche adoptée reste volontairement lègère, sans framework frontend lourd, afin de conserver un profond contrôle sur l’architecture et les performances.

Gestion des Dépendances : Composer  
**Composer** est utilisé pour gérer les dépendances PHP du projet.  
Il permet :

* L’installation et la gestion des bibliothèques externes.  
* L’**autoloading des classes**.  
* Une isolation claire entre les dépendances externes et la logique métier.

Base de Données Relationnelle : **MariaDB**  
Centralise l’ensemble des informations cinématographiques exploitées par la plateforme.  
La BD contient des données par rapport aux :

* Films  
* Personnes (acteurs, réalisateurs, monteurs…)  
* Compagnies  
* Genre  
* Collections  
* ETC

<span style="color:purple">
Dans une seconde version, la base de données sera étendue afin d’intégrer :
</span>

* La gestion des **comptes utilisateurs**.  
* Les **publications éditoriales** d’articles par ces usagers.


Les requêtes SQL sont optimisées pour la consultation, la pagination et le filtrage des données.

Serveur Web : **Apache (XAMPP)**  
<span style="color:orange">Pour le développement</span>, l’application est exécutée dans un environnement Apache local avec XAMPP. Le point d’entrée HTTP est centralisé (vers `index.php`) afin de simplifier le routage des requêtes et le cycle de traitement des pages.

## 1.3. Organisation des dossiers 

<img src="./assets/web_organisation_dossiers.png" width="300">

### `public/`  
- Contient le point d’entrée HTTP de l’application : index.php (**Front Controller**)  
- Regroupe les ressources publiques accessibles par le navigateur.  
- Centralise les assets web statiques : CSS, Javascript et Images (`assets/`).

### `src/`  
- Regroupe l’ensemble du **code de la logique applicative** du projet.  
- Contient les différentes couches d’architecture :  
  - Contrôleurs  
  - Repositories  
  - Autres services et composants de la couche applicative.  
- Le code est organisé par responsabilité fonctionnelle.

### `templates/`  
- Contient les templates **Twig** utilisés pour le rendu de l’**interface utilisateur**.  
- Sépare présentation et logique applicative.  
- Structure l’interface en **composants réutilisables**.

### `storage/`  
- Contient les fichiers générés à l’exécution de l’application.  
- Inclut les mécanismes de **cache** et de journalisation (**fichiers de log**).

### `config/`  
- Centralise les **paramètres de configuration** de l’application.  
- Permet d'isoler les **variables d’environnement** et de regrouper les paramètres nécessaires au fonctionnement du système.

### `vendor/`  
- Contient les **bibliothèques externes** installées via **Composer**.  
- **Généré automatiquement**.

## 1.4. Philosophie d’Architecture

L’architecture de l’application est inspirée du modèle MVC (Model-View-Controller) où : 

* Les **Repositories** gèrent l’accès aux données.  
* Les **Templates Twig** s’occupent du rendue des vues.  
* Les **Contrôleurs** orchestrent les requêtes HTTP.

Cette organisation permet de maintenir une structure claire et évolutive qui facilite les ajouts de fonctionnalités nouvelles au fil d’un développement continue. Dans ce sens, le projet suit une philosophie qui repose sur ces principes fondamentaux :

* Séparation des responsabilités.  
* Maintenance à long terme.  
* Modularité du code.  
* Simplicité structurelle.

# 2. Cycle de Vie d’une Requête

   ## 2.1. Cycle de vie d’une requête HTTP

![Cycle de Vie Requete HTTP](./assets/web_cycle_http.svg)

## 2.2. Point d’Entrée : index.php

Toutes les requêtes HTTP sont dirigées vers un **point d’entrée unique** situé dans public/index.php .  
Ce fichier agit comme **Front Controller** de l’application et est donc responsable de :

* L’initialisation de l’application et de certaines dépendances  
* Le chargement de l’autoloader Composer  
* Le déclenchement du mécanisme de routage

## 2.3. Routage

Une fois la requête reçue par *`index.php`*, l’application détermine quelle page à afficher doit être envoyée. Le routeur analyse l’URL afin d’évoquer le bon **contrôleur** et détermine l’**action** qui doit être exécutée et des **paramètres** à transmettre. Il agit donc comme pont entre le l’URL et la logique applicative.

## 2.4. Appel du Contrôleur

Le contrôleur, appelé par le routeur, agit comme coordonnateur de la requête.    
Ses responsabilités incluent : 

* Récupérer les paramètres de la requête  
* Interagir avec les **repositories**  
* préparer les données nécessaires à l’affichage

Le contrôleur ne contient pas la logique de présentation, il prépare simplement les données qui seront transmises à la vue (Twig).

## 2.5. Accès aux Données (Repositories)

Les contrôleurs utilisent les **Repositories** pour accéder aux données de la base de données relationnelle MariaDB. Leurs responsabilitées sont :

* L’exécution des **requêtes SQL**  
* La récupération des données et transformation éventuelle des résultats

Cette couche permet de séparer la logique applicative de l’accès aux données.

## 2.6. Rendu de la Vue avec Twig

Une fois les données récupérées, le contrôleur appelle un template Twig afin de générer la page HTML.  
Twig est responsable de : 

* La structure HTML de la page  
* L’affichage des données et composition des divers composants

Les templates utilisés peuvent utiliser des **templates parents**, **blocs réutilisables** et partials. Cette approche permet de maintenir une séparation entre la logique et celui de la présentation.

## 2.7. Génération de la Réponse HTTP

Une fois le template rendu, l’application produit une réponse HTTP (le contenu de la page générée). Le cycle de vie de la requête est alors terminé.

# 3. Architecture Applicative

L’architecture interne de **cinexpresso-web** est organisée en plusieurs couches logicielles (séparation des responsabilités). Cette logistique vise à améliorer la lisibilité du code, la maintenabilité du projet et le développement long terme. L’architecture de l’application suit le modèle **MVC (Model-View-Controller)**.

Les principales couches applicatives sont :

* Couche HTTP  
* Couche Controllers  
* Couche Repositories  
* Couche Views

<img src="./assets/web_architecture_interne.svg" width="400">

## 3.1. Couche HTTP

La couche HTTP s’occupe de la réception et du traitement des requêtes HTTP venant du serveur web.  
Elle inclut le **Front Controller** (index.php) ainsi que le système de **routage**. Elle détermine quel contrôleur à invoquer selon la requête. La couche agit comme interface entre le serveur web et la couche applicative.

## 3.2. Couche Controller

Les contrôleurs orchestrent la logique applicative associée à la requête. Leur rôle est de récupérer de la requête ses paramètres, d’utiliser les repositories pour accéder aux données et de préparer les données nécessaires pour le rendu des vues **Twig**. C’est les coordinateurs entre les différentes couches du système. 

Exemple : `MovieController`, `PeopleController`

## 3.3. Couche Repository

Les Repositories sont responsables de l’accès aux données. Elle encapsule les requêtes SQL, la récupération des données depuis la BD relationnelle et la transformation des résultats. Cette couche permet d’isoler la logique de persistance et de simplifier les contrôleurs (centralise l’accès aux données).

Exemple : `MovieRepository`, `PeopleRepository`

## 3.4. Couche View (Templates)

Les vues sont responsables du rendu des interfaces utilisateurs. Elles reposent sur le moteur de **templates Twig** qui permet de :

* Afficher les données fournies par les contrôleurs  
* Structurer les pages HTML  
* Réutiliser des composants d’interface (héritage & partials)

Cette approche permet de maintenir une **séparation claire entre le code applicatif PHP et la présentation**.

# 4. Guide Utilisateur

Cette section sera accompagné ultérieurement d’un guide d’utilisation et sert aussi au développeur d’avoir un aperçu visuel rapide. Pour l’instant, cette section présente quelques screenshots sur le rendu web qui est pour l’instant assez simple d’utilisation (modèle instinctif).

## 4.1. Page d’Accueil

## 4.2. Page Films

![Page Web Films 1](./assets/web_page_films1.png)
![Page Web Films 2](./assets/web_page_films2.png)

## 4.3. Page Film Individuel

![Page Web Film 1](./assets/web_page_film1.png)
![Page Web Film 2](./assets/web_page_film2.png)
![Page Web Film 3](./assets/web_page_film3.png)

## 4.4. Page Personnes

![Page Web Personnes 1](./assets/web_page_personnes1.png)
![Page Web Personnes 2](./assets/web_page_personnes2.png)

## 4.5. Page Personne Individuelle

# 5. Développement Future

## 5.1. Média Éditorial (Page Movie)

L’idée générale est de transformer la page de film individuel en un carnet personnel avec une pagination sur plusieurs pages (navigation horizontale linéaire) pour les différentes sections proposées. L’objectif est de séparer la carte de présentation générale d’une œuvre (couverture) de sa dimension médiatique et éditoriale. Tout en évitant la surcharge d’informations en une seule page, cette approche permet d’offrir une navigation plus fluide et progressive, dans laquelle il sera guidé par sa curiosité. La navigation se fera dans cette ordre : Couverture → Notes Personnelles → Espace Médiatique .
![Page Web Carnet Editiorial](./assets/web_page_editorial.png)

Sans restreindre l’utilisateur à faire ce qu’il souhaite, ce cadre encourage le développement d’un esprit critique cinématographique, sans y avoir initialement un biais médiatique. L’objectif est de proposer une expérience médiatique mêlant nostalgie et modernité, lors de ces différentes étapes :

**Parcours Utilisateur**

1. L’utilisateur se construit une **curiosité** autour du film par la lecture de sa présentation et du trailer (l'équivalence d’une pochette de film dans un vidéoclub).  
2. S’il le choisit, l’usager observe de son côté le film et en fait une **analyse**.  
3. Il est encouragé ensuite, à faire une **critique** personnelle du film : faire avec la journalisation de son écoute, la publication d’un petit review (ou d’un article plus développé) sur le sujet.  
4. Il est invité ensuite, dans un vent de **rétrospective**, à faire une réflexion de groupe avec la lecture des différents articles et reviews sur le film. Cela permet d’avoir un bilan général sur la réception du film, d’obtenir différents angles d’observation, de confirmer ses propres propos et d’avoir un espace de discussion. 

**Structure des pages**

* **Page de Couverture**  
  * Poster  
  * Titre  
  * Overview  
  * Genres  
  * Cast & Crew  
  * Réalisateur (Directed by)  
  * Studios  
  * Languages  
  * Countries  
  * <span style="color:purple">Trailer Youtube</span>
* **Page Éditorial**  
  * Critique personnel  
    * Note (X Coffee Beans sur 5\)  
    * Review (Moins de \_\_ mots)  
    * Articles (Si plus de \_\_ mots)  
  * Journal de notes personnel  
* **Page Média**  
  * Ratings Cinexpresso \+ Tmdb  
  * Reviews & Articles Publiques  
  * Statistiques : budget, revenus, histogramme sur les ratings, box office, etc.

## 5.2. Page Movie (Couverture)

Ajouts : 

* Trailer youtube  
* Différentes Card Translations (changement de présentation selon le langage choisi)

## 5.3. Page Movies

## 5.4. Page Personne

## 5.5. Page Personnes

## 5.6. Autres (Idées)

* Page Quiz (Jeu)  
* Algorithme de Recommandations (avec ML)  
* Média  
  * Horreur → Scariness Rating
