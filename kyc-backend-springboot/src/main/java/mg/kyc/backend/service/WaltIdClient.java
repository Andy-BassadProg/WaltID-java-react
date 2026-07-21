package mg.kyc.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import mg.kyc.backend.config.WaltIdProperties;
import mg.kyc.backend.exception.WaltIdIndisponibleException;
import mg.kyc.backend.repository.IssuerKeyStore;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Portage Java du pipeline Python (kyc_pipeline.py + onboard_issuer_permanent.py).
 *
 * Orchestration walt.id :
 *   1. login/register sur wallet-api (session -> cookie)
 *   2. récupération wallet_id + did
 *   3. onboarding (une fois) de l'issuer sur issuer-api -> issuerKey + issuerDid
 *   4. émission d'un credential JWT (issuer-api /openid4vc/jwt/issue)
 *   5. réception du credential dans le wallet (wallet-api /exchange/useOfferRequest)
 *
 * L'état (cookie de session, issuer onboardé) est mis en cache en mémoire
 * pour ne refaire le login/onboarding qu'une seule fois, comme le fait le
 * script Python avec state/cookies.txt et state/issuer.json.
 */
@Service
public class WaltIdClient {

    private final WebClient walletClient;
    private final WebClient issuerClient;
    private final WaltIdProperties props;
    private final ObjectMapper mapper = new ObjectMapper();

    private final AtomicReference<String> sessionCookie = new AtomicReference<>();
    private final AtomicReference<String> walletId = new AtomicReference<>();
    private final AtomicReference<String> did = new AtomicReference<>();
    private final AtomicReference<JsonNode> issuerCache = new AtomicReference<>();

    private final IssuerKeyStore issuerKeyStore;

    public WaltIdClient(WaltIdProperties props, IssuerKeyStore issuerKeyStore) {
        this.props = props;
        this.issuerKeyStore = issuerKeyStore;
        this.walletClient = WebClient.builder()
                .baseUrl(props.getWalletBaseUrl())
                .build();
        this.issuerClient = WebClient.builder()
                .baseUrl(props.getIssuerBaseUrl())
                .build();
    }

