package com.kofre.config;

import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import com.google.cloud.firestore.Firestore;
import com.kofre.interfaces.security.FirebaseProperties;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracaoFirebase {

    @Bean
    @ConditionalOnProperty(prefix = "integracoes.firebase", name = "enabled", havingValue = "true")
    public FirebaseApp firebaseApp(FirebaseProperties properties) throws Exception {
        ServiceAccountCredentials credentials = ServiceAccountCredentials.fromPkcs8(
                properties.clientId(),
                properties.clientEmail(),
                properties.privateKey().replace("\\n", "\n"),
                properties.privateKeyId(),
                List.of(
                        "https://www.googleapis.com/auth/cloud-platform",
                        "https://www.googleapis.com/auth/datastore"));

        FirebaseOptions options = FirebaseOptions.builder()
                .setProjectId(properties.projectId())
                .setCredentials(credentials)
                .build();

        return FirebaseApp.getApps().isEmpty()
                ? FirebaseApp.initializeApp(options)
                : FirebaseApp.getInstance();
    }

    @Bean
    @ConditionalOnProperty(prefix = "integracoes.firebase", name = "enabled", havingValue = "true")
    public Firestore firestore(FirebaseApp firebaseApp) {
        return FirestoreClient.getFirestore(firebaseApp);
    }
}
