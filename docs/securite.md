# Sécurité de l'API SmartExpense

Ce guide sert à chaque membre de l'équipe qui écrit un contrôleur ou un cas d'utilisation, ou qui
appelle l'API en local. Code : `config/SecurityConfiguration.java` et `adapter/in/web/securite/` ;
appels au Kernel : `adapter/out/kernel/`.

## 1. Ce que l'API vérifie

Chaque requête vers l'API porte le jeton d'accès d'un utilisateur, émis par le Kernel au moment de
la connexion par Yowyob One ID :

```
Authorization: Bearer <jeton>
```

Le backend vérifie la signature avec les clés publiques du Kernel
(`{KERNEL_BASE_URL}/.well-known/jwks.json`, RS256). Il vérifie aussi que l'émetteur vaut
`kernel-core` et que le jeton n'a pas expiré. Il ne contacte le Kernel que pour lire ses clés, puis
les garde en mémoire.

| Situation | Réponse |
|---|---|
| Pas de jeton | `401`, `WWW-Authenticate: Bearer` |
| Jeton faux, d'un autre émetteur ou expiré | `401`, `WWW-Authenticate: Bearer error="invalid_token"` |
| Jeton valable, mais aucune organisation choisie | `403`, `details.manquants` donne le champ absent |
| Jeton valable, mais sans la permission qu'exige l'action | `403`, `details.permission` donne la permission requise |
| Clés du Kernel illisibles (Kernel injoignable ou sans réponse en 5 s) | `503` |

Toutes ces réponses ont la même forme que les autres erreurs de l'API :
`{"success": false, "status", "error", "message", "details"?, "timestamp"}`.

Restent ouverts sans jeton : `/actuator/health/**` (sondes Docker et Traefik), `/actuator/info`,
`/v3/api-docs/**` et Swagger UI. Le reste, `/actuator/metrics` compris, exige un jeton.

## 2. Écrire un contrôleur et un cas d'utilisation

Le contrôleur déclare un `ContexteUtilisateur`, tiré du jeton vérifié, et le passe au cas
d'utilisation. Le tenant et l'organisation ne se lisent jamais dans un en-tête ni dans un paramètre.

```java
@PostMapping
Mono<DepenseReponse> creer(ContexteUtilisateur ctx, @Valid @RequestBody CreerDepenseRequete requete) {
  return creerDepense.executer(ctx, requete.versCommande()).map(DepenseReponse::depuis);
}
```

Le cas d'utilisation exige la permission, puis ne lit et n'écrit que les données de
`ctx.tenantId()` et de `ctx.organisationId()` :

```java
public Mono<Depense> executer(ContexteUtilisateur ctx, CreerDepenseCommande commande) {
  ctx.exiger(Permission.DEPENSE_SAISIR);   // sinon AccesRefuseException, donc 403
  ...
}
```

- Le dépôt filtre toujours sur le tenant et l'organisation : une dépense d'une autre organisation
  est donc introuvable. Le contrôleur traduit cette absence en **404**, pas en 403, pour ne pas
  révéler qu'elle existe :
  `.switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Dépense introuvable.")))`.
- `ctx.possede(Permission.X)` sert à adapter une réponse, par exemple à masquer un montant, sans
  refuser l'action.
- **Champs invalides.** Annoter la requête (`@NotBlank`, `@Positive`…) et la déclarer `@Valid` :
  l'API répond 400 « La requête est invalide. », avec dans `details` chaque champ fautif et son
  message. Une contrainte posée sur un paramètre (`@RequestParam @Max(100) int taille`) répond de
  même. Écrire ce message en français dans l'annotation, par exemple
  `@NotBlank(message = "Le libellé est obligatoire.")` : sans lui, sa langue dépend du serveur.

## 3. Appeler l'API en local

**Avec un vrai jeton**, par exemple celui de la session du front, ou celui de `POST /api/auth/login`
sur le Kernel de dev quand YowYob aura fourni un compte d'essai :

```bash
curl -H "Authorization: Bearer $JETON" http://localhost:8080/api/moi
```

**Sans compte : le profil `jeton-fictif`.** Une requête venue de la machine elle-même et sans
en-tête `Authorization` agit au nom d'un utilisateur fictif. Celui-ci a toutes les permissions et
l'organisation d'essai `22222222-2222-2222-2222-222222222222`.

```bash
SPRING_PROFILES_ACTIVE=local,jeton-fictif,bouchon   # dans le .env, ou dans la configuration de lancement de l'IDE
curl http://localhost:8080/api/moi
```

- Le jeton fictif n'ouvre rien chez le Kernel : le profil `bouchon` remplace alors les appels au
  Kernel par des réponses d'essai.
- Un vrai jeton, s'il est fourni, est toujours vérifié. Une requête venue d'une autre machine, ou
  passée par un proxy (`X-Forwarded-For`), n'en profite jamais. Le démarrage l'annonce par un
  avertissement. **Ne jamais activer ce profil en production.**
