package com.yowyob.smartexpense.adapter.in.web;

import com.yowyob.smartexpense.adapter.in.web.securite.JetonIncompletException;
import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.Errors;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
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

    /** Annotations qui peuvent donner à un paramètre un autre nom que celui du code. */
    private static final List<Class<? extends Annotation>> ANNOTATIONS_DE_NOM =
            List.of(RequestParam.class, PathVariable.class, RequestHeader.class);

    /** Corps d'erreur commun : même forme quel que soit le cas, pour des clients prévisibles. */
    private static Map<String, Object> body(HttpStatus status, String message, Map<String, String> details) {
        return ReponseErreur.corps(status, message, details);
    }

    /**
     * Champs invalides d'un {@code @Valid @RequestBody} : 400, avec dans {@code details} chaque champ
     * fautif et son message.
     *
     * <p>En WebFlux, cette erreur est une {@link WebExchangeBindException}, et non la
     * {@code MethodArgumentNotValidException} de Spring MVC. Elle hérite de
     * {@link ServerWebInputException} : sans ce gestionnaire, elle tombait dans {@link #handleInput},
     * qui répondait « Validation failure » sans dire quel champ était en cause.
     */
    @ExceptionHandler(WebExchangeBindException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleValidation(WebExchangeBindException exception) {
        ChampsInvalides champs = new ChampsInvalides();
        champs.ajouter(exception);
        return champs.reponse();
    }

    /**
     * Contraintes posées sur un paramètre du contrôleur, par exemple
     * {@code @RequestParam @Max(100) int taille} : Spring les vérifie par la validation de méthode, qui
     * rapporte alors aussi les champs du {@code @Valid @RequestBody} de la même méthode. Même réponse
     * que {@link #handleValidation}. Cette erreur hérite de {@link ResponseStatusException} : sans ce
     * gestionnaire, elle tombait dans {@link #handleStatus}, sans le détail.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleMethodValidation(
            HandlerMethodValidationException exception) {
        ChampsInvalides champs = new ChampsInvalides();
        for (ParameterValidationResult resultat : exception.getParameterValidationResults()) {
            if (resultat instanceof ParameterErrors erreurs) {
                champs.ajouter(erreurs);
            } else {
                String nom = nomVuParLeClient(resultat.getMethodParameter());
                resultat.getResolvableErrors().forEach(erreur -> champs.champ(nom, erreur));
            }
        }
        exception.getCrossParameterValidationResults().forEach(champs::globale);
        return champs.reponse();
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

    /**
     * Nom du paramètre tel que le client l'écrit : celui de l'annotation, par exemple
     * {@code @RequestParam("t")}, sinon celui du code.
     */
    private static String nomVuParLeClient(MethodParameter parametre) {
        MergedAnnotations annotations = MergedAnnotations.from(parametre.getParameterAnnotations());
        for (Class<? extends Annotation> type : ANNOTATIONS_DE_NOM) {
            MergedAnnotation<? extends Annotation> annotation = annotations.get(type);
            if (annotation.isPresent() && !annotation.getString("name").isEmpty()) {
                return annotation.getString("name");
            }
        }
        String nom = parametre.getParameterName();
        return nom != null ? nom : "argument" + parametre.getParameterIndex();
    }

    /**
     * Ce qu'une requête refusée par la validation a de faux : un message par champ, et les erreurs
     * qui portent sur toute la requête (contrainte sur la classe, ou sur plusieurs paramètres).
     */
    private static final class ChampsInvalides {

        private final Map<String, String> champs = new LinkedHashMap<>();
        private final List<String> globales = new ArrayList<>();

        void ajouter(Errors erreurs) {
            erreurs.getFieldErrors().forEach(erreur -> champ(erreur.getField(), erreur));
            erreurs.getGlobalErrors().forEach(this::globale);
        }

        /** Le premier message d'un champ suffit au client pour le corriger. */
        void champ(String nom, MessageSourceResolvable erreur) {
            champs.putIfAbsent(nom, message(erreur));
        }

        void globale(MessageSourceResolvable erreur) {
            globales.add(message(erreur));
        }

        /** Une erreur sur toute la requête dit mieux ce qui ne va pas que le message général. */
        Mono<ResponseEntity<Map<String, Object>>> reponse() {
            String message = globales.isEmpty() ? "La requête est invalide." : String.join(" ", globales);
            return Mono.just(ResponseEntity.badRequest()
                    .body(body(HttpStatus.BAD_REQUEST, message, champs)));
        }

        private static String message(MessageSourceResolvable erreur) {
            return Objects.requireNonNullElse(erreur.getDefaultMessage(), "Valeur invalide.");
        }
    }
}
