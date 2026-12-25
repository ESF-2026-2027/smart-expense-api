// Rapport de la CI, lancé en dernière étape de .github/workflows/ci.yml, même après un échec.
//
// 1. Collecter : lit le résultat de chaque étape (variable ETAPES) et la sortie gardée dans
//    ci-logs/<id>.log ; côté Maven, lit aussi les rapports de tests (target/surefire-reports).
// 2. Rédiger : repère les étapes en échec et relève les fichiers et les lignes en cause.
// 3. Envoyer : écrit le rapport en tête de la page de l'exécution, annote les lignes fautives
//    (visibles dans la pull request) et tient l'issue « CI en échec : <branche> » : créée et
//    assignée à l'auteur du push, commentée à chaque nouvel échec, fermée au retour au vert.
//
// Node.js 18 ou plus, sans dépendance. Le rapport ne fait jamais échouer la CI : un problème
// de son côté devient un simple avertissement.
//
// Essai sur un poste, sans rien envoyer à GitHub (le rapport s'affiche dans le terminal) :
//   ETAPES='{"lint":{"outcome":"failure"}}' STATUT_JOB=failure node scripts/rapport-ci.mjs --simulation

import { appendFileSync, existsSync, readFileSync, readdirSync } from "node:fs";
import { join } from "node:path";

const env = process.env;
const SIMULATION = process.argv.includes("--simulation");
const JOURNAUX = env.CI_LOGS || "ci-logs";
const ESPACE = (env.GITHUB_WORKSPACE || process.cwd()).replaceAll("\\", "/").replace(/\/+$/, "");
const DEPOT = env.GITHUB_REPOSITORY || "organisation/depot";
const SERVEUR = env.GITHUB_SERVER_URL || "https://github.com";
const API = env.GITHUB_API_URL || "https://api.github.com";
const EVENEMENT = env.GITHUB_EVENT_NAME || "push";
const ACTEUR = env.GITHUB_ACTOR || "";
const MENTION = (env.CI_MENTION || "").replace(/^@/, "").trim();

const MAX_ANNOTATIONS = 10; // GitHub n'affiche que 10 annotations d'erreur par étape.
const MAX_ERREURS = 20; // erreurs listées par étape dans le rapport
const LIGNES_DE_FIN = 40; // fin du journal recopiée pour chaque étape en échec
const MAX_CORPS = 60000; // une issue ou un commentaire GitHub est limité à 65 536 caractères

const RELANCER =
  "Ce genre d'échec vient souvent d'un incident passager chez GitHub : relance l'exécution (« Re-run jobs »). S'il se répète, lis la fin du journal de l'étape dans l'exécution.";

// Nom affiché (le même que dans ci.yml) et analyse de chaque étape, par identifiant d'étape.
const ETAPES_CONNUES = {
  checkout: { nom: "Récupérer le code" },
  compose: { nom: "Vérifier le compose de production", analyser: analyserCompose },
  java: { nom: "Installer Java 21" },
  maven: { nom: "Construire et tester (Maven)", analyser: analyserMaven },
  node: { nom: "Installer Node.js 22" },
  dependances: { nom: "Installer les dépendances (npm ci)", analyser: analyserNpm },
  lint: { nom: "Lint (ESLint)", analyser: analyserEslint },
  typecheck: { nom: "Vérifier les types (TypeScript)", analyser: analyserTypes },
  build: { nom: "Construire (Next.js)", analyser: analyserBuild },
};

const RESULTATS = {
  success: "✅ réussie",
  failure: "❌ en échec",
  skipped: "⏭️ non lancée",
  cancelled: "⏹️ annulée",
};

// ---------- 1. Collecter ----------

function lireEtapes() {
  let brut = {};
  try {
    brut = JSON.parse(env.ETAPES || "{}");
  } catch {
    avertir("La variable ETAPES n'est pas du JSON : le résultat des étapes est inconnu.");
  }
  return Object.entries(brut).map(([id, etape]) => ({
    id,
    nom: ETAPES_CONNUES[id]?.nom ?? id,
    resultat: etape?.outcome ?? "inconnu",
  }));
}