- Pour essayer un refus, limiter les permissions :
  `SMARTEXPENSE_SECURITE_JETONFICTIF_PERMISSIONS=smartexpense.depense.saisir`.

**Swagger UI** (`http://localhost:8080/swagger-ui.html`) : bouton « Authorize », puis coller le
jeton sans le mot `Bearer`. En profil `jeton-fictif`, les essais passent sans jeton.

**`GET /api/moi`** rend ce que le backend comprend du jeton : utilisateur, tenant, organisation,
agence et permissions. Le front s'en sert pour afficher ou masquer une action.

## 4. La matrice des permissions

`application/securite/Permission.java` donne une constante par action protégée, avec le code que le
Kernel place dans le champ `permissions` du jeton : `smartexpense.<objet>.<action>`.

C'est une **proposition**. La matrice RBAC est l'arbitrage ESF-019, à faire signer par la MOA. Les
codes peuvent changer, le mécanisme non.

Le Kernel ne met ces codes dans les jetons qu'après approbation de notre catalogue,
`docs/kernel/catalogue-permissions.json`. Ce fichier contient les permissions et quatre rôles par
défaut : Employé, Gestionnaire, Contrôleur financier, Administrateur.

- **Ajouter, renommer ou retirer une permission** : modifier `Permission.java` et le catalogue dans
  le même commit. `CataloguePermissionsTest` échoue s'ils divergent.
- **Soumettre le catalogue** (le propriétaire de la ClientApplication, une fois la matrice validée) :
  `POST /api/client-applications/mine/{clientApplicationId}/permission-catalog` sur le Kernel, avec
  le fichier pour corps. `clientApplicationId` est l'UUID de l'application sur DevStarter, pas
  `smart-expense-1a79fcc5`. Un administrateur du Kernel approuve ensuite la soumission. Les rôles
  sont enfin attribués aux personnes dans chaque organisation.

## 5. Le journal des actions sensibles

Chaque action sensible laisse une entrée dans `journal_actions` : qui, quoi, sur quel objet,
quand, l'état avant et après, le motif et la requête d'origine. C'est le cas de la validation, du
rejet ou de l'annulation d'une dépense, de la modification d'un budget, et de toute transition
d'état. Le service écrit l'objet et l'entrée dans la même transaction (`@Transactional`) : si l'une
échoue, l'autre est annulée.

```java
journal.enregistrer(EntreeJournal.par(ctx)
    .action("depense.rejetee")          // au passé
    .objet("depense", depense.id())
    .etats("SOUMISE", "REJETEE")
    .motif(motif)
    .construire())
```

- Pour un traitement sans utilisateur, par exemple un événement eShop reçu :
  `EntreeJournal.parService("eshop", tenantId, organisationId)`, plus `.source(idDeLaCommande)`.
- `GET /api/journal`, avec `?objetType=depense&objetId=…&page=0&taille=50` en option, exige
  `smartexpense.journal.lire` (ESF-177). Il ne rend que l'organisation de l'appelant.
- Chaque réponse porte `X-Correlation-Id`, repris du BFF ou créé. Le journal l'enregistre, et les
  erreurs inattendues le citent dans les journaux du serveur.

> **Pièges à éviter avec Spring Data R2DBC.**
>
> - Un objet dont l'identifiant est fixé d'avance (`UUID.randomUUID()` dans le domaine) n'est pas
>   inséré par `repository.save()`. Spring le prend pour une ligne existante et fait un `UPDATE`
>   qui ne touche rien, sans erreur. Une création passe donc par `R2dbcEntityTemplate.insert()`,
>   comme dans `SampleItemRepositoryAdapter` et `JournalR2dbcAdapter`. `repository.save()` ne sert
>   qu'à modifier une ligne qui existe déjà.
> - PostgreSQL garde l'heure à la microseconde près, et Java à la nanoseconde. Couper l'heure dès
>   la création, avec `Instant.now().truncatedTo(ChronoUnit.MICROS)` : sinon l'heure rendue à la
>   création diffère de celle relue ensuite.

## 6. Appeler le Kernel

Un cas d'utilisation passe par un port de `application/port/out/kernel/`. Il ne touche jamais au
`WebClient`.

```java
organisations.organisation(ctx)          // Mono<Organisation>, gardée 10 min dans Redis
organisations.agences(ctx)               // Flux<Agence>, gardées aussi
notifications.notifier(ctx, new Notification(employeId, Canal.IN_APP, "Dépense rejetée", texte))
fichiers.deposer(ctx, new FichierAEnvoyer("recu.pdf", "application/pdf", octets))  // Mono<FichierDepose>
fichiers.lienTemporaire(ctx, fichierId)  // lien à durée limitée : en redemander un à chaque affichage
```

Chaque appel porte le jeton de l'utilisateur, relayé tel quel, et `X-Tenant-Id` et
`X-Organization-Id`, tirés du `ContexteUtilisateur`. Il porte aussi `X-Client-Id` et `X-Api-Key`,
ceux de l'application, et le `X-Correlation-Id` de la requête. `AppelKernel` retire l'enveloppe
`{success, data}` et rend des objets typés.

