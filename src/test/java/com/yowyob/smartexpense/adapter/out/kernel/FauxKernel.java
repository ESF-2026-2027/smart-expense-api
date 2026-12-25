package com.yowyob.smartexpense.adapter.out.kernel;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.yowyob.smartexpense.config.KernelClientProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Un Kernel local pour les tests : il note chaque requête et rend les réponses prévues avec
 * {@link #repondre}. Un chemin non prévu reçoit un 404.
 */
final class FauxKernel implements AutoCloseable {

  static final String CLIENT_ID = "smart-expense-essai";
  static final String CLE_API = "cle-d-essai";
  static final String TENANT_PAR_DEFAUT = "99999999-9999-9999-9999-999999999999";

  /** Une requête reçue ; les noms d'en-têtes ne tiennent pas compte de la casse. */
  record Requete(String methode, String chemin, Map<String, List<String>> entetes, byte[] corps) {

    String entete(String nom) {
      List<String> valeurs = valeurs(nom);
      return valeurs.isEmpty() ? null : valeurs.get(0);
    }

    List<String> valeurs(String nom) {
      return entetes.getOrDefault(nom, List.of());
    }

    String texte() {
      return new String(corps, StandardCharsets.UTF_8);
    }
  }

  private record Reponse(int statut, String json, Duration attente) {
  }

  private final HttpServer serveur;
  private final ExecutorService executeur = Executors.newVirtualThreadPerTaskExecutor();
  private final List<Requete> requetes = new CopyOnWriteArrayList<>();
  private final Map<String, Reponse> reponses = new ConcurrentHashMap<>();

  private FauxKernel() {
    try {
      serveur = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    } catch (IOException erreur) {
      throw new UncheckedIOException(erreur);
    }
    serveur.createContext("/", this::traiter);
    serveur.setExecutor(executeur);
    serveur.start();
  }

  static FauxKernel demarrer() {
    return new FauxKernel();
  }

  /** Prévoit la réponse à {@code methode chemin} ; {@code json} peut être {@code null}. */
  FauxKernel repondre(String methode, String chemin, int statut, String json) {
    reponses.put(methode + " " + chemin, new Reponse(statut, json, Duration.ZERO));
    return this;
  }

  /** Comme {@link #repondre}, mais après {@code attente}. */
  FauxKernel repondreApres(
      Duration attente, String methode, String chemin, int statut, String json) {
    reponses.put(methode + " " + chemin, new Reponse(statut, json, attente));
    return this;
  }

  String adresse() {
    return "http://127.0.0.1:" + serveur.getAddress().getPort();
  }

  /** Le client HTTP de l'application, réglé comme en vrai, mais vers ce faux Kernel. */
  WebClient client() {
    return KernelWebClientConfiguration.configurer(WebClient.builder(),
        new KernelClientProperties(adresse(), CLIENT_ID, CLE_API, TENANT_PAR_DEFAUT)).build();
  }

  /** {@link AppelKernel} vers ce faux Kernel, avec un délai court. */
  AppelKernel appel() {
    return new AppelKernel(client(), Duration.ofSeconds(5));
  }

  List<Requete> requetes() {
    return List.copyOf(requetes);
  }

  /** La requête reçue, en vérifiant qu'il n'y en a eu qu'une. */
  Requete seuleRequete() {
    assertThat(requetes).hasSize(1);
    return requetes.get(0);
  }

  private void traiter(HttpExchange echange) throws IOException {
    try {
      Map<String, List<String>> entetes = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
      echange.getRequestHeaders().forEach((nom, valeurs) -> entetes.put(nom, List.copyOf(valeurs)));
      String chemin = echange.getRequestURI().getRawPath();
      requetes.add(new Requete(echange.getRequestMethod(), chemin, entetes,
          echange.getRequestBody().readAllBytes()));
      Reponse reponse = reponses.getOrDefault(echange.getRequestMethod() + " " + chemin,
          new Reponse(404, "{\"success\":false,\"message\":\"inconnu du faux Kernel\"}",
              Duration.ZERO));
      if (!reponse.attente().isZero()) {
        Thread.sleep(reponse.attente().toMillis());
      }
      byte[] octets = reponse.json() == null
          ? new byte[0] : reponse.json().getBytes(StandardCharsets.UTF_8);
      echange.getResponseHeaders().set("Content-Type", "application/json");
      echange.sendResponseHeaders(reponse.statut(), octets.length == 0 ? -1 : octets.length);
      if (octets.length > 0) {
        echange.getResponseBody().write(octets);
      }
    } catch (InterruptedException erreur) {
      Thread.currentThread().interrupt();
    } finally {
      echange.close();
    }
  }

  @Override
  public void close() {
    serveur.stop(0);
    executeur.shutdownNow();
  }
}
