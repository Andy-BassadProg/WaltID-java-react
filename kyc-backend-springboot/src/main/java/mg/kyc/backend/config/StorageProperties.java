package mg.kyc.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Mappe `kyc.storage.*` : dossier local jouant le rôle de state/ + data/ des scripts Python. */
@ConfigurationProperties(prefix = "kyc.storage")
public class StorageProperties {

    private String dataDir = "./data";

    public String getDataDir() { return dataDir; }
    public void setDataDir(String dataDir) { this.dataDir = dataDir; }
}
