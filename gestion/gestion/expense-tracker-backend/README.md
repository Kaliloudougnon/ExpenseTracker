# Expense Tracker Backend

Backend Java 21 base sur Spring Boot, avec authentification JWT sans session et
gestion de profils, categories, transactions et budgets isoles par compte.

Le backend utilise PostgreSQL pour l'execution, Spring Data JPA pour l'acces aux
donnees et Jakarta Validation pour la validation des entrees. Les tests utilisent
une base H2 en memoire. Flyway cree le schema au demarrage ; Hibernate le valide
sans le modifier.

## Prerequis

- JDK 21
- Maven 3.9+

## Lancer l'application

Depuis ce repertoire :

```bash
mvn spring-boot:run
```

Le serveur demarre sur le port `8081`.

PostgreSQL doit etre disponible sur `localhost:5432` avec une base
`expense_tracker`. Les parametres peuvent etre personnalises avec les variables
`DB_URL`, `DB_USERNAME` et `DB_PASSWORD`.
Les origines autorisees par CORS se configurent avec
`CORS_ALLOWED_ORIGINS` (valeurs separees par des virgules). Si `JWT_SECRET` est
absent ou vide, une cle aleatoire est generee au demarrage : les JWT deviennent
invalides au redemarrage et ne fonctionnent pas entre plusieurs instances.
Pour conserver les connexions et permettre plusieurs instances, definir le meme
`JWT_SECRET` (au moins 32 octets aleatoires) sur toutes les instances.
Le JWT expire apres 15 minutes. Utiliser HTTPS en production.

### Demarrer avec H2 sans PostgreSQL

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

Le profil `h2` utilise une base en memoire.
Les migrations Flyway sont appliquees automatiquement. Les donnees sont perdues
a l'arret du backend. Le profil PostgreSQL par defaut reste inchange.

## Authentification

| Methode | Route | Comportement |
| --- | --- | --- |
| POST | `/api/auth/register` | Cree un compte en attente d'approbation et son profil initial (`200`). |
| POST | `/api/auth/login` | Renvoie `{ "name": "...", "email": "...", "token": "..." }` (`200`). |
| GET | `/api/auth/me` | Renvoie le compte connecte (`401` sans JWT valide). |
| POST | `/api/auth/logout` | Termine la requete de deconnexion ; le client supprime son JWT. |

L'inscription demande `name`, `email` et `password` (8 caracteres minimum,
72 octets UTF-8 maximum). Un nouveau compte ne peut se connecter qu'apres
approbation par un superadmin.

Pour creer le superadmin initial, definir `SUPERADMIN_EMAIL` et
`SUPERADMIN_PASSWORD` dans l'environnement avant de demarrer le backend. Le mot
de passe doit contenir entre 12 et 72 octets UTF-8. Le compte est cree une seule
fois s'il n'existe pas deja ; une adresse deja associee a un compte non-superadmin
bloque le demarrage au lieu d'elever ses privileges. Ne pas enregistrer le mot de
passe dans le depot.

La notification par e-mail lors d'une inscription est temporairement desactivee.
Les comptes restent en attente d'approbation et sont consultables par le
superadmin via la liste des utilisateurs en attente.

Les mots de passe sont stockes avec BCrypt. Le
JWT est renvoye dans le corps JSON de la connexion. Le client Angular le stocke
dans `sessionStorage` (cle `auth-token`) et l'envoie avec l'en-tete
`Authorization: Bearer <token>` sur les requetes `/api/`.
Aucun cookie d'authentification ou CSRF n'est utilise ; l'API accepte uniquement
le JWT explicite dans cet en-tete et reste sans etat cote serveur.
La deconnexion supprime le JWT du stockage du front ; une copie reste valide
jusqu'a son expiration. Le stockage est limite a la session de l'onglet et
persiste lors d'un rechargement. Comme tout stockage accessible a JavaScript,
il necessite de se proteger contre les injections XSS.