const COULEURS = /\u001b\[[0-9;?]*[A-Za-z]/g;

function lireJournal(id) {
  const chemin = join(JOURNAUX, `${id}.log`);
  if (!existsSync(chemin)) return "";
  return readFileSync(chemin, "utf8").replace(COULEURS, "").replace(/\r/g, "");
}

function lireEvenement() {
  try {
    return env.GITHUB_EVENT_PATH ? JSON.parse(readFileSync(env.GITHUB_EVENT_PATH, "utf8")) : {};
  } catch {
    return {};
  }
}

function lireContexte() {
  const evenement = lireEvenement();
  const pr = evenement.pull_request;
  const sha = pr?.head?.sha ?? env.GITHUB_SHA ?? "";
  const execution = `${SERVEUR}/${DEPOT}/actions/runs/${env.GITHUB_RUN_ID ?? ""}`;
  return {
    branche: pr?.head?.ref ?? env.GITHUB_REF_NAME ?? "?",
    sha,
    court: sha.slice(0, 7) || "?",
    message: (evenement.head_commit?.message ?? pr?.title ?? "").split("\n")[0],
    lienCommit: `${SERVEUR}/${DEPOT}/commit/${sha}`,
    lienExecution:
      Number(env.GITHUB_RUN_ATTEMPT) > 1 ? `${execution}/attempts/${env.GITHUB_RUN_ATTEMPT}` : execution,
    pr: pr ? { numero: pr.number, lien: pr.html_url } : undefined,
  };
}

// ---------- 2. Rédiger : une analyse par sorte d'étape ----------
// Chaque analyse rend { resume?, erreurs, extrait?, conseils }, où chaque erreur est
// { fichier?, ligne?, colonne?, titre, message }.

function analyser(etape) {
  const journal = lireJournal(etape.id);
  const connue = ETAPES_CONNUES[etape.id];
  const analyse = connue?.analyser
    ? connue.analyser(journal)
    : { erreurs: [], conseils: [connue ? RELANCER : "Ouvre le journal de cette étape dans l'exécution."] };
  return { ...etape, ...analyse, fin: journal.trim().split("\n").slice(-LIGNES_DE_FIN).join("\n") };
}

function analyserCompose(journal) {
  const erreurs = [...journal.matchAll(/^ERROR: (.+)$/gm)].map((m) => ({
    fichier: "docker-compose.prod.yml",
    titre: "Compose de production",
    message: m[1],
  }));
  const yaml = journal.match(/yaml: line (\d+): (.+)/);
  if (yaml) {
    erreurs.push({ fichier: "docker-compose.prod.yml", ligne: Number(yaml[1]), titre: "YAML invalide", message: yaml[2] });
  }
  const commande = commandeDe("compose") ?? "bash scripts/check-production-compose.sh";
  return {
    erreurs,
    conseils: [
      `\`docker-compose.prod.yml\` ne respecte plus les règles de déploiement de Yowyob. Relance la vérification sur ton poste avec \`${commande}\`, puis corrige le fichier.`,
    ],
  };
}

function analyserMaven(journal) {
  const erreurs = [];
  const conseils = [];
  const lignes = journal.split("\n");

  // Compilation : « [ERROR] /chemin/Classe.java:[12,17] cannot find symbol », puis « symbol: » et « location: ».
  // Maven répète chaque erreur dans son résumé final : on ne la garde qu'une fois.
  const vues = new Set();
  lignes.forEach((ligne, i) => {
    const m = ligne.match(/^\[ERROR\] (.+?\.java):\[(\d+),(\d+)\] (.+)$/);
    if (!m) return;
    const details = [];
    for (let j = i + 1; j < lignes.length; j++) {
      const suite = lignes[j].match(/^(?:\[ERROR\])?\s+(symbol|location)\s*:\s*(.+)$/);
      if (!suite) break;
      details.push(`${suite[1]}: ${suite[2].trim()}`);
    }
    const erreur = {
      fichier: relatif(m[1]),
      ligne: Number(m[2]),
      colonne: Number(m[3]),
      titre: "Erreur de compilation",
      message: [m[4], ...details].join(" ; "),
    };
    const cle = `${erreur.fichier}:${erreur.ligne}:${erreur.message}`;
    if (!vues.has(cle)) {
      vues.add(cle);
      erreurs.push(erreur);
    }
  });
  if (erreurs.length) {
    conseils.push("Le code ne compile pas : corrige les erreurs ci-dessus, puis lance `mvn verify` sur ton poste avant de pousser.");
  }

  // Tests : les rapports de Surefire et de Failsafe donnent le test, le message et la ligne.
  const tests = lireRapportsDeTests();
  erreurs.push(...tests.echecs);
  if (tests.echecs.length) {
    conseils.push(
      `${tests.echecs.length} test(s) en échec sur ${tests.total} : lance \`mvn verify\` sur ton poste (ou un seul test : \`mvn test -Dtest=NomDuTest\`), puis corrige le code ou le test.`,
    );
    if (tests.echecs.some((echec) => /ApplicationContext/.test(echec.message))) {
      conseils.push(
        "Le contexte Spring ne démarre pas pendant les tests : la cause citée désigne en général une configuration manquante ou un bean mal déclaré.",
      );
    }
  }

  // Couverture : le contrôle JaCoCo de `mvn verify`.
  const regles = [...journal.matchAll(/Rule violated for (.+)$/gm)].map((m) => m[1].trim());
  if (regles.length || /Coverage checks have not been met/.test(journal)) {
    for (const regle of regles) erreurs.push({ titre: "Couverture insuffisante", message: regle });
    conseils.push(
      "La couverture des tests passe sous le palier de `pom.xml` : ajoute des tests pour le code que tu as écrit. Après `mvn verify`, le détail est dans `target/site/jacoco/index.html`.",
    );
  }

  if (/Could not resolve dependencies|Could not find artifact|Non-resolvable/.test(journal)) {
    conseils.push("Une dépendance est introuvable : vérifie son nom et sa version dans `pom.xml`.");
  }
  if (!conseils.length) {
    conseils.push("Lis la fin du journal ci-dessous : la première ligne `[ERROR]` donne en général la cause.");
  }

  // Résumé : le premier « Failed to execute goal » nomme le plugin en échec.
  const but = journal.match(/^\[ERROR\] Failed to execute goal (\S+) \([^)]*\) on project [^:]+: (.+)$/m);
  const resume = but ? `Échec de ${code(nomDuBut(but[1]))} : ${code(abreger(but[2]))}` : undefined;
  return { resume, erreurs, conseils };
}

