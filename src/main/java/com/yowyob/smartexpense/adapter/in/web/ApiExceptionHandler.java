package com.yowyob.smartexpense.adapter.in.web;

import com.yowyob.smartexpense.adapter.in.web.securite.JetonIncompletException;
import com.yowyob.smartexpense.application.erreur.IntrouvableException;
import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.domain.model.ConflitException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;

/**
 * Réponses d'erreur normalisées pour toute l'API.
 *
 * Sans ce gestionnaire, une erreur de validation ou une exception inattendue remonte au client sous
 * une forme brute (trace, message interne). Deux règles :
 *   - une erreur ATTENDUE (validation, argument invalide) est traduite en 400 avec le détail utile ;
 *   - une erreur INATTENDUE est journalisée côté serveur mais renvoyée sans détail interne, pour ne
 *     pas exposer la structure de l'application.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** Corps d'erreur commun : même forme quel que soit le cas, pour des clients prévisibles. */
    private static Map<String, Object> body(HttpStatus status, String message, Map<String, String> details) {
        return ReponseErreur.corps(status, message, details);
    }

    /** Validation d'un @RequestBody : on renvoie les champs fautifs, pas une trace. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return Mono.just(ResponseEntity.badRequest()
                .body(body(HttpStatus.BAD_REQUEST, "La requête est invalide.", fields)));
    }

    /** Corps illisible, en-tête manquant ou type de paramètre incorrect. */
    @ExceptionHandler(ServerWebInputException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleInput(ServerWebInputException exception) {
        return Mono.just(ResponseEntity.badRequest()
                .body(body(HttpStatus.BAD_REQUEST, exception.getReason() == null
                        ? "Requête invalide." : exception.getReason(), null)));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleIllegalArgument(IllegalArgumentException exception) {
        return Mono.just(ResponseEntity.badRequest()
                .body(body(HttpStatus.BAD_REQUEST, exception.getMessage(), null)));
    }

    /** Jeton authentique mais sans organisation de travail : 403, avec les champs en cause. */
    @ExceptionHandler(JetonIncompletException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleJetonIncomplet(JetonIncompletException exception) {
        return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(body(HttpStatus.FORBIDDEN, exception.getMessage(), exception.details())));
    }

    /** Permission absente du jeton (matrice des permissions) : 403, avec la permission requise. */
    @ExceptionHandler(AccesRefuseException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleAccesRefuse(AccesRefuseException exception) {
        return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(body(HttpStatus.FORBIDDEN, exception.getMessage(),
                        Map.of("permission", exception.permission().code()))));
    }

    @ExceptionHandler(IntrouvableException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleIntrouvable(IntrouvableException exception) {
        return Mono.just(ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(body(HttpStatus.NOT_FOUND, exception.getMessage(), null)));
    }

    @ExceptionHandler(ConflitException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleConflit(ConflitException exception) {
        return Mono.just(ResponseEntity.status(HttpStatus.CONFLICT)
                .body(body(HttpStatus.CONFLICT, exception.getMessage(), null)));
    }

    /** Deux personnes ont modifié le même objet en même temps : la seconde doit relire avant d'agir. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleModificationConcurrente(
            OptimisticLockingFailureException exception) {
        return Mono.just(ResponseEntity.status(HttpStatus.CONFLICT)
                .body(body(HttpStatus.CONFLICT,
                        "Cet élément vient d'être modifié. Actualisez, puis réessayez.", null)));
    }

    /**
     * Statut choisi par le code, par exemple 404 pour un objet d'une autre organisation : il est
     * gardé, au lieu de tomber dans le 500 du filet de sécurité.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleStatus(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value()) == null
                ? HttpStatus.INTERNAL_SERVER_ERROR
                : HttpStatus.valueOf(exception.getStatusCode().value());
        String message = exception.getReason() == null ? status.getReasonPhrase() : exception.getReason();
        return Mono.just(ResponseEntity.status(status)
                .headers(exception.getHeaders())
                .body(body(status, message, null)));
    }

    /**
     * Erreur d'un appel au Kernel. Le statut du Kernel reste dans le journal, avec la corrélation ;
     * le client reçoit {@link #statutPourLeClient(int)}. Un 401 du Kernel ne lui parvient jamais
     * tel quel : il le prendrait pour la fin de sa propre session.
     */
    @ExceptionHandler(KernelApiException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleKernel(KernelApiException exception,
            ServerWebExchange exchange) {
        HttpStatus status = statutPourLeClient(exception.status());
        LOGGER.warn("Appel Kernel en échec ({}, corrélation {}) : {}", exception.status(),
                CorrelationIdFilter.depuis(exchange), exception.getMessage());
        return Mono.just(ResponseEntity.status(status)
                .body(body(status, messageKernel(status), null)));
    }

    /**
     * Ce que voit le client d'un statut du Kernel : 403 et 404 gardés, 429 et 503 en 503, 504
     * gardé, tout le reste en 502 (401 : clé, application ou jeton refusés ; 400 : requête mal
     * formée par SmartExpense ; 5xx : panne du Kernel).
     */
    static HttpStatus statutPourLeClient(int statutKernel) {
        return switch (statutKernel) {
            case 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 429, 503 -> HttpStatus.SERVICE_UNAVAILABLE;
            case 504 -> HttpStatus.GATEWAY_TIMEOUT;
            default -> HttpStatus.BAD_GATEWAY;
        };
    }

    private static String messageKernel(HttpStatus status) {
        return switch (status) {
            case FORBIDDEN -> "Le Kernel refuse cette action pour ce compte.";
            case NOT_FOUND -> "Objet introuvable dans le Kernel.";
            case SERVICE_UNAVAILABLE ->
                    "Le Kernel est momentanément indisponible : réessayer dans un instant.";
            case GATEWAY_TIMEOUT -> "Le Kernel n'a pas répondu à temps : réessayer dans un instant.";
            default -> "Le Kernel a renvoyé une réponse inattendue.";
        };
    }

    /** Filet de sécurité : journalisé en détail, renvoyé sans détail. */
    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleUnexpected(Exception exception,
            ServerWebExchange exchange) {
        LOGGER.error("Erreur inattendue (corrélation {})", CorrelationIdFilter.depuis(exchange), exception);
        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(body(HttpStatus.INTERNAL_SERVER_ERROR, "Une erreur interne est survenue.", null)));
    }
}
