package com.kofre.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import com.google.cloud.firestore.Firestore;
import com.kofre.interfaces.security.FirebaseProperties;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracaoFirebase {

    @Bean
    @ConditionalOnProperty(prefix = "integracoes.firebase", name = "enabled", havingValue = "true")
    public FirebaseApp firebaseApp(FirebaseProperties properties) throws Exception {
        Map<String, Object> serviceAccount = new HashMap<>();
        serviceAccount.put("type", "service_account");
        serviceAccount.put("project_id", properties.projectId());
        serviceAccount.put("client_email", properties.clientEmail());
        serviceAccount.put("private_key", properties.privateKey().replace("\\n", "\n"));

        String json = """
                {
                  "type": "%s",
                  "project_id": "%s",
                  "client_email": "%s",
                  "private_key": %s
                }
                """.formatted(
                serviceAccount.get("type"),
                serviceAccount.get("project_id"),
                serviceAccount.get("client_email"),
                quoteJson((String) serviceAccount.get("private_key")));

        FirebaseOptions options = FirebaseOptions.builder()
                .setProjectId(properties.projectId())
                .setCredentials(GoogleCredentials.fromStream(
                        new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))))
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

    private String quoteJson(String value) {
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n") + "\"";
    }
}
