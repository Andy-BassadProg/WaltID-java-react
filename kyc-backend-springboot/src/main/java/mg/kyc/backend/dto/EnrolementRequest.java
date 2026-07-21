package mg.kyc.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Corps de POST /api/enrolements — miroir exact du payload envoyé par Enrolement.jsx. */
public class EnrolementRequest {

    @NotBlank(message = "prenom")
    private String prenom;

    @NotBlank(message = "nom")
    private String nom;

    @NotBlank(message = "nin")
    private String nin;

    @NotBlank(message = "dateNaissance")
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

    @NotNull(message = "biometrieConfirmee")
    private Boolean biometrieConfirmee;

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getNin() { return nin; }
    public void setNin(String nin) { this.nin = nin; }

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

    public Boolean getBiometrieConfirmee() { return biometrieConfirmee; }
    public void setBiometrieConfirmee(Boolean biometrieConfirmee) { this.biometrieConfirmee = biometrieConfirmee; }
}