    /** Vérifie qu'un service walt.id répond, pour le tableau de bord. */
    public boolean ping(String baseUrl) {
        try {
            WebClient.create(baseUrl).get()
                    .exchangeToMono(r -> Mono.just(r.statusCode().is2xxSuccessful() || r.statusCode().is4xxClientError()))
                    .timeout(Duration.ofSeconds(2))
                    .block();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private synchronized void ensureLogin() {
        if (sessionCookie.get() != null && walletId.get() != null && did.get() != null) {
            return;
        }
        try {
            // 1. Compte démo (tolérant s'il existe déjà)
            walletClient.post().uri("/wallet-api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of(
                            "type", "email", "name", "demo",
                            "email", props.getWalletEmail(), "password", props.getWalletPassword()))
                    .exchangeToMono(r -> Mono.just(true))
                    .block();

            // 2. Login -> cookie de session
            var response = walletClient.post().uri("/wallet-api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("type", "email", "email", props.getWalletEmail(), "password", props.getWalletPassword()))
                    .exchangeToMono(r -> Mono.zip(Mono.just(r.cookies()), r.bodyToMono(JsonNode.class)))
                    .block();

            String cookie = response.getT1().values().stream()
                    .flatMap(List::stream)
                    .findFirst()
                    .map(ResponseCookie::toString)
                    .orElseThrow(() -> new WaltIdIndisponibleException("Login wallet-api : aucun cookie de session reçu", null));
            sessionCookie.set(cookie);

            // 3. wallet_id
            JsonNode wallets = walletClient.get().uri("/wallet-api/wallet/accounts/wallets")
                    .header("Cookie", cookie)
                    .retrieve().bodyToMono(JsonNode.class).block();
            walletId.set(wallets.get("wallets").get(0).get("id").asText());

            // 4. did
            JsonNode dids = walletClient.get().uri("/wallet-api/wallet/{id}/dids", walletId.get())
                    .header("Cookie", cookie)
                    .retrieve().bodyToMono(JsonNode.class).block();
            did.set(dids.get(0).get("did").asText());

        } catch (WaltIdIndisponibleException e) {
            throw e;
        } catch (Exception e) {
            throw new WaltIdIndisponibleException("Impossible de se connecter à wallet-api (" + props.getWalletBaseUrl() + ")", e);
        }
    }

    private synchronized JsonNode ensureIssuer() {
        if (issuerCache.get() != null) {
            return issuerCache.get();
        }
        try {
            ObjectNode body = mapper.createObjectNode();
            body.putObject("key").put("backend", "jwk").put("keyType", "secp256r1");
            body.putObject("did").put("method", "key");

            JsonNode issuer = issuerClient.post().uri("/onboard/issuer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve().bodyToMono(JsonNode.class).block();

            if (issuer == null || !issuer.has("issuerDid")) {
                throw new WaltIdIndisponibleException("Échec de l'onboarding de l'issuer (réponse invalide)", null);
            }
            issuerCache.set(issuer);

            // Cache local de la clé publique, pour permettre au VerificationService
            // de vérifier des credentials 100% hors-ligne par la suite.
            try {
                issuerKeyStore.enregistrer(issuer.get("issuerDid").asText(), issuer.get("issuerKey").toString());
            } catch (Exception ignored) {
                // La mise en cache n'est pas bloquante pour l'émission elle-même.
            }

            return issuer;
        } catch (WaltIdIndisponibleException e) {
            throw e;
        } catch (Exception e) {
            throw new WaltIdIndisponibleException("Impossible de contacter issuer-api (" + props.getIssuerBaseUrl() + ")", e);
        }
    }

    /**
     * Émet un credential vérifiable pour le sujet donné et le fait recevoir
     * dans le wallet. Retourne { credentialId, credentialJwt }.
     */
    public Map<String, String> emettreCredential(Map<String, Object> credentialSubject) {
        ensureLogin();
        JsonNode issuer = ensureIssuer();

        String credentialId = "urn:uuid:" + UUID.randomUUID();

        ObjectNode credentialData = mapper.createObjectNode();
        credentialData.putArray("@context").add("https://www.w3.org/2018/credentials/v1");
        credentialData.putArray("type").add("VerifiableCredential").add("IdentityCredential");
        credentialData.put("id", credentialId);
        credentialData.putObject("issuer").put("id", issuer.get("issuerDid").asText());
        credentialData.set("credentialSubject", mapper.valueToTree(credentialSubject));

        ObjectNode issuanceRequest = mapper.createObjectNode();
        issuanceRequest.set("issuerKey", issuer.get("issuerKey"));
        issuanceRequest.put("issuerDid", issuer.get("issuerDid").asText());
        issuanceRequest.put("credentialConfigurationId", props.getCredentialConfigurationId());
        issuanceRequest.set("credentialData", credentialData);
        ObjectNode mapping = issuanceRequest.putObject("mapping");
        mapping.put("id", "<uuid>");
        mapping.putObject("issuer").put("id", "<issuerDid>");

        try {
            String rawOffer = issuerClient.post().uri("/openid4vc/jwt/issue")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(issuanceRequest)
                    .retrieve().bodyToMono(String.class).block();

            if (rawOffer == null || !rawOffer.startsWith("openid-credential-offer://")) {
                throw new WaltIdIndisponibleException("Échec de l'émission du credential (réponse issuer-api inattendue)", null);
            }

            JsonNode recu = walletClient.post()
                    .uri(uriBuilder -> uriBuilder.path("/wallet-api/wallet/{walletId}/exchange/useOfferRequest")
                            .queryParam("did", did.get()).build(walletId.get()))
                    .header("Cookie", sessionCookie.get())
                    .contentType(MediaType.TEXT_PLAIN)
                    .bodyValue(rawOffer)
                    .retrieve().bodyToMono(JsonNode.class).block();

            if (recu == null || !recu.isArray() || recu.isEmpty()) {
                throw new WaltIdIndisponibleException("Échec de la réception du credential dans le wallet", null);
            }

            String realCredentialId = recu.get(0).get("id").asText();
            String jwt = recu.get(0).has("document") ? recu.get(0).get("document").asText() : null;

            return Map.of(
                    "credentialId", realCredentialId,
                    "credentialJwt", jwt == null ? "" : jwt);

        } catch (WaltIdIndisponibleException e) {
            throw e;
        } catch (Exception e) {
            throw new WaltIdIndisponibleException("Erreur lors de l'émission/réception du credential", e);
        }
    }
}
