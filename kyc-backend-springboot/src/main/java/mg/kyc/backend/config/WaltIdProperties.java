package mg.kyc.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Mappe le bloc `kyc.waltid.*` d'application.yml.
 * Reprend les mêmes clés que config.json / config.example.json du
 * pipeline Python (wallet_base_url, issuer_base_url, verifier_base_url...).
 */
@ConfigurationProperties(prefix = "kyc.waltid")
public class WaltIdProperties {

    private String walletBaseUrl;
    private String issuerBaseUrl;
    private String verifierBaseUrl;
    private String walletEmail;
    private String walletPassword;
    private String credentialConfigurationId;
    private String credentialType;
    private boolean enabled = true;

    public String getWalletBaseUrl() { return walletBaseUrl; }
    public void setWalletBaseUrl(String walletBaseUrl) { this.walletBaseUrl = walletBaseUrl; }

    public String getIssuerBaseUrl() { return issuerBaseUrl; }
    public void setIssuerBaseUrl(String issuerBaseUrl) { this.issuerBaseUrl = issuerBaseUrl; }

    public String getVerifierBaseUrl() { return verifierBaseUrl; }
    public void setVerifierBaseUrl(String verifierBaseUrl) { this.verifierBaseUrl = verifierBaseUrl; }

    public String getWalletEmail() { return walletEmail; }
    public void setWalletEmail(String walletEmail) { this.walletEmail = walletEmail; }

    public String getWalletPassword() { return walletPassword; }
    public void setWalletPassword(String walletPassword) { this.walletPassword = walletPassword; }

    public String getCredentialConfigurationId() { return credentialConfigurationId; }
    public void setCredentialConfigurationId(String credentialConfigurationId) { this.credentialConfigurationId = credentialConfigurationId; }

    public String getCredentialType() { return credentialType; }
    public void setCredentialType(String credentialType) { this.credentialType = credentialType; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
