package com.kofre.domain.service;

import com.google.api.core.ApiFuture;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.firestore.SetOptions;
import com.kofre.application.dto.TelegramDtos.TelegramBridgeContextResponse;
import com.kofre.application.dto.TelegramDtos.TelegramFirestoreEventResponse;
import com.kofre.application.dto.TelegramDtos.TelegramFirestoreMessageResponse;
import com.kofre.application.dto.TelegramDtos.TelegramPendingStructuredEvent;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.FirebaseProperties;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    public List<TelegramPendingStructuredEvent> listarEventosEstruturadosPendentes(int limite) {
        Firestore firestore = obterFirestore();

        try {
            ApiFuture<QuerySnapshot> future = firestore.collection("telegram_pending_events")
                    .whereEqualTo("status", "parsed")
                    .limit(limite)
                    .get();

            return future.get().getDocuments().stream()
                    .map(this::mapearEventoPendente)
                    .filter(Objects::nonNull)
                    .sorted((a, b) -> {
                        if (a.createdAt() == null && b.createdAt() == null) {
                            return 0;
                        }
                        if (a.createdAt() == null) {
                            return -1;
                        }
                        if (b.createdAt() == null) {
                            return 1;
                        }
                        return a.createdAt().compareTo(b.createdAt());
                    })
                    .toList();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Leitura dos eventos estruturados do Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            String causa = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            throw new RegraDeNegocioException("Nao foi possivel consultar eventos estruturados do Telegram no Firebase: " + causa);
        }
    }

    public void publicarTokenConexao(
            String tokenHash,
            String appUserId,
            String appUserNome,
            OffsetDateTime expiraEm) {

        Firestore firestore = obterFirestore();
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("appUserId", appUserId);
            payload.put("appUserNome", appUserNome);
            payload.put("tokenHash", tokenHash);
            payload.put("expiraEm", expiraEm.toString());
            payload.put("utilizado", false);
            payload.put("atualizadoEm", Timestamp.now());

            firestore.collection("telegram_connect_tokens")
                    .document(tokenHash)
                    .set(payload, SetOptions.merge())
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Publicacao do token Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel publicar token Telegram no Firebase");
        }
    }

    public void invalidarTokenConexao(String tokenHash) {
        Firestore firestore = obterFirestore();
        try {
            firestore.collection("telegram_connect_tokens")
                    .document(tokenHash)
                    .set(Map.of(
                                    "utilizado", true,
                                    "atualizadoEm", Timestamp.now()),
                            SetOptions.merge())
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Invalidacao do token Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel invalidar token Telegram no Firebase");
        }
    }

    public TelegramBridgeContextResponse consultarContextoUsuario(String appUserId) {
        Firestore firestore = obterFirestore();

        try {
            DocumentSnapshot snapshot = firestore.collection("telegram_users").document(appUserId).get().get();
            if (!snapshot.exists()) {
                return new TelegramBridgeContextResponse(false, false, appUserId, null, null, null, null);
            }

            String sessaoExpiraEmTexto = snapshot.getString("sessaoExpiraEm");
            OffsetDateTime sessaoExpiraEm = sessaoExpiraEmTexto != null && !sessaoExpiraEmTexto.isBlank()
                    ? OffsetDateTime.parse(sessaoExpiraEmTexto)
                    : null;

            boolean sessaoAtiva = Boolean.TRUE.equals(snapshot.getBoolean("sessaoAtiva"))
                    && (sessaoExpiraEm == null || sessaoExpiraEm.isAfter(OffsetDateTime.now(ZoneOffset.UTC)));

            return new TelegramBridgeContextResponse(
                    Boolean.TRUE.equals(snapshot.getBoolean("vinculado")),
                    sessaoAtiva,
                    appUserId,
                    snapshot.getString("appUserNome"),
                    snapshot.getString("currentTelegramChatId"),
                    snapshot.getString("currentTelegramUserId"),
                    sessaoExpiraEm);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Leitura do contexto Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel consultar contexto Telegram no Firebase");
        }
    }

    public void marcarDesvinculado(String appUserId) {
        Firestore firestore = obterFirestore();
        try {
            firestore.collection("telegram_users")
                    .document(appUserId)
                    .set(Map.of(
                                    "vinculado", false,
                                    "sessaoAtiva", false,
                                    "sessaoExpiraEm", "",
                                    "atualizadoEm", Timestamp.now()),
                            SetOptions.merge())
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Atualizacao do vinculo Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel atualizar vinculo Telegram no Firebase");
        }
    }

    public void atualizarEventoTelegram(
            String appUserId,
            String eventId,
            String status,
            Map<String, Object> metadata) {

        Firestore firestore = obterFirestore();
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("status", status);
            payload.put("atualizadoEm", Timestamp.now());
            if (metadata != null && !metadata.isEmpty()) {
                payload.put("metadata", metadata);
            }

            firestore.collection("telegram_users")
                    .document(appUserId)
                    .collection("events")
                    .document(eventId)
                    .set(payload, SetOptions.merge())
                    .get();

            firestore.collection("telegram_pending_events")
                    .document(eventId)
                    .set(payload, SetOptions.merge())
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Atualizacao do evento Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            throw new RegraDeNegocioException("Nao foi possivel atualizar evento Telegram no Firebase");
        }
    }

    public void atualizarEstadoUsuarioTelegram(String appUserId, Map<String, Object> payload) {
        Firestore firestore = obterFirestore();
        try {
            Map<String, Object> conteudo = new HashMap<>(payload);
            conteudo.put("atualizadoEm", Timestamp.now());

            firestore.collection("telegram_users")
                    .document(appUserId)
                    .set(conteudo, SetOptions.merge())
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Atualizacao do estado Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            String causa = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            throw new RegraDeNegocioException("Nao foi possivel atualizar estado Telegram no Firebase: " + causa);
        }
    }

    public void atualizarResumoFinanceiroTelegram(String appUserId, Map<String, Object> payload) {
        Firestore firestore = obterFirestore();
        try {
            Map<String, Object> conteudo = new HashMap<>();
            conteudo.put("financialSnapshot", payload);
            conteudo.put("atualizadoEm", Timestamp.now());

            firestore.collection("telegram_users")
                    .document(appUserId)
                    .set(conteudo, SetOptions.merge())
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Atualizacao do resumo financeiro Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            String causa = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            throw new RegraDeNegocioException("Nao foi possivel atualizar resumo financeiro Telegram no Firebase: " + causa);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> buscarUsuarioTelegram(String appUserId) {
        Firestore firestore = obterFirestore();
        try {
            DocumentSnapshot snapshot = firestore.collection("telegram_users").document(appUserId).get().get();
            if (!snapshot.exists() || snapshot.getData() == null) {
                return Map.of();
            }

            return (Map<String, Object>) snapshot.getData();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Leitura do estado Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            String causa = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            throw new RegraDeNegocioException("Nao foi possivel consultar estado Telegram no Firebase: " + causa);
        }
    }

    public void removerEventoTelegram(String appUserId, String eventId) {
        Firestore firestore = obterFirestore();
        try {
            firestore.collection("telegram_users")
                    .document(appUserId)
                    .collection("events")
                    .document(eventId)
                    .delete()
                    .get();

            firestore.collection("telegram_pending_events")
                    .document(eventId)
                    .delete()
                    .get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("Remocao do evento Telegram no Firebase interrompida");
        } catch (ExecutionException ex) {
            String causa = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            throw new RegraDeNegocioException("Nao foi possivel remover evento Telegram no Firebase: " + causa);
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
                mapearData(document.getTimestamp("createdAt")),
                (Map<String, Object>) document.get("metadata"));
    }

    @SuppressWarnings("unchecked")
    private TelegramPendingStructuredEvent mapearEventoPendente(QueryDocumentSnapshot document) {
        String appUserId = document.getString("appUserId");
        if (appUserId == null || appUserId.isBlank()) {
            return null;
        }

        return new TelegramPendingStructuredEvent(
                document.getId(),
                appUserId,
                document.getString("text"),
                document.getString("status"),
                document.getLong("telegramUpdateId"),
                mapearData(document.getTimestamp("createdAt")),
                (Map<String, Object>) document.get("metadata"));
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
