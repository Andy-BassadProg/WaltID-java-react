package mg.kyc.backend.dto;

public class RevocationResponse {
    public String niu;
    public String statut; // "REVOQUE"
    public String dateRevocation;

    public RevocationResponse(String niu, String statut, String dateRevocation) {
        this.niu = niu;
        this.statut = statut;
        this.dateRevocation = dateRevocation;
    }
}
