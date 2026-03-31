# Cinexpresso

Cinexpresso est une plateforme web de données cinématographiques construite autour d’une architecture séparant :

- un backend d’import de données (TMDb)
- un frontend web de consultation
- une base de données relationnelle centralisée

---

## Architecture

- **Backend (Java)** : import, transformation et persistance des données  
- **Web (PHP / Twig)** : lecture, agrégation et affichage  
- **Database (MariaDB)** : source de vérité centrale  

---

## Documentation

- 📦 [Backend](./docs/backend.md)
- 🌐 [Web](./docs/web.md)
- 🗄️ [Base de données](./docs/database.md)

---

## Base de données (aperçu)

![Database Diagram](./docs/assets/cinexpresso_v2.png)