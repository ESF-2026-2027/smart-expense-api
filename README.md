# SmartExpense — API (`smart-expense-api`)

Backend de **SmartExpense**, le module de gestion des dépenses qui remplace la maquette FinancialHub.
Il s'appuie sur le Kernel-Core de Yowyob pour l'authentification, les organisations, les rôles, les
notifications et les fichiers.

Le projet a été généré par yow_devstarter (Yowyob Initializr). Le générateur a fourni la structure, la
configuration et des clients Kernel génériques. La sécurité, les appels typés au Kernel et le cache
Redis sont en place (lot A) ; le métier et l'usage réel de Kafka et d'Elasticsearch restent à écrire
par l'équipe.

Dépôt jumeau : [smart-expense-frontend](https://github.com/ESF-2026-2027/smart-expense-frontend), l'interface Next.js.

## En bref

1. Accepter l'invitation à l'organisation GitHub `ESF-2026-2027`, puis installer les [prérequis](#3-prérequis).
2. Cloner le dépôt et copier `.env.example` en `.env` ([§ 4.1 et 4.2](#4-installation-pas-à-pas)).
3. Lancer PostgreSQL et Redis dans Docker, puis adapter le `.env` ([§ 4.3 et 4.4](#43-lancer-postgresql-et-redis)).
4. Charger le `.env` et lancer `mvn spring-boot:run` ([§ 4.5](#45-charger-le-env-et-lancer-lapplication)).
5. Vérifier sur http://localhost:8080/actuator/health et http://localhost:8080/swagger-ui.html ([§ 4.6](#46-vérifier)).
6. Travailler sur sa propre branche, jamais sur `main`, et ouvrir une pull request vers `main` ([§ 9](#9-travailler-en-équipe)).

## Sommaire

1. [État du projet](#1-état-du-projet)
2. [Pile technique](#2-pile-technique)
3. [Prérequis](#3-prérequis)
4. [Installation pas à pas](#4-installation-pas-à-pas)
5. [Variables d'environnement](#5-variables-denvironnement)
6. [Architecture et organisation du code](#6-architecture-et-organisation-du-code)
7. [Tests, couverture et intégration continue](#7-tests-couverture-et-intégration-continue)
8. [Kernel Yowyob](#8-kernel-yowyob)
9. [Travailler en équipe](#9-travailler-en-équipe)
10. [Docker](#10-docker)
11. [Production Yowyob](#11-production-yowyob)
12. [Dépannage](#12-dépannage)
13. [Documents de référence](#13-documents-de-référence)

## 1. État du projet

Situation au 25 décembre 2026.

**Ce qui fonctionne**

- L'application démarre avec un PostgreSQL et un Redis locaux ; Liquibase crée le schéma au démarrage.
- Santé (`/actuator/health`, sondes `liveness` et `readiness`) et documentation OpenAPI (Swagger UI).
- La sécurité (lot A) : vérification du jeton du Kernel, `ContexteUtilisateur`, matrice des
  permissions, journal des actions sensibles et identifiant de corrélation. Le mode d'emploi est dans
  [docs/securite.md](docs/securite.md).
- Les appels typés au Kernel : organisation et agences (gardées 10 min dans Redis), notifications et
  fichiers. Le profil `bouchon` les remplace par des réponses d'essai.
- `GET /api/moi` et `GET /api/moi/organisation` : ce que le backend comprend du jeton, et
  l'organisation lue au Kernel.
- L'exemple généré `/api/sample-items` (GET et POST, avec un jeton).
- Kafka et Elasticsearch : dépendances et variables en place.
- La CI GitHub Actions : tests et couverture à chaque push, rapport en cas d'échec.

**Ce qui reste à faire** (détail dans le document de répartition, § 13)

- Le métier : aucun module encore (dépenses, budgets, validation…).
- La confirmation, sur un vrai jeton, des noms des champs du jeton et des réponses du Kernel (P1,
  [docs/securite.md](docs/securite.md), § 8).
- La soumission au Kernel du catalogue des permissions, puis sa validation par l'administrateur
  (ESF-019).
- Le code qui utilise Kafka (événements eShop) et Elasticsearch (recherche).
- Les règles de protection de la branche `main`, pas encore actives.

Depuis le 23 décembre, le Kernel de développement accepte nos identifiants ; celui de production les
refuse encore (voir [§ 8](#8-kernel-yowyob)).

## 2. Pile technique

| Élément | Version | Rôle |
| --- | --- | --- |
| Java | 21 | Compilé en `--release 21` : un JDK 21 ou plus récent convient |
| Spring Boot | 4.0.6 | WebFlux (serveur réactif), validation, actuator |
| PostgreSQL | 16 | Base de données, accédée en R2DBC (pilote réactif) |
| Liquibase | celle de Spring Boot | Migrations du schéma, appliquées au démarrage par JDBC |
| Redis | 7 | Cache, avec le client réactif |
| Kafka | — | Messagerie : événements eShop et événements de dépense (à venir) |
| Elasticsearch | — | Recherche multicritère (à venir, facultatif au démarrage) |
| springdoc-openapi | 3.0.3 | Description OpenAPI et Swagger UI |
| JaCoCo | 0.8.16 | Couverture des tests, avec un palier minimal |
| Maven | 3.9 ou plus récent | Construction ; le dépôt n'a pas de wrapper `mvnw` |

Le code suit une architecture hexagonale ([§ 6](#6-architecture-et-organisation-du-code)).

## 3. Prérequis

| Outil | Version | Vérifier avec |
| --- | --- | --- |
| Git | récent ; sous Windows, Git for Windows, qui inclut Git Credential Manager | `git --version` |
| JDK | 21 ou plus récent ; Temurin 21 recommandé, c'est celui de la CI | `java -version` |
| Maven | 3.9 ou plus récent | `mvn -v` |
| Docker Desktop | récent | `docker version` |
| IDE | VS Code avec l'« Extension Pack for Java », ou IntelliJ IDEA | — |
| GitHub CLI (facultatif) | récent, pour les pull requests et la CI depuis le terminal | `gh --version` |

`mvn -v` doit afficher Java 21 ou plus. Maven utilise le JDK désigné par `JAVA_HOME` ; si cette
variable n'est pas définie, il prend le premier `java` du PATH, parfois un ancien Java 8. Sous Windows,
définissez-la une fois pour toutes, puis rouvrez le terminal :

```powershell
[Environment]::SetEnvironmentVariable('JAVA_HOME', '<dossier de votre JDK 21 ou plus>', 'User')
```

L'IDE, lui, peut utiliser son propre JDK : un projet qui se lance depuis VS Code peut donc échouer
avec `mvn` dans un terminal.

Les dépôts sont privés. Acceptez d'abord l'invitation à l'organisation `ESF-2026-2027`, reçue par
e-mail ou visible sur https://github.com/ESF-2026-2027. Au premier `git clone`, Git Credential Manager
ouvre le navigateur pour vous connecter à GitHub. Hors de Windows, utilisez un jeton d'accès personnel
ou une clé SSH.

## 4. Installation pas à pas

### 4.1 Cloner le dépôt

```bash
git clone https://github.com/ESF-2026-2027/smart-expense-api.git
cd smart-expense-api
```

### 4.2 Créer le fichier .env

```bash
cp .env.example .env              # Bash
Copy-Item .env.example .env       # PowerShell
```

Le `.env` contient vos valeurs locales et les secrets : Git l'ignore, ne le commitez jamais.
`.env.example` est le modèle commun, sans secret. Si vous ajoutez une variable, ajoutez-la aussi au
modèle, sans sa valeur réelle, et prévenez l'équipe.

### 4.3 Lancer PostgreSQL et Redis

Les deux services tournent dans Docker. Les ports 5433 et 6380 évitent les ports par défaut (5432 et
6379), souvent déjà pris sur un poste ; ils ne sont ouverts que sur `127.0.0.1`. Prenez d'autres ports
si ceux-ci sont occupés, et reportez-les dans le `.env`.

Remplacez `mot-de-passe-local` par un mot de passe de votre choix :

```bash
docker run -d --name smartexpense-postgres --restart unless-stopped \
  -e POSTGRES_DB=smart-expense -e POSTGRES_USER=smart-expense -e POSTGRES_PASSWORD=mot-de-passe-local \
  -p 127.0.0.1:5433:5432 -v smartexpense-postgres-data:/var/lib/postgresql/data \
  postgres:16-alpine

docker run -d --name smartexpense-redis --restart unless-stopped \
  -p 127.0.0.1:6380:6379 -v smartexpense-redis-data:/data \
  redis:7-alpine
```

Sous PowerShell, remplacez les `\` de fin de ligne par des accents graves (`` ` ``), ou écrivez chaque
commande sur une seule ligne. `docker ps` doit ensuite montrer les deux conteneurs à l'état `Up`.

Les conteneurs redémarrent avec Docker Desktop et gardent leurs données dans leurs volumes nommés.
Le mot de passe de PostgreSQL est fixé à la première création du volume : le changer ensuite dans la
commande n'a aucun effet.

**Variante avec Compose** : `docker compose up -d postgres redis` lance le PostgreSQL et le Redis
décrits dans `docker-compose.yml`, sur `127.0.0.1:5434` et `127.0.0.1:6381` : reportez ces ports dans
le `.env`. PostgreSQL prend le mot de passe `DB_PASSWORD` du `.env`, ou `dev-password` s'il est vide ;
renseignez-le, car l'application lancée depuis l'IDE ne connaît pas cette valeur par défaut. Les
données de PostgreSQL ne sont pas reprises après un `docker compose down`, et Redis repart vide à
chaque démarrage.

### 4.4 Adapter le .env

Les valeurs du modèle visent l'infrastructure de Yowyob, pas votre poste. Modifiez au moins ces lignes :

| Variable | Valeur du modèle | Valeur en local |
| --- | --- | --- |
| `DB_HOST` | `database` | `localhost` |
| `DB_PORT` | `5432` | `5433` (`5434` avec la variante Compose) |
| `DB_PASSWORD` | vide | le mot de passe choisi au § 4.3 |
| `REDIS_HOST` | `redis-dev` | `localhost` |
| `REDIS_PORT` | `6379` | `6380` |
| `KERNEL_API_KEY` | vide | la clé que P1 vous transmet en message privé |

Gardez les autres valeurs, en particulier `KERNEL_TENANT_ID`. Vérifiez que `KERNEL_BASE_URL` vaut
`https://kernel-core-dev.yowyob.com`, le seul Kernel où notre ClientApplication est validée
([§ 8](#8-kernel-yowyob)).
Sans `KERNEL_API_KEY`, l'application démarre quand même ; seuls les appels au Kernel échouent. Chaque
variable est décrite au [§ 5](#5-variables-denvironnement).

### 4.5 Charger le .env et lancer l'application

Spring Boot ne lit pas le fichier `.env` : il lit les variables d'environnement du processus. Chargez-les
par l'une des méthodes suivantes.

**VS Code** : créez `.vscode/launch.json`. Le dossier `.vscode/` est ignoré par Git, chacun crée le sien.

```json
{
  "version": "0.2.0",
  "configurations": [
    {
      "type": "java",
      "name": "SmartExpense - backend (.env)",
      "request": "launch",
      "mainClass": "com.yowyob.smartexpense.SmartExpenseApplication",
      "projectName": "smart-expense",
      "cwd": "${workspaceFolder}",
      "envFile": "${workspaceFolder}/.env"
    }
  ]
}
```

Lancez ensuite « Exécuter et déboguer » (F5) avec la configuration « SmartExpense - backend (.env) ».

**IntelliJ IDEA** : ouvrez le dossier comme projet Maven. Dans la configuration d'exécution de
`SmartExpenseApplication`, chargez le `.env` avec l'extension EnvFile, ou recopiez les variables dans le
champ « Environment variables ».

**Terminal PowerShell** :

```powershell
Get-Content .env | Where-Object { $_ -match '^\s*[^#\s][^=]*=' } | ForEach-Object {
  $nom, $valeur = $_ -split '=', 2
  Set-Item "env:$($nom.Trim())" $valeur.Trim()
}
mvn spring-boot:run
```

Les variables ne valent que pour cette fenêtre PowerShell. PowerShell ne crée pas de variable vide :
`ELASTICSEARCH_URI=` y disparaît, Spring vise alors `http://localhost:9200`, et `/actuator/health`
répond DOWN alors que `readiness` reste UP. L'application fonctionne ; les autres méthodes n'ont pas ce
défaut.

**Terminal Bash** (Git Bash, Linux, macOS) :

```bash
set -a; source <(tr -d '\r' < .env); set +a
mvn spring-boot:run
```

`tr` retire les fins de ligne Windows qu'un `.env` créé sous Windows peut contenir.

Au premier lancement, Maven télécharge les dépendances : comptez quelques minutes. L'application écoute
ensuite sur http://localhost:8080, ou sur le port `APP_PORT`.

### 4.6 Vérifier

```bash
curl http://localhost:8080/actuator/health
curl http://localhost:8080/api/sample-items
```

La première commande doit répondre `{"status":"UP",…}` : PostgreSQL et Redis sont joignables. La seconde
répond une erreur `401` : toute l'API exige un jeton d'accès du Kernel, la sécurité est donc active.
Sous Windows PowerShell, écrivez `curl.exe`, car `curl` seul y désigne `Invoke-WebRequest`.

**Sans compte Yowyob : les profils `jeton-fictif` et `bouchon`.** Mettez
`SPRING_PROFILES_ACTIVE=local,jeton-fictif,bouchon` dans le `.env`, puis relancez l'application. Une
requête venue de votre poste, sans en-tête `Authorization`, agit alors au nom d'un utilisateur fictif,
avec toutes les permissions et l'organisation d'essai `22222222-2222-2222-2222-222222222222`. Le profil
`bouchon` remplace le Kernel par des réponses d'essai.

```bash
curl http://localhost:8080/api/moi                # le contexte fictif et ses permissions
curl http://localhost:8080/api/moi/organisation   # l'organisation d'essai et ses deux agences
curl http://localhost:8080/api/sample-items       # [] : l'exemple fonctionne et la base est vide
```

Le démarrage avec `jeton-fictif` affiche un avertissement dans le journal. N'activez jamais ces profils
en production. **Avec un vrai jeton**, ajoutez `-H "Authorization: Bearer <jeton>"` : ce jeton est
toujours vérifié, même avec le profil `jeton-fictif`. Détails : [docs/securite.md](docs/securite.md),
§ 3.

- Swagger UI : http://localhost:8080/swagger-ui.html
- Description OpenAPI : http://localhost:8080/v3/api-docs

## 5. Variables d'environnement

| Variable | Rôle | Valeur du modèle | En local | Secret |
| --- | --- | --- | --- | --- |
| `APP_PORT` | Port HTTP de l'application | `8080` | `8080` | non |
| `SPRING_PROFILES_ACTIVE` | Profils Spring | `local` | `local`, ou `local,jeton-fictif,bouchon` sans compte ni Kernel ([§ 4.6](#46-vérifier)) | non |
| `APP_HOST` | Domaine de production (Traefik) | `demo.yowyob.com` | inutilisée | non |
| `APP_PATH_PREFIX` | Chemin de l'API derrière Traefik | `/smartexpense-api` | inutilisée | non |
| `CONTAINER_NAME` | Nom du conteneur de production | `smart-expense` | inutilisée | non |
| `DB_HOST` | Hôte PostgreSQL | `database` | `localhost` | non |
| `DB_PORT` | Port PostgreSQL | `5432` | `5433` | non |
| `DB_NAME` | Nom de la base | `smart-expense` | inchangée | non |
| `DB_USERNAME` | Utilisateur PostgreSQL | `smart-expense` | inchangée | non |
| `DB_PASSWORD` | Mot de passe PostgreSQL | vide | le vôtre | oui |
| `REDIS_HOST` | Hôte Redis | `redis-dev` | `localhost` | non |
| `REDIS_PORT` | Port Redis | `6379` | `6380` | non |
| `REDIS_PASSWORD` | Mot de passe Redis | vide | vide | oui, en production |
| `KAFKA_BOOTSTRAP_SERVERS` | Adresse de Kafka | `yowyob-shared-kafka:9092` | inchangée : aucun code ne s'y connecte encore | non |
| `KAFKA_GROUP_ID` | Groupe de consommateurs Kafka | `smart-expense` | inchangée | non |
| `ELASTICSEARCH_URI` | Adresse d'Elasticsearch | vide | vide : le contrôle de santé `elasticsearch` répond UNKNOWN | non |
| `MINIO_ENDPOINT`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY` | Stockage MinIO, désactivé dans `.yowyob/infrastructure.yaml` | vides | vides | oui, pour les clés |
| `KERNEL_BASE_URL` | Adresse du Kernel | `https://kernel-core-dev.yowyob.com` | inchangée ([§ 8](#8-kernel-yowyob)) | non |
| `KERNEL_CLIENT_ID` | Identifiant de notre ClientApplication | `smart-expense-1a79fcc5` | inchangée | non |
| `KERNEL_API_KEY` | Clé de la ClientApplication | vide | fournie par P1 | **oui** |
| `KERNEL_TENANT_ID` | Tenant | `11111111-1111-1111-1111-111111111111` (fictif) | inchangée, jusqu'au vrai tenant fourni par YowYob | non |

- Les profils `local`, `jeton-fictif` et `bouchon` n'ont pas de fichier `application-*.yml` : leurs
  réglages sont dans le code, avec des valeurs par défaut qui conviennent.
- Les réglages facultatifs de la sécurité et du cache (`SMARTEXPENSE_SECURITE_…`,
  `SMARTEXPENSE_CACHE_DUREEKERNEL`) sont décrits dans [docs/securite.md](docs/securite.md), § 7.
- `FEATURES.md` cite aussi `SWAGGER_SERVER_URL` et `LIQUIBASE_ENABLED` : `application.yml` ne les lit
  pas, les définir n'a aucun effet.
- En production, ces valeurs viennent du Vault de Yowyob ([§ 11](#11-production-yowyob)).

## 6. Architecture et organisation du code

```text
src/main/java/com/yowyob/smartexpense/
├── SmartExpenseApplication.java      point d'entrée
├── domain/model/                     objets métier, sans dépendance à Spring
├── application/
│   ├── port/in/                      cas d'usage offerts (interfaces et commandes)
│   ├── port/out/                     besoins du métier (persistance, journal ; Kernel dans kernel/)
│   ├── securite/                     ContexteUtilisateur et matrice des permissions
│   └── service/                      implémentation des cas d'usage
├── adapter/
│   ├── in/web/                       contrôleurs REST, format des erreurs, corrélation
│   ├── in/web/securite/              lecture du jeton, /api/moi, jeton fictif
│   ├── out/persistence/              R2DBC : entités, dépôts, adaptateurs des ports
│   ├── out/kernel/                   appels typés au Kernel (AppelKernel) et cache Redis
│   └── out/kernel/bouchon/           réponses d'essai du profil bouchon
└── config/                           configuration Spring : sécurité, cache, OpenAPI…
src/main/resources/
├── application.yml                   configuration, alimentée par les variables d'environnement
└── db/changelog/                     migrations Liquibase : db.changelog-master.yaml, puis changes/
src/test/java/…                       tests, dans la même arborescence
docs/securite.md                      guide de la sécurité et des appels au Kernel
```

Les dépendances vont de l'extérieur vers le centre : `adapter` → `application` → `domain`. Le domaine
n'importe ni Spring ni R2DBC, et un service ne connaît que des ports, jamais un adaptateur.

**Ajouter une fonctionnalité**, dans cet ordre :

1. le modèle dans `domain/model`, avec ses règles et leurs tests unitaires ;
2. le cas d'usage dans `application/port/in`, et ses besoins dans `application/port/out` ;
3. le service dans `application/service`, qui exige d'abord la permission
   (`ctx.exiger(Permission.…)`), puis ne touche que les données du tenant et de l'organisation du
   contexte ;
4. la persistance dans `adapter/out/persistence`, avec un nouveau changeSet Liquibase ;
5. le contrôleur dans `adapter/in/web`, qui reçoit le `ContexteUtilisateur` et le passe au cas
   d'usage.

Les exemples de code sont dans [docs/securite.md](docs/securite.md), § 2.

L'exemple `SampleItem` montre ce découpage. Son contrôleur prend le tenant dans le `ContexteUtilisateur`,
tiré du jeton vérifié, et son adaptateur crée une ligne avec `R2dbcEntityTemplate.insert()` (pièges de
R2DBC : [docs/securite.md](docs/securite.md), § 5). Il reste incomplet : il n'exige aucune permission, et
sa table n'a pas de colonne `organisation_id`. L'exemple sera supprimé dès que la première API
`/depenses` fonctionnera.

**Liquibase**

- Le schéma ne change que par un nouveau changeSet. Ne modifiez jamais un changeSet déjà appliqué :
  Liquibase vérifie sa somme de contrôle et l'application refuse alors de démarrer.
- Un nouveau changeSet va dans son propre fichier de `db/changelog/changes/`, nommé par la date,
  l'heure et le module, par exemple `20261228-1000-s1-categories.yaml`. `db.changelog-master.yaml` les
  charge tous, dans l'ordre alphabétique des noms.
- Ne renommez pas `001-initial-schema` ni son auteur `yowyob-initializr` : Liquibase identifie un
  changeSet par ce couple et le rejouerait sur les bases existantes.
- P3 (lot B) tient le schéma : prévenez-le avant d'ajouter ou de modifier une table.

**Erreurs** : `ApiExceptionHandler` donne la même forme à toutes les réponses d'erreur (`success`,
`status`, `error`, `message`, `details`, `timestamp`). Une erreur inattendue est journalisée côté serveur
et renvoyée sans détail interne. Ce format doit passer à problem+json (P2).

## 7. Tests, couverture et intégration continue

```bash
mvn test      # tests unitaires, sans base ni Redis
mvn verify    # tests, rapport de couverture et contrôle du palier : ce que lance la CI
```

- Le rapport de couverture est écrit dans `target/site/jacoco/index.html`.
- `mvn verify` échoue si la couverture des lignes est sous le palier `couverture.minimum` de `pom.xml` :
  0.10 au sprint 0, 0.40 à la fin du sprint 2, 0.60 à la fin du sprint 4, 0.70 au sprint 6
  (ENF-KSM-38). P10 relève le palier ; personne ne le baisse.
- Les tests de persistance sur un vrai PostgreSQL (`JournalR2dbcAdapterTest`,
  `SampleItemRepositoryAdapterTest`) ne tournent que sur demande, car la CI n'a pas de base. Lancez
  l'application une fois pour appliquer les migrations, chargez le `.env` ([§ 4.5](#45-charger-le-env-et-lancer-lapplication)),
  puis lancez `SMARTEXPENSE_TESTS_POSTGRES=oui mvn test`.

| Workflow | Déclenchement | Ce qu'il fait |
| --- | --- | --- |
| `ci.yml` (job `test`) | chaque push, sur toute branche ; chaque pull request vers `main` | Vérifie le contrat de `docker-compose.prod.yml`, puis lance `mvn -B -ntp verify` avec Java 21 ; en cas d'échec, rapport et issue (ci-dessous) |
| `docker-publish.yml` | push sur `main`, étiquette `v*.*.*`, ou lancement manuel | Construit l'image et la publie sur `ghcr.io/esf-2026-2027/smart-expense-api` (étiquettes `main` et `sha-…`) |
| `deploy.yml` | lancement manuel seulement | Déploiement, en attente : le serveur et ses secrets ne sont pas prêts |

Pour rejouer la CI sur votre poste (sous Windows, depuis Git Bash) :

```bash
bash scripts/check-production-compose.sh . docker-compose.prod.yml app smart-expense
mvn verify
```

### Quand la CI échoue

La dernière étape de `ci.yml` lance `scripts/rapport-ci.mjs`. Il lit la sortie de chaque étape, gardée
dans `ci-logs/`, et les rapports de tests de Maven (`target/surefire-reports`), puis :

- écrit un rapport en tête de la page de l'exécution : l'étape en échec, les fichiers et les lignes en
  cause, et ce qu'il faut faire ;
- annote ces lignes, visibles dans l'onglet « Files changed » de la pull request ;
- ouvre l'issue « CI en échec : &lt;branche&gt; », assignée à l'auteur du push et qui mentionne la personne
  chargée du suivi de la CI (variable de dépôt `CI_MENTION`, `brice-10` par défaut) ; GitHub les prévient
  tous les deux par e-mail ;
- commente cette issue à chaque nouvel échec sur la même branche, et la ferme quand la branche repasse
  au vert.

Les journaux et les rapports de tests restent téléchargeables 14 jours (artefact `journaux-ci`). Un
nouveau push sur une branche annule l'exécution encore en cours sur cette branche, et une exécution
s'arrête au bout de 20 minutes.

Pour essayer le rapport sur votre poste, sans rien envoyer à GitHub :

```bash
mkdir -p ci-logs && mvn -B -ntp verify 2>&1 | tee ci-logs/maven.log
ETAPES='{"maven":{"outcome":"failure"}}' STATUT_JOB=failure node scripts/rapport-ci.mjs --simulation
```

## 8. Kernel Yowyob

Le backend appelle le Kernel par les ports de `application/port/out/kernel` (organisation,
notifications, fichiers). Leurs adaptateurs, dans `adapter/out/kernel`, passent tous par
`AppelKernel`. Chaque appel porte :

- `X-Client-Id` et `X-Api-Key`, tirés des variables `KERNEL_*` ;
- le jeton de l'utilisateur, relayé tel quel ;
- `X-Tenant-Id` et `X-Organization-Id`, tirés de ce jeton ;
- l'`X-Correlation-Id` de la requête.

Le mode d'emploi est dans [docs/securite.md](docs/securite.md), § 6. Les clients générés
`*KernelClient`, qui rendent du JSON brut, ne servent plus au nouveau code. La liste des endpoints de
chaque service est dans [API_USAGE.md](API_USAGE.md).

| | Développement | Production |
| --- | --- | --- |
| Kernel | https://kernel-core-dev.yowyob.com | https://kernel-core.yowyob.com |
| Portail de connexion (YowAuth) | https://auth-dev.yowyob.com | https://auth.yowyob.com |
| Swagger du Kernel | https://kernel-core-dev.yowyob.com/swagger-ui/index.html | https://kernel-core.yowyob.com/swagger-ui/index.html |

L'adresse `kernel-dev.yowyob.com` n'existe pas : n'utilisez que celles du tableau.

**État de l'accès au 23 décembre 2026.** L'administrateur du Kernel a validé notre ClientApplication
`smart-expense-1a79fcc5` sur le Kernel de développement : c'est lui que vise `KERNEL_BASE_URL`. Le
Kernel de production répond encore `401 invalid_client` (« Invalid client application credentials. ») ;
il viendra avec le déploiement.

**Appels sans utilisateur connecté.** La clé seule ne suffit pas : `/api/roles` et
`/api/organizations/…` répondent `403` (« droits insuffisants pour cette action »). Le Kernel ne délivre
pas de jeton à l'application (pas de `client_credentials`) : un appel fait pour un utilisateur porte son
jeton, en plus des en-têtes ci-dessus. Les endpoints liés à une organisation, comme ceux des
notifications, exigent aussi l'en-tête `X-Organization-Id`, et le Kernel vérifie que l'organisation est
abonnée au service. Un traitement sans utilisateur, comme un consommateur Kafka, ne peut donc pas
encore appeler le Kernel ([docs/securite.md](docs/securite.md), § 9). Jusqu'à la connexion par SSO,
travaillez avec le profil `bouchon` ([§ 4.6](#46-vérifier)).

**Règles de sécurité**

- `KERNEL_API_KEY` est un secret serveur : jamais dans Git, ni dans un journal, ni dans un message
  public. P1 la transmet en message privé. Si elle fuit, prévenez P1 tout de suite pour la faire changer.
- Aucun contrôleur ne lit l'organisation dans un en-tête ou un paramètre : elle vient du jeton vérifié.
- Le navigateur n'appelle jamais le Kernel : il passe par le BFF du frontend.

## 9. Travailler en équipe

Les règles complètes sont dans le document de répartition des tâches ([§ 13](#13-documents-de-référence)).
L'essentiel :

```bash
git switch main
git pull
git switch -c feat/s3-creation-depense
# … modifications et commits …
mvn -q verify
git push -u origin feat/s3-creation-depense
```

Ouvrez ensuite une pull request vers `main` sur GitHub, ou avec `gh pr create --base main`.

- **Jamais de push direct sur `main`.** Les règles de protection ne sont pas encore actives : c'est une
  discipline d'équipe en attendant.
- **Branches** : `<type>/<module>-<sujet>`, par exemple `feat/s3-creation-depense`,
  `fix/k3-expiration-jeton` ou `docs/readme-installation`. Types : `feat`, `fix`, `test`, `refactor`,
  `docs`, `chore`. Le module reprend les codes du plan (K1 à K4, S1 à S14, D1).
- **Commits** : `type: description` en français, comme dans l'historique, par exemple
  `feat: créer une dépense depuis le formulaire`.
- **Revue** : une pull request est relue par un membre d'un autre lot. Elle n'est fusionnée que si la
  CI (`test`) est verte et si le critère « terminé quand » du sprint est rempli.
- **Mise à jour de la branche** : `git fetch origin`, puis `git merge origin/main`.
- **Contrats partagés** (permission, format d'événement, API) : ils ne changent qu'avec leur garant, et
  le changement est annoncé à tous. Une API modifiée est relue par P2 et P8, puis le client TypeScript
  du frontend est régénéré.
- **Fins de ligne** : sous Windows, Git convertit entre LF et CRLF (`core.autocrlf=true`). Les
  avertissements « LF will be replaced by CRLF » sont normaux : le dépôt garde des fins de ligne LF.

## 10. Docker

`docker-compose.yml` sert à vérifier l'image en local :

```bash
docker compose up -d --build     # construit l'image, lance l'application, son PostgreSQL et son Redis
docker compose logs -f app       # suit le journal de l'application
docker compose down              # arrête et supprime les conteneurs
```

- La première construction prend une dizaine de minutes : Maven télécharge toutes les dépendances dans
  l'image, et recommence à chaque modification du code.
- Le conteneur `app` lit le `.env`, mais Compose y remplace ce qui doit concorder avec ses propres
  services. L'application rejoint PostgreSQL et Redis par le réseau interne (`postgres:5432`,
  `redis:6379`), avec la base, l'utilisateur et le mot de passe du service `postgres` : si
  `DB_PASSWORD` est vide, les deux prennent `dev-password`.
- PostgreSQL est publié sur `127.0.0.1:5434`, et Redis, sans mot de passe, sur `127.0.0.1:6381`.
  Kafka et Elasticsearch ne sont pas lancés : l'application n'en a pas encore besoin.
- L'application publiée sur le port 8080 entre en conflit avec celle lancée depuis l'IDE : arrêtez l'une
  des deux.
- `.dockerignore` écarte le `.env`, `target/`, `.git/` et les réglages des IDE : aucun secret n'entre
  dans l'image.

Pour le développement de tous les jours, préférez l'IDE avec les conteneurs du [§ 4.3](#43-lancer-postgresql-et-redis).

## 11. Production Yowyob

`docker-compose.yml` est réservé au développement local et peut lancer PostgreSQL. En production,
utiliser exclusivement `docker-compose.prod.yml`. Les choix effectifs sont consignés dans
`.yowyob/infrastructure.yaml` : `shared`, `dedicated`, `external` ou `disabled` indépendamment pour
PostgreSQL, Redis, Kafka, Elasticsearch et MinIO. Seuls les services marqués `dedicated` peuvent
être créés par ce Compose ; la CI refuse toute création non déclarée. Traefik reste partagé.

Le `.env` de production n'est jamais commité. Un DevOps le crée avec le playbook
`yowyob/deployment-platform/ansible/playbooks/provision-env.yml` à partir d'un Ansible Vault situé
hors du dépôt. Seul `.env.example`, sans secret, est versionné.

En production, `SPRING_PROFILES_ACTIVE` ne contient jamais `jeton-fictif` ni `bouchon`. Le premier
donnerait toutes les permissions aux requêtes venues de la machine elle-même ; le second couperait
l'application du Kernel.

## 12. Dépannage

| Symptôme | Cause probable | Solution |
| --- | --- | --- |
| `Repository not found` au `git clone` | Invitation à l'organisation non acceptée | Accepter l'invitation sur https://github.com/ESF-2026-2027, ou la demander |
| `UnsupportedClassVersionError` … `class file versions up to 52.0` | Maven tourne sous Java 8 : `JAVA_HOME` n'est pas définie et un ancien Java passe en tête du PATH | Définir `JAVA_HOME` vers un JDK 21 ou plus récent ([§ 3](#3-prérequis)), rouvrir le terminal, vérifier `mvn -v` |
| `release version 21 not supported` | Maven tourne sous un JDK plus ancien que 21 | Installer un JDK 21 ou plus récent et y faire pointer `JAVA_HOME` |
| `mvn` introuvable | Maven n'est pas installé (le dépôt n'a pas de `mvnw`) | Installer Maven 3.9 ou plus récent |
| Démarrage en échec, `Connection refused` vers PostgreSQL | Conteneur arrêté, ou `DB_HOST` et `DB_PORT` faux | `docker ps`, puis vérifier le `.env` |
| `password authentication failed for user "smart-expense"` | `DB_PASSWORD` diffère du mot de passe fixé à la création du volume | Reprendre ce mot de passe, ou recréer le conteneur et son volume (les données sont perdues) |
| `port is already allocated` au `docker run` | Port déjà pris sur le poste | Choisir un autre port dans la commande et dans le `.env` |
| `Port 8080 was already in use` | Une autre application écoute sur 8080 | Mettre `APP_PORT=8081` dans le `.env`, ou arrêter l'autre application |
| `/actuator/health` répond `503` et `DOWN`, parfois après 60 s | Redis injoignable ; l'API continue de répondre, en lisant le Kernel sans cache | Vérifier le conteneur `smartexpense-redis`, `REDIS_HOST` et `REDIS_PORT` |
| `DOWN`, et `Elasticsearch health check failed` dans le journal | `ELASTICSEARCH_URI` absente au lieu de vide, par exemple après un chargement par PowerShell | Sans gravité : lancer depuis VS Code ou Bash pour retrouver `UNKNOWN` |
| `elasticsearch` à `UNKNOWN` dans la santé | `ELASTICSEARCH_URI` est vide | Normal tant que l'Elasticsearch partagé n'est pas ouvert |
| `401` sur `/api/…`, avec `WWW-Authenticate: Bearer` | Requête sans jeton | En local, lancer avec le profil `jeton-fictif` ([§ 4.6](#46-vérifier)) ; sinon, ajouter `-H "Authorization: Bearer <jeton>"` |
| `401`, avec `error="invalid_token"` | Jeton faux, expiré, ou émis par un autre que le Kernel | Se reconnecter pour obtenir un jeton neuf |
| `403`, avec `details.manquants` | Le jeton ne dit pas pour quelle organisation l'utilisateur agit | Choisir une organisation sur Yowyob One ID, puis recommencer ; si le refus persiste, comparer avec `details.champsDuJeton` ([docs/securite.md](docs/securite.md), § 8) |
| `403`, avec `details.permission` | Le jeton n'a pas la permission requise | Normal si le rôle ne la prévoit pas : voir la matrice dans [docs/securite.md](docs/securite.md), § 4 |
| `502`, « Le Kernel a renvoyé une réponse inattendue. » | Le Kernel a refusé l'appel, souvent par un `401` : clé, application ou jeton refusés, par exemple le jeton fictif sans le profil `bouchon` | Avec `jeton-fictif`, ajouter le profil `bouchon` ; sinon, lire le journal du serveur, qui donne le statut du Kernel et l'`X-Correlation-Id` |
| `503`, « La vérification du jeton est momentanément impossible… » | Le backend ne peut pas lire les clés publiques du Kernel : Kernel injoignable, ou sans réponse en 5 s | Réessayer ; si cela dure, vérifier `KERNEL_BASE_URL` et que le Kernel de dev répond |
| `503` ou `504`, « Le Kernel est momentanément indisponible… » ou « … n'a pas répondu à temps… » | Un appel au Kernel a échoué : Kernel injoignable, saturé (`429`, `503`) ou sans réponse en 10 s | Réessayer ; en local sans Kernel, ajouter le profil `bouchon` |
| `400`, « Failed to read HTTP message », avec un texte accentué | Sous Windows, `curl -d '…'` n'envoie pas le texte en UTF-8 | Écrire le corps dans un fichier UTF-8 et l'envoyer par `--data-binary @fichier.json` |
| Kernel : `401 invalid_client` | `KERNEL_BASE_URL` vise le Kernel de production, ou clé erronée | Mettre `https://kernel-core-dev.yowyob.com` ; vérifier `KERNEL_API_KEY` |
| Kernel : `403`, « droits insuffisants pour cette action » | Appel sans jeton d'utilisateur, par exemple hors d'une requête | Appeler le Kernel par `AppelKernel`, qui relaie le jeton ; d'ici la connexion par SSO, utiliser le profil `bouchon` |
| Kernel : `400`, « X-Organization-Id is required… » | Endpoint lié à une organisation, appelé sans cet en-tête | Appeler le Kernel par `AppelKernel`, qui l'ajoute à chaque appel |
| Kernel : `403`, « Organization is not subscribed to service … » | Organisation non abonnée à ce service | Demander l'abonnement à YowYob, via P1 |
| `UnknownHostException` sur `kernel-dev.yowyob.com` | Adresse inexistante | Utiliser une adresse du tableau du [§ 8](#8-kernel-yowyob) |
| Les valeurs du `.env` sont ignorées | Spring Boot ne lit pas le fichier `.env` | Le charger comme au [§ 4.5](#45-charger-le-env-et-lancer-lapplication) |
| PowerShell : `Impossible de lier le paramètre « Headers »` (`Cannot bind parameter 'Headers'`) | `curl` y désigne `Invoke-WebRequest` | Écrire `curl.exe` |

## 13. Documents de référence

- **SmartExpense : répartition des tâches** : lots, qui fait quoi, calendrier, dépendances et règles de
  travail.
- **SmartExpense — Mise à jour : ce que yow_devstarter fournit vraiment** : écarts entre le projet généré
  et le besoin, sécurité, configuration.

Ces deux documents sont partagés avec l'équipe ; demandez le lien si vous ne l'avez pas.

Dans le dépôt :

- [docs/securite.md](docs/securite.md) : sécurité de l'API, appels au Kernel, journal, réglages et
  pièges de R2DBC ;
- [docs/kernel/catalogue-permissions.json](docs/kernel/catalogue-permissions.json) : catalogue des
  permissions et des rôles à soumettre au Kernel ;
- [API_USAGE.md](API_USAGE.md) : services et endpoints du Kernel consommés ;
- [FEATURES.md](FEATURES.md) : options choisies à la génération, et leurs variables ;
- `.yowyob/` : contrat de génération et d'infrastructure (`infrastructure.yaml`, `project.yaml`).
