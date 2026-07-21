package mg.kyc.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.JWTClaimsSet;
import mg.kyc.backend.dto.VerificationResponse;
import mg.kyc.backend.model.Citoyen;
import mg.kyc.backend.repository.CitoyenRepository;
import mg.kyc.backend.repository.IssuerKeyStore;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.util.Date;
import java.util.Map;
import java.util.Optional;

/**
 * Vérification hors-ligne d'un credential (JWT signé ES256), portage direct
 * de verifier_offline_final.py : plus aucun appel réseau à walt.id n'est
 * nécessaire, seule la clé publique de l'émetteur (mise en cache lors de
 * l'onboarding, cf. WaltIdClient) est utilisée.
 *
 * Étapes, identiques au script Python :
 *   1. parser le JWT (header / payload / signature)
 *   2. retrouver la clé publique de l'émetteur (payload "iss") dans le cache local
 *   3. vérifier la signature ES256 (Nimbus JOSE = équivalent openssl dgst -verify)
 *   4. vérifier la date d'expiration ("exp")
 *   5. vérifier que le credential n'est pas dans la liste de révocation
 *   6. renvoyer le credentialSubject si tout est valide
 */
@Service
public class VerificationService {

    private final IssuerKeyStore issuerKeyStore;
    private final CitoyenRepository citoyenRepository;
    private final ObjectMapper mapper = new ObjectMapper();

    public VerificationService(IssuerKeyStore issuerKeyStore, CitoyenRepository citoyenRepository) {
        this.issuerKeyStore = issuerKeyStore;
        this.citoyenRepository = citoyenRepository;
    }

    public VerificationResponse verifier(String jwtToken) {
        if (jwtToken == null || jwtToken.isBlank()) {
            return VerificationResponse.echec("Aucun jeton JWT ni fichier fourni");
        }

        SignedJWT jwt;
        try {
            jwt = SignedJWT.parse(jwtToken.trim());
        } catch (ParseException e) {
            return VerificationResponse.echec("Jeton JWT illisible / mal formé");
        }

        String issuerDid;
        JsonNode payload;
        try {
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            payload = mapper.valueToTree(claims.toJSONObject());
            issuerDid = claims.getIssuer();
            if (issuerDid == null) throw new IllegalArgumentException("missing iss");
        } catch (Exception e) {
            return VerificationResponse.echec("Payload JWT invalide (champ 'iss' manquant)");
        }

        Map<String, String> clesConnues = issuerKeyStore.tout();
        String jwkJson = clesConnues.get(issuerDid);
        if (jwkJson == null) {
            return VerificationResponse.echec("Clé publique inconnue pour l'émetteur " + issuerDid);
        }

        // 1. Vérification cryptographique de la signature ES256
        try {
            ECKey ecKey = ECKey.parse(jwkJson).toPublicJWK();
            JWSVerifier verifier = new ECDSAVerifier(ecKey);
            if (!jwt.verify(verifier)) {
                return VerificationResponse.echec("Signature cryptographique INVALIDE");
            }
        } catch (Exception e) {
            return VerificationResponse.echec("Impossible de vérifier la signature : " + e.getMessage());
        }

        // 2. Expiration
        if (payload.has("exp")) {
            long expEpoch = payload.get("exp").asLong();
            if (new Date(expEpoch * 1000).before(new Date())) {
                return VerificationResponse.echec("Credential expiré le " + new Date(expEpoch * 1000));
            }
        }

        // 3. Révocation (basée sur le registre local, alimenté par RevocationService)
        String credentialId = payload.has("jti") ? payload.get("jti").asText()
                : payload.path("vc").path("id").asText(null);

        Optional<Citoyen> citoyen = citoyenRepository.tous().stream()
                .filter(c -> credentialId != null && credentialId.equals(c.getCredentialId()))
                .findFirst();
        if (citoyen.isPresent() && citoyen.get().getStatut() == Citoyen.StatutCitoyen.REVOQUE) {
            return VerificationResponse.echec(
                    "Credential RÉVOQUÉ (le " + citoyen.get().getDateRevocation() + ")");
        }

        // 4. Extraction du sujet
        JsonNode vc = payload.path("vc");
        JsonNode sujetNode = vc.has("credentialSubject") ? vc.get("credentialSubject") : payload.path("credentialSubject");

        VerificationResponse.Sujet sujet = new VerificationResponse.Sujet();
        sujet.firstName = texte(sujetNode, "firstName", "prenom");
        sujet.lastName = texte(sujetNode, "lastName", "nom");
        sujet.birthDate = texte(sujetNode, "birthDate", "dateNaissance");
        sujet.city = texte(sujetNode, "city", "lieuNaissance");
        sujet.cin = texte(sujetNode, "cin", "nin");
        sujet.niu = texte(sujetNode, "niu");

        return VerificationResponse.ok(sujet, credentialId);
    }

    private String texte(JsonNode node, String... clesPossibles) {
        for (String cle : clesPossibles) {
            if (node.has(cle) && !node.get(cle).isNull()) {
                return node.get(cle).asText();
            }
        }
        return null;
    }
}
