package mg.kyc.backend;

import mg.kyc.backend.config.StorageProperties;
import mg.kyc.backend.config.WaltIdProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({WaltIdProperties.class, StorageProperties.class})
public class    KycBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(KycBackendApplication.class, args);
    }
}