function nomDuBut(but) {
  // org.apache.maven.plugins:maven-compiler-plugin:3.14.0:compile → maven-compiler-plugin:compile
  const parties = but.split(":");
  return parties.length >= 4 ? `${parties[1]}:${parties[parties.length - 1]}` : but;
}

function lireRapportsDeTests() {
  const echecs = [];
  let total = 0;
  for (const dossier of ["target/surefire-reports", "target/failsafe-reports"]) {
    if (!existsSync(dossier)) continue;
    for (const nom of readdirSync(dossier).filter((n) => /^TEST-.+\.xml$/.test(n))) {
      const xml = readFileSync(join(dossier, nom), "utf8");
      total += Number(xml.match(/<testsuite\b[^>]*?\btests="(\d+)"/)?.[1] ?? 0);
      for (const cas of xml.matchAll(/<testcase\b([^>]*?)(?:\/>|>([\s\S]*?)<\/testcase>)/g)) {
        const probleme = (cas[2] ?? "").match(/<(failure|error)\b([^>]*?)(?:\/>|>([\s\S]*?)<\/\1>)/);
        if (probleme) {
          const trace = decoder(retirerCdata(probleme[3] ?? ""));
          echecs.push(decrireEchec(lireAttributs(cas[1]), lireAttributs(probleme[2]), trace));
        }
      }
    }
  }
  return { total, echecs };
}

function decrireEchec(cas, probleme, trace) {
  const classe = (cas.classname ?? "").split("$")[0];
  const fichier = `src/test/java/${classe.replaceAll(".", "/")}.java`;
  // La ligne du test : le premier cadre de la pile qui appartient à la classe de test.
  const cadre = trace.match(
    new RegExp(`at ${classe.replace(/[.$]/g, "\\$&")}(?:\\$[\\w$]+)*\\.[\\w$<>]+\\([\\w$]+\\.java:(\\d+)\\)`),
  );
  // La cause racine : le dernier « Caused by: » de la pile, s'il y en a.
  const causes = [...trace.matchAll(/^Caused by: (.+)$/gm)];
  const cause = causes.length ? causes[causes.length - 1][1] : "";
  let message = probleme.message || trace.split("\n")[0] || probleme.type || "échec";
  if (cause && !message.includes(cause)) message += ` (cause : ${cause})`;
  return {
    fichier: existsSync(fichier) ? fichier : undefined,
    ligne: cadre ? Number(cadre[1]) : undefined,
    titre: `Test en échec : ${classe.split(".").pop()}.${cas.name ?? "?"}`,
    message,
  };
}

