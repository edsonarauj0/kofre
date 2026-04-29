package com.kofre.domain.service;

import com.google.api.core.ApiFuture;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.kofre.application.dto.TelegramDtos.TelegramFirestoreEventResponse;
import com.kofre.application.dto.TelegramDtos.TelegramFirestoreMessageResponse;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.FirebaseProperties;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FirebaseTelegramService {

    private final ObjectProvider<Firestore> firestoreProvider;
    private final FirebaseProperties firebaseProperties;

    public List<TelegramFirestoreMessageResponse> listarMensagens(String appUserId, int limite) {
        Firestore firestore = obterFirestore();

        try {
            ApiFuture<QuerySnapshot> future = firestore.collection("telegram_users")
                    .document(appUserId)
                    .collection("messages")
                    .orderBy("createdAt")
                    .limitToLast(limite)
                    .get();

            return future.get().getDocuments().stream()
                    .map(this::mapearMensagem)
                    .toList();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Leitura do Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel consultar mensagens do Telegram no Firebase");
        }
    }

    public List<TelegramFirestoreEventResponse> listarEventos(String appUserId, int limite) {
        Firestore firestore = obterFirestore();

        try {
            ApiFuture<QuerySnapshot> future = firestore.collection("telegram_users")
                    .document(appUserId)
                    .collection("events")
                    .orderBy("createdAt")
                    .limitToLast(limite)
                    .get();

            return future.get().getDocuments().stream()
                    .map(this::mapearEvento)
                    .toList();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Leitura do Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel consultar eventos do Telegram no Firebase");
        }
    }

    private Firestore obterFirestore() {
        if (!firebaseProperties.configurado()) {
            throw new RegraDeNegocioException("Firebase nao configurado para integracao Telegram");
        }

        Firestore firestore = firestoreProvider.getIfAvailable();
        if (firestore == null) {
            throw new RegraDeNegocioException("Cliente Firestore indisponivel");
        }

        return firestore;
    }

    @SuppressWarnings("unchecked")
    private TelegramFirestoreMessageResponse mapearMensagem(QueryDocumentSnapshot document) {
        return new TelegramFirestoreMessageResponse(
                document.getId(),
                document.getString("direction"),
                document.getString("text"),
                document.getString("status"),
                document.getString("source"),
                document.getLong("telegramUpdateId"),
                mapearData(document.getTimestamp("createdAt")),
                (Map<String, Object>) document.get("metadata"));
    }

    private TelegramFirestoreEventResponse mapearEvento(QueryDocumentSnapshot document) {
        return new TelegramFirestoreEventResponse(
                document.getId(),
                document.getString("text"),
                document.getString("status"),
                document.getString("source"),
                document.getLong("telegramUpdateId"),
                mapearData(document.getTimestamp("createdAt")));
    }

    private OffsetDateTime mapearData(Timestamp timestamp) {
        if (timestamp == null) {
            return null;
        }

        return OffsetDateTime.ofInstant(
                Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos()),
                ZoneOffset.UTC);
    }
}