Les routes `GET /api/admin/users/pending` et
`POST /api/admin/users/{id}/approve` sont reservees au superadmin.

## API du profil

| Methode | Route | Comportement |
| --- | --- | --- |
| GET | `/api/profile` | Renvoie le profil du compte connecte. |
| PUT | `/api/profile` | Cree ou remplace le profil du compte connecte (`200`). |

Corps JSON pour PUT et reponse JSON :

```json
{
  "name": "Alice Exemple",
  "email": "alice@example.com",
  "currency": "EUR",
  "photo": null
}
```

Le nom est obligatoire (80 caracteres maximum), l'e-mail doit etre valide
(254 caracteres maximum), et la devise doit etre `EUR`, `USD` ou `XOF`.
Le nom et l'e-mail sont nettoyes des espaces en debut et fin avant validation.
La photo est facultative : elle est transmise sous forme de data URL base64 JPEG
ou PNG, limitee a 512 Ko et 4096 x 4096 pixels. Envoyer `null` pour la supprimer.
Les requetes invalides renvoient `400`, sans modifier le profil existant.

## API financiere

Toutes les routes sont prefixees par `/api` et exigent un JWT valide.
Les listes ne renvoient que les donnees du compte connecte. Les identifiants
sont generes par le serveur.

| Methode | Route | Comportement |
| --- | --- | --- |
| GET | `/categories` | Liste les categories. |
| GET | `/categories/{id}` | Renvoie une categorie. |
| POST | `/categories` | Cree une categorie (`201`). |
| PUT | `/categories/{id}` | Remplace une categorie. |
| DELETE | `/categories/{id}` | Supprime une categorie non utilisee (`204`). |
| GET | `/transactions` | Liste les transactions. |
| GET | `/transactions/{id}` | Renvoie une transaction. |
| POST | `/transactions` | Cree une transaction (`201`). |
| PUT | `/transactions/{id}` | Remplace une transaction. |
| DELETE | `/transactions/{id}` | Supprime une transaction (`204`). |
| GET | `/budgets` | Liste les budgets. |
| GET | `/budgets/{id}` | Renvoie un budget. |
| PUT | `/budgets` | Cree ou remplace la limite pour une paire categorie/mois (`200`). |
| DELETE | `/budgets/{id}` | Supprime un budget (`204`). |

Exemples de corps de requete :

```json
{"name":"Alimentation","color":"#f97316","icon":"panier","type":"expense"}
```

```json
{"description":"Courses","amount":42.50,"date":"2026-12-03","type":"expense","categoryId":1,"notes":"Supermarche"}
```

```json
{"categoryId":1,"month":"2026-12","limit":400}
```

Les reponses reprennent ces champs et ajoutent `id` ; `notes` est facultatif.
Les types sont `income` et `expense`. Le montant et la limite sont strictement
positifs, avec deux decimales au maximum ; la limite ne depasse pas
`999999999.99`. Le mois utilise le format `YYYY-MM`. Le type d'une transaction
doit correspondre a celui de sa categorie ; un budget ne peut concerner qu'une
categorie de depense. Les noms de categories sont uniques par compte et par type, sans tenir
compte de la casse. Une categorie liee a une transaction ou a un budget ne peut
etre supprimee ni changer de type.

Une entree invalide renvoie `400`, une ressource absente `404`, et un conflit
(categorie utilisee ou nom deja pris) `409`. Les calculs du tableau de bord,
les filtres et l'export restent a la charge du client.

## Utilisation avec le front

Le front utilise le profil et l'API financiere via son proxy de developpement ou
Nginx en production. Les preferences d'affichage restent locales au navigateur.
Les anciennes donnees financieres locales sont conservees mais ne sont pas
importees automatiquement. Les donnees deja presentes dans la base avant la
migration restent rattachees a un compte technique inactif afin de ne pas etre
exposees a un nouveau compte sans verification de propriete.

## Tests

```bash
mvn test
```
