package mg.kyc.backend.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import mg.kyc.backend.config.StorageProperties;
import mg.kyc.backend.model.Citoyen;
import org.springframework.stereotype.Repository;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Persistance du registre national dans un fichier JSON local
 * (data/registre.json), à l'image des fichiers data/*.json et state/*.json
 * du pipeline Python. Suffisant pour une démo / un POC ; à remplacer par
 * Spring Data JPA + PostgreSQL pour une mise en production réelle (voir
 * README, section "Aller plus loin").
 *
 * Toutes les opérations sont protégées par un verrou pour éviter les
 * écritures concurrentes corrompant le fichier (le fichier tient lieu de
 * "base de données" ici).
 */
@Repository
public class CitoyenRepository {

    private final ObjectMapper mapper;
    private final Path fichier;
    private final ReentrantLock lock = new ReentrantLock();
    private List<Citoyen> cache;

    public CitoyenRepository(StorageProperties storageProperties) {
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule());
        File dir = new File(storageProperties.getDataDir());
        if (!dir.exists()) {
            dir.mkdirs();
        }
        this.fichier = new File(dir, "registre.json").toPath();
        this.cache = charger();
    }

    private List<Citoyen> charger() {
        lock.lock();
        try {
            if (!Files.exists(fichier)) {
                return new ArrayList<>();
            }
            Citoyen[] tableau = mapper.readValue(fichier.toFile(), Citoyen[].class);
            List<Citoyen> liste = new ArrayList<>();
            for (Citoyen c : tableau) liste.add(c);
            return liste;
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de lire le registre local : " + fichier, e);
        } finally {
            lock.unlock();
        }
    }

    private void sauvegarder() {
        lock.lock();
        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(fichier.toFile(), cache);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible d'écrire le registre local : " + fichier, e);
        } finally {
            lock.unlock();
        }
    }

    public Citoyen sauvegarderCitoyen(Citoyen citoyen) {
        lock.lock();
        try {
            cache.removeIf(c -> c.getNiu().equals(citoyen.getNiu()));
            cache.add(citoyen);
            sauvegarder();
            return citoyen;
        } finally {
            lock.unlock();
        }
    }

    public List<Citoyen> tous() {
        lock.lock();
        try {
            return new ArrayList<>(cache);
        } finally {
            lock.unlock();
        }
    }

    public Optional<Citoyen> parNiu(String niu) {
        return tous().stream().filter(c -> c.getNiu().equalsIgnoreCase(niu)).findFirst();
    }

    /** Recherche par NIU ou NIN, insensible à la casse. */
    public Optional<Citoyen> parNiuOuNin(String q) {
        return tous().stream()
                .filter(c -> c.getNiu().equalsIgnoreCase(q) || c.getNin().equalsIgnoreCase(q))
                .findFirst();
    }

    /** Filtre plein-texte sur nom/prenom/niu/nin, trié du plus récent au plus ancien. */
    public List<Citoyen> rechercher(String q) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        return tous().stream()
                .filter(c -> needle.isEmpty()
                        || c.getNom().toLowerCase().contains(needle)
                        || c.getPrenom().toLowerCase().contains(needle)
                        || c.getNiu().toLowerCase().contains(needle)
                        || c.getNin().toLowerCase().contains(needle))
                .sorted((a, b) -> b.getDateEnrolement().compareTo(a.getDateEnrolement()))
                .collect(Collectors.toList());
    }

    public long compterActifs() {
        return tous().stream().filter(c -> c.getStatut() == Citoyen.StatutCitoyen.ACTIF).count();
    }

    public long compterRevoques() {
        return tous().stream().filter(c -> c.getStatut() == Citoyen.StatutCitoyen.REVOQUE).count();
    }
}
