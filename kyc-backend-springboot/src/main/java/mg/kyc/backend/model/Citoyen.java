package mg.kyc.backend.model;

import java.time.LocalDateTime;

/**
 * Représente une entrée du registre national.
 * Correspond aux lignes du "registre" tenu par app.py (Flask) et aux
 * champs attendus par le front dans registre.js / revocation.js.
 */
public class Citoyen {

    private String niu;              // Numéro d'Identification Unique, généré à l'enrôlement
    private String nin;              // Numéro d'identité national déclaré par le citoyen
    private String nom;
    private String prenom;
    private String dateNaissance;
    private String lieuNaissance;
    private String nationalite;
    private String genre;
    private String pere;
    private String mere;
    private String profession;
    private String adresse;
    private String document;
    private String numDocument;
    private String photoHash;        // simulation du hash de la photo capturée
    private String empreinteHash;    // simulation du hash de l'empreinte digitale

    private String credentialId;     // id du VC émis par l'issuer walt.id
    private String credentialJwt;    // JWT du credential (utilisé pour la vérification offline)
    private LocalDateTime dateEnrolement;
    private String agentId;          // identifiant de l'agent guichet ayant fait l'enrôlement

    private StatutCitoyen statut = StatutCitoyen.ACTIF;
    private LocalDateTime dateRevocation;
    private String motifRevocation;

    private String carteJson; // contenu JSON téléchargeable via GET /api/enrolements/{niu}/carte

    public enum StatutCitoyen { ACTIF, REVOQUE }

    // --- Getters / Setters ---
    public String getNiu() { return niu; }
    public void setNiu(String niu) { this.niu = niu; }

    public String getNin() { return nin; }
    public void setNin(String nin) { this.nin = nin; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getDateNaissance() { return dateNaissance; }
    public void setDateNaissance(String dateNaissance) { this.dateNaissance = dateNaissance; }

    public String getLieuNaissance() { return lieuNaissance; }
    public void setLieuNaissance(String lieuNaissance) { this.lieuNaissance = lieuNaissance; }

    public String getNationalite() { return nationalite; }
    public void setNationalite(String nationalite) { this.nationalite = nationalite; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public String getPere() { return pere; }
    public void setPere(String pere) { this.pere = pere; }

    public String getMere() { return mere; }
    public void setMere(String mere) { this.mere = mere; }

    public String getProfession() { return profession; }
    public void setProfession(String profession) { this.profession = profession; }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }

    public String getDocument() { return document; }
    public void setDocument(String document) { this.document = document; }

    public String getNumDocument() { return numDocument; }
    public void setNumDocument(String numDocument) { this.numDocument = numDocument; }

    public String getPhotoHash() { return photoHash; }
    public void setPhotoHash(String photoHash) { this.photoHash = photoHash; }

    public String getEmpreinteHash() { return empreinteHash; }
    public void setEmpreinteHash(String empreinteHash) { this.empreinteHash = empreinteHash; }

    public String getCredentialId() { return credentialId; }
    public void setCredentialId(String credentialId) { this.credentialId = credentialId; }

    public String getCredentialJwt() { return credentialJwt; }
    public void setCredentialJwt(String credentialJwt) { this.credentialJwt = credentialJwt; }

    public LocalDateTime getDateEnrolement() { return dateEnrolement; }
    public void setDateEnrolement(LocalDateTime dateEnrolement) { this.dateEnrolement = dateEnrolement; }

    public String getAgentId() { return agentId; }
    public void setAgentId(String agentId) { this.agentId = agentId; }

    public StatutCitoyen getStatut() { return statut; }
    public void setStatut(StatutCitoyen statut) { this.statut = statut; }

    public LocalDateTime getDateRevocation() { return dateRevocation; }
    public void setDateRevocation(LocalDateTime dateRevocation) { this.dateRevocation = dateRevocation; }

    public String getMotifRevocation() { return motifRevocation; }
    public void setMotifRevocation(String motifRevocation) { this.motifRevocation = motifRevocation; }

    public String getCarteJson() { return carteJson; }
    public void setCarteJson(String carteJson) { this.carteJson = carteJson; }
}
