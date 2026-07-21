package mg.kyc.backend.dto;

import jakarta.validation.constraints.NotBlank;

public class RevocationRequest {

    @NotBlank(message = "niu")
    private String niu;

    @NotBlank(message = "motif")
    private String motif;

    public String getNiu() { return niu; }
    public void setNiu(String niu) { this.niu = niu; }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
}
