package mg.kyc.backend.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import mg.kyc.backend.config.StorageProperties;
import org.springframework.stereotype.Repository;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Cache local { issuerDid -> JWK publique }, équivalent de
 * state/issuer_public_keys.json dans le pipeline Python. Alimenté à chaque
 * onboarding d'issuer, lu par le VerificationService pour la vérification
 * 100% hors-ligne (aucun appel réseau à walt.id lors de la vérification).
 */
@Repository
public class IssuerKeyStore {

    private final ObjectMapper mapper = new ObjectMapper();
    private final File fichier;
    private final ReentrantLock lock = new ReentrantLock();

    public IssuerKeyStore(StorageProperties storageProperties) {
        File dir = new File(storageProperties.getDataDir());
        if (!dir.exists()) dir.mkdirs();
        this.fichier = new File(dir, "issuer-public-keys.json");
    }

    @SuppressWarnings("unchecked")
    public Map<String, String> tout() {
        lock.lock();
        try {
            if (!fichier.exists()) return new HashMap<>();
            return mapper.readValue(fichier, Map.class);
        } catch (IOException e) {
            throw new IllegalStateException("Lecture du cache de clés d'émetteurs impossible", e);
        } finally {
            lock.unlock();
        }
    }

    public void enregistrer(String issuerDid, String jwkPublicJson) {
        lock.lock();
        try {
            Map<String, String> tout = tout();
            tout.put(issuerDid, jwkPublicJson);
            mapper.writerWithDefaultPrettyPrinter().writeValue(fichier, tout);
        } catch (IOException e) {
            throw new IllegalStateException("Écriture du cache de clés d'émetteurs impossible", e);
        } finally {
            lock.unlock();
        }
    }
}