Pour un nouvel appel :

1. Ajouter une méthode au port.
2. L'écrire dans l'adaptateur avec `AppelKernel`, en prenant le chemin et les champs dans le
   Swagger du Kernel.
3. L'écrire aussi dans le bouchon.

Les DTO du Kernel sont des `record` annotés `@JsonIgnoreProperties(ignoreUnknown = true)`, avec
des `Boolean` et jamais des `boolean`, car Jackson 3 refuse un `null` dans un champ primitif. Les
clients générés `*KernelClient`, qui rendent du JSON en `String`, ne servent plus au nouveau code.

Ce que voit le client quand le Kernel échoue :

| Kernel | Client |
|---|---|
| 403 | 403 « Le Kernel refuse cette action pour ce compte. » |
| 404 | 404 « Objet introuvable dans le Kernel. » |
| Injoignable, 429 ou 503 | 503, réessayer |
| Pas de réponse en 10 s | 504, réessayer |
| 401, 400, autre 5xx, `success: false`, réponse illisible | 502 |

Un 401 du Kernel n'arrive jamais tel quel au client, qui le prendrait pour la fin de sa propre
session. Le statut du Kernel reste dans le journal du serveur, avec la corrélation.

- **Notification.** L'action est déjà faite, et un échec d'envoi ne doit pas l'annuler. Le cas
  d'utilisation journalise l'échec et continue, avec `.onErrorResume(...)`.
- **Cache.** La clé vaut `smartexpense:kernel:<objet>:<tenant>:<organisation>`. Ne mettre en
  cache que ce que tout membre de l'organisation peut voir. Si Redis tombe, la lecture va au
  Kernel et la requête aboutit. Redis est alors laissé de côté 30 s, avec un seul avertissement
  dans le journal.
- **Sans le Kernel : profil `bouchon`.** Il fournit une organisation d'essai à deux agences. Les
  notifications sont gardées en mémoire, et un test les relit par `NotificationBouchon.envoyees()`.
  Les fichiers restent en mémoire, avec des liens `https://bouchon.invalid/…`. Comme dans le
  Kernel, un fichier d'une autre organisation y est introuvable. Le vrai Kernel refuse le jeton
  fictif (502) : ce profil va donc avec `bouchon`.
- **`GET /api/moi/organisation`** rend l'organisation et ses agences, le siège en premier. Avec un
  vrai jeton, c'est le moyen de vérifier toute la chaîne d'un appel au Kernel.

## 7. Réglages

Les valeurs par défaut conviennent au Kernel de dev comme à celui de prod. Seule `KERNEL_BASE_URL`
change.

| Propriété | Variable d'environnement | Défaut |
|---|---|---|
| `smartexpense.securite.jwks-uri` | `SMARTEXPENSE_SECURITE_JWKSURI` | `{KERNEL_BASE_URL}/.well-known/jwks.json` |
| `smartexpense.securite.emetteur` | `SMARTEXPENSE_SECURITE_EMETTEUR` | `kernel-core` |
| `smartexpense.securite.client-id-attendu` | `SMARTEXPENSE_SECURITE_CLIENTIDATTENDU` | vide : pas de vérification |
| `smartexpense.securite.jeton-fictif.*` | `SMARTEXPENSE_SECURITE_JETONFICTIF_…` | voir `ProprietesSecurite` |
| `smartexpense.cache.duree-kernel` | `SMARTEXPENSE_CACHE_DUREEKERNEL` | `10m` ; `0` coupe le cache |

## 8. À confirmer sur un vrai jeton (P1)

- **Noms des champs.** La configuration OpenID du Kernel annonce `tenantId`, `organizationId` et
  `agencyId`. Le guide SSO nomme l'agence `aid`, et le cahier SSO l'organisation `oid`. Le backend
  lit les deux formes. Si `GET /api/moi` répond 403, `details.champsDuJeton` liste les champs que
  le jeton porte vraiment.
- **Format du champ `permissions`.** Une liste, ou une chaîne séparée par des espaces : les deux
  sont lues.
- **Application destinataire.** Si le jeton porte bien `clientId`, régler
  `SMARTEXPENSE_SECURITE_CLIENTIDATTENDU=smart-expense-1a79fcc5`. Un jeton émis pour une autre
  application Yowyob sera alors refusé.
- **Appels au Kernel.** `GET /api/moi/organisation` doit rendre l'organisation. En cas de 502, le
  journal du serveur donne le statut du Kernel : un 401 veut dire clé, application ou jeton refusés.

## 9. Limite connue

Le Kernel n'accorde pas de jeton propre au backend (pas de `client_credentials`). Un appel du
backend au Kernel porte donc le jeton de l'utilisateur. Un traitement sans utilisateur, comme un
consommateur Kafka ou une tâche planifiée, ne peut pas encore appeler le Kernel. Piste à voir avec
YowYob : l'échange de jeton (`token-exchange`), que le Kernel annonce.
