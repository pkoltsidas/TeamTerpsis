package gr.team.app.audit;

import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Η Mongo κρατάει μόνο το audit: αν δεν απαντά, θέλουμε γρήγορα το AUDIT_FALLBACK στο αρχείο,
 * όχι ένα νήμα που περιμένει 30 δευτερόλεπτα (προεπιλογή του driver) ανά εγγραφή.
 */
@Configuration
public class AuditMongoConfig {

    @Bean
    MongoClientSettingsBuilderCustomizer auditMongoTimeouts() {
        return settings -> settings
                .applyToClusterSettings(c -> c.serverSelectionTimeout(3, TimeUnit.SECONDS))
                .applyToSocketSettings(s -> s.connectTimeout(3, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS));
    }
}