function lireAttributs(texte) {
  return Object.fromEntries([...texte.matchAll(/([\w:.-]+)="([^"]*)"/g)].map((m) => [m[1], decoder(m[2])]));
}

function retirerCdata(texte) {
  return texte.replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1");
}

function decoder(texte) {
  return texte
    .replace(/&#x([0-9a-f]+);/gi, (_, hexa) => String.fromCodePoint(parseInt(hexa, 16)))
    .replace(/&#(\d+);/g, (_, decimal) => String.fromCodePoint(Number(decimal)))
    .replaceAll("&lt;", "<")
    .replaceAll("&gt;", ">")
    .replaceAll("&quot;", '"')
    .replaceAll("&apos;", "'")
    .replaceAll("&amp;", "&");
}

function analyserNpm(journal) {
  const lignes = journal
    .split("\n")
    .filter((ligne) => /^npm (ERR!|error)/.test(ligne))
    .map((ligne) => ligne.replace(/^npm (ERR!|error)\s?/, ""))
    .filter((ligne) => ligne.trim());
  const desynchronise = /in sync|lock ?file|package-lock\.json/i.test(lignes.join("\n"));
  return {
    erreurs: desynchronise
      ? [{ fichier: "package-lock.json", titre: "npm ci", message: "package-lock.json ne correspond plus à package.json" }]
      : [],
    extrait: lignes.slice(0, 15),
    conseils: [
      desynchronise
        ? "`package-lock.json` ne correspond plus à `package.json` : lance `npm install` sur ton poste, puis commite les deux fichiers ensemble."
        : "Lis les lignes « npm error » ci-dessus, puis relance `npm ci` sur ton poste.",
    ],
  };
}

function analyserEslint(journal) {
  // Format « stylish » : le chemin du fichier seul sur sa ligne, puis « 12:5  error  message  règle ».
  const erreurs = [];
  let fichier;
  for (const ligne of journal.split("\n")) {
    if (/^(\/|[A-Za-z]:[\\/])/.test(ligne)) {
      fichier = relatif(ligne);
      continue;
    }
    const m = ligne.match(/^\s+(\d+):(\d+)\s+error\s+(.+?)(?:\s{2,}(\S+))?\s*$/);
    if (m && fichier) {
      erreurs.push({
        fichier,
        ligne: Number(m[1]),
        colonne: Number(m[2]),
        titre: "ESLint",
        message: m[4] ? `${m[3]} (${m[4]})` : m[3],
      });
    }
  }
  return {
    erreurs,
    conseils: [
      "Lance `npm run lint` sur ton poste. Beaucoup d'erreurs se corrigent seules avec `npx eslint --fix <fichier>` ; pour les autres, la règle citée entre parenthèses dit ce qui est attendu.",
    ],
  };
}

function analyserTypes(journal) {
  const erreurs = [];
  for (const ligne of journal.split("\n")) {
    const m =
      ligne.match(/^(\S.*?)\((\d+),(\d+)\): error (TS\d+): (.+)$/) ??
      ligne.match(/^(\S.*?):(\d+):(\d+) - error (TS\d+): (.+)$/);
    if (m) {
      erreurs.push({
        fichier: relatif(m[1]),
        ligne: Number(m[2]),
        colonne: Number(m[3]),
        titre: `TypeScript ${m[4]}`,
        message: m[5],
      });
    }
  }
  return {
    erreurs,
    conseils: ["Lance `npm run typecheck` sur ton poste et corrige les types signalés ; l'éditeur les souligne aussi."],
  };
}

function analyserBuild(journal) {
  // Next.js : « ./app/page.tsx:12:5 » seul sur sa ligne, puis le message (« Type error: … »,
  // « Module not found: … »). Les erreurs de types au format de tsc sont reprises aussi.
  const erreurs = analyserTypes(journal).erreurs;
  const lignes = journal.split("\n");
  lignes.forEach((ligne, i) => {
    const m = ligne.match(/^\.\/(.+?):(\d+):(\d+)$/);
    if (!m) return;
    const message = lignes.slice(i + 1, i + 4).find((suite) => suite.trim()) ?? "erreur de construction";
    erreurs.push({
      fichier: relatif(m[1]),
      ligne: Number(m[2]),
      colonne: Number(m[3]),
      titre: "Next.js",
      message: message.trim(),
    });
  });
  return {
    erreurs,
    conseils: [
      "Lance `npm run build` sur ton poste : la construction échoue aussi sur une erreur de types ou un import introuvable.",
    ],
  };
}

// ---------- 3. Envoyer ----------

function rediger(etapes, analyses, enEchec, contexte) {
  const lignes = [
    `## ${enEchec ? "❌ CI en échec" : "✅ CI réussie"} : ${code(contexte.branche)}`,
    "",
    [
      `Commit [${code(contexte.court)}](${contexte.lienCommit})${contexte.message ? ` ${code(contexte.message)}` : ""}`,
      ACTEUR ? `, poussé par @${ACTEUR}` : "",
      contexte.pr ? `, pull request [#${contexte.pr.numero}](${contexte.pr.lien})` : "",
      `. [Ouvrir l'exécution](${contexte.lienExecution}).`,
    ].join(""),
    "",
    "| Étape | Résultat |",
    "| --- | --- |",
    ...etapes.map((etape) => `| ${etape.nom} | ${RESULTATS[etape.resultat] ?? etape.resultat} |`),
    "",
  ];
  if (enEchec && !analyses.length) {
    lignes.push("Une étape sans identifiant a échoué : ouvre l'exécution pour voir laquelle.", "");
  }
  for (const analyse of analyses) lignes.push(...section(analyse, contexte));
  return lignes.join("\n");
}

function section(analyse, contexte) {
  const lignes = [`### ❌ ${analyse.nom}`, ""];
  if (analyse.resume) lignes.push(analyse.resume, "");
  if (analyse.erreurs.length) {
    const nombre = analyse.erreurs.length;
    lignes.push(`**Ce qui ne va pas** (${nombre} erreur${nombre > 1 ? "s" : ""})`, "");
    for (const erreur of analyse.erreurs.slice(0, MAX_ERREURS)) lignes.push(`- ${decrire(erreur, contexte)}`);
    if (nombre > MAX_ERREURS) lignes.push(`- … et ${nombre - MAX_ERREURS} de plus, dans le journal de l'étape.`);
    lignes.push("");
  }
  if (analyse.extrait?.length) lignes.push("```text", ...analyse.extrait, "```", "");
  lignes.push("**Ce qu'il faut faire**", "", ...analyse.conseils.map((conseil) => `- ${conseil}`), "");
  // La fin du journal, sauf quand l'extrait ci-dessus en reprend déjà l'essentiel.
  if (analyse.fin && !analyse.extrait?.length) {
    lignes.push("<details><summary>Fin du journal de l'étape</summary>", "", "```text", analyse.fin, "```", "", "</details>", "");
  }
  return lignes;
}

function decrire(erreur, contexte) {
  const endroit = erreur.fichier
    ? `[${code(erreur.ligne ? `${erreur.fichier}:${erreur.ligne}` : erreur.fichier)}](${lienFichier(erreur, contexte)})`
    : "";
  return [endroit, `**${sansMention(erreur.titre)}**`, code(abreger(erreur.message))].filter(Boolean).join(" — ");
}

function lienFichier(erreur, contexte) {
  const chemin = erreur.fichier.split("/").map(encodeURIComponent).join("/");
  return `${SERVEUR}/${DEPOT}/blob/${contexte.sha}/${chemin}${erreur.ligne ? `#L${erreur.ligne}` : ""}`;
}

// Annotations : chaque erreur située dans un fichier s'affiche sur sa ligne, dans la pull request.
// Seule l'exécution du push annote : celle de la pull request porte sur le même commit et
// doublerait chaque annotation.
function annoter(analyses) {
  const erreurs = analyses.flatMap((analyse) => analyse.erreurs).filter((erreur) => erreur.fichier);
  erreurs.sort((a, b) => Number(Boolean(b.ligne)) - Number(Boolean(a.ligne)));
  for (const erreur of erreurs.slice(0, MAX_ANNOTATIONS)) {
    const proprietes = [`file=${propriete(erreur.fichier)}`];
    if (erreur.ligne) proprietes.push(`line=${erreur.ligne}`);
    if (erreur.colonne) proprietes.push(`col=${erreur.colonne}`);
    proprietes.push(`title=${propriete(erreur.titre)}`);
    console.log(`::error ${proprietes.join(",")}::${donnee(abreger(erreur.message, 1000))}`);
  }
}

async function tenirIssue(enEchec, rapport, contexte) {
  if (EVENEMENT !== "push" || !(env.GITHUB_REF ?? "refs/heads/").startsWith("refs/heads/")) {
    console.log("Issue non touchée : seul un push sur une branche ouvre, commente ou ferme l'issue « CI en échec ».");
    return;
  }
  const titre = `CI en échec : ${contexte.branche}`;
  const issue = await trouverIssue(titre);

  if (enEchec && issue) {
    await appeler("POST", `/issues/${issue.number}/comments`, {
      body: limiter(`Nouvel échec après le push de ${ACTEUR ? `@${ACTEUR}` : "?"}.\n\n${rapport}`),
    });
    if (assignable(ACTEUR) && !issue.assignees?.some((personne) => personne.login === ACTEUR)) {
      await appeler("POST", `/issues/${issue.number}/assignees`, { assignees: [ACTEUR] }).catch((erreur) =>
        avertir(`${ACTEUR} n'a pas pu être assigné à l'issue #${issue.number} : ${erreur.message}`),
      );
    }
    console.log(`Issue #${issue.number} commentée.`);
  } else if (enEchec) {
    const creee = await creerIssue(titre, corpsIssue(rapport, contexte));
    console.log(`Issue #${creee?.number} créée.`);
  } else if (issue) {
    await appeler("POST", `/issues/${issue.number}/comments`, {
      body: `✅ La CI repasse au vert sur ${code(contexte.branche)} avec le commit [${code(contexte.court)}](${contexte.lienCommit}) ([exécution](${contexte.lienExecution})). Issue fermée automatiquement.`,
    });
    await appeler("PATCH", `/issues/${issue.number}`, { state: "closed", state_reason: "completed" });
    console.log(`Issue #${issue.number} fermée.`);
  }
}

function corpsIssue(rapport, contexte) {
  const destinataires = [ACTEUR, MENTION].filter((login, i, liste) => assignable(login) && liste.indexOf(login) === i);
  const appel = destinataires.length ? `${destinataires.map((login) => `@${login}`).join(" et ")}, l` : "L";
  return limiter(
    [
      `${appel}a CI a échoué sur la branche ${code(contexte.branche)}. Le rapport ci-dessous dit quelle étape a échoué, où, et quoi faire.`,
      "",
      rapport,
      "---",
      `Cette issue est tenue par la CI : chaque nouvel échec sur ${code(contexte.branche)} y ajoute un commentaire, et elle se ferme d'elle-même quand la branche repasse au vert.`,
    ].join("\n"),
  );
}

async function trouverIssue(titre) {
  if (SIMULATION) {
    return env.SIMULATION_ISSUE ? { number: Number(env.SIMULATION_ISSUE), assignees: [] } : undefined;
  }
  for (let page = 1; page <= 10; page++) {
    const issues = await appeler("GET", `/issues?state=open&per_page=100&page=${page}`);
    const trouvee = issues.find((issue) => !issue.pull_request && issue.title === titre);
    if (trouvee || issues.length < 100) return trouvee;
  }
  return undefined;
}

async function creerIssue(titre, corps) {
  if (assignable(ACTEUR)) {
    try {
      return await appeler("POST", "/issues", { title: titre, body: corps, assignees: [ACTEUR] });
    } catch (erreur) {
      avertir(`L'issue est créée sans assignation à ${ACTEUR} : ${erreur.message}`);
    }
  }
  return appeler("POST", "/issues", { title: titre, body: corps });
}

async function appeler(methode, chemin, corps) {
  if (SIMULATION) {
    const apercu = corps ? `\n${JSON.stringify(corps, null, 2).slice(0, 2000)}` : "";
    console.log(`[simulation] ${methode} /repos/${DEPOT}${chemin}${apercu}`);
    return { number: 0 };
  }
  if (!env.GITHUB_TOKEN) throw new Error("GITHUB_TOKEN absent : l'issue ne peut pas être tenue à jour.");
  const reponse = await fetch(`${API}/repos/${DEPOT}${chemin}`, {
    method: methode,
    headers: {
      Accept: "application/vnd.github+json",
      Authorization: `Bearer ${env.GITHUB_TOKEN}`,
      "Content-Type": "application/json",
      "User-Agent": "rapport-ci",
      "X-GitHub-Api-Version": "2022-11-28",
    },
    body: corps ? JSON.stringify(corps) : undefined,
  });
  if (!reponse.ok) {
    throw new Error(`${methode} ${chemin} : HTTP ${reponse.status} ${(await reponse.text()).slice(0, 300)}`);
  }
  return reponse.status === 204 ? {} : reponse.json();
}

// ---------- Outils ----------

function commandeDe(id) {
  // La commande d'une étape, lue dans ci.yml, pour la relancer telle quelle sur un poste.
  const fichier = ".github/workflows/ci.yml";
  if (!existsSync(fichier)) return undefined;
  const lignes = readFileSync(fichier, "utf8").split(/\r?\n/);
  const debut = lignes.findIndex((ligne) => ligne.trim() === `id: ${id}`);
  for (let i = debut + 1; debut >= 0 && i < lignes.length && !/^\s*- /.test(lignes[i]); i++) {
    const m = lignes[i].match(/^\s*run: (.+)$/);
    if (m) return m[1].replace(/\s*2>&1 \| tee .*$/, "").trim();
  }
  return undefined;
}

function relatif(chemin) {
  // Maven sous Windows écrit « /C:/… » : la barre devant la lettre du lecteur est retirée.
  const normal = chemin.trim().replaceAll("\\", "/").replace(/^\.\//, "").replace(/^\/([A-Za-z]:\/)/, "$1");
  return normal.toLowerCase().startsWith(`${ESPACE.toLowerCase()}/`) ? normal.slice(ESPACE.length + 1) : normal;
}

function abreger(texte, max = 300) {
  const propre = String(texte).replace(/\s+/g, " ").trim();
  return propre.length > max ? `${propre.slice(0, max - 1)}…` : propre;
}

function limiter(texte) {
  return texte.length > MAX_CORPS
    ? `${texte.slice(0, MAX_CORPS)}\n\n… rapport tronqué : la suite est sur la page de l'exécution.`
    : texte;
}

// Texte de journal mis en code : GitHub n'y cherche ni mise en forme ni mention.
function code(texte) {
  const propre = String(texte).replaceAll("`", "'").replace(/\s*\n\s*/g, " ").trim();
  return propre ? `\`${propre}\`` : "";
}

// Hors du code, un « @nom » venu d'un journal ne doit mentionner personne.
function sansMention(texte) {
  return String(texte).replace(/@(?=[\w-])/g, "@\u2060");
}

function assignable(login) {
  return Boolean(login) && !login.endsWith("[bot]");
}

function donnee(texte) {
  return String(texte).replaceAll("%", "%25").replaceAll("\r", "%0D").replaceAll("\n", "%0A");
}

function propriete(texte) {
  return donnee(texte).replaceAll(":", "%3A").replaceAll(",", "%2C");
}

function avertir(message) {
  console.log(`::warning title=Rapport CI::${donnee(message)}`);
}

async function principal() {
  const etapes = lireEtapes();
  const statut = env.STATUT_JOB || (etapes.some((etape) => etape.resultat === "failure") ? "failure" : "success");
  if (statut === "cancelled") {
    console.log("Exécution annulée : pas de rapport.");
    return;
  }
  const enEchec = statut !== "success";
  const analyses = etapes.filter((etape) => etape.resultat === "failure").map(analyser);
  const contexte = lireContexte();
  const rapport = rediger(etapes, analyses, enEchec, contexte);

  if (env.GITHUB_STEP_SUMMARY) appendFileSync(env.GITHUB_STEP_SUMMARY, `${rapport}\n`);
  else console.log(rapport);
  if (enEchec && EVENEMENT === "push") annoter(analyses);
  await tenirIssue(enEchec, rapport, contexte);
}

principal().catch((erreur) => avertir(`Le rapport CI n'a pas pu aller jusqu'au bout : ${erreur.message}`));
