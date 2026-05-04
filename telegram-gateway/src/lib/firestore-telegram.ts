import { createHash } from "node:crypto";

import { FieldValue, Timestamp } from "firebase-admin/firestore";

import { firestore } from "./firebase.js";
import { config } from "./config.js";
import type { FirebaseTelegramConnectToken, KofreBridgeContext, TelegramFinancialSnapshot } from "./types.js";

type MessageDirection = "incoming" | "outgoing";

interface SaveMessageInput {
  appUserId: string
  telegramChatId: string
  telegramUserId: string
  text: string
  direction: MessageDirection
  status: string
  source: string
  telegramUpdateId?: number
  metadata?: Record<string, unknown>
}

interface SaveEventInput {
  appUserId: string
  telegramChatId: string
  telegramUserId: string
  text: string
  status?: string
  telegramUpdateId?: number
  metadata?: Record<string, unknown>
}

export interface TelegramHistoricoMensagem {
  direction: "incoming" | "outgoing"
  text: string
}

export async function salvarLinkTelegram(contexto: KofreBridgeContext) {
  if (!contexto.appUserId || !contexto.telegramChatId || !contexto.telegramUserId) {
    return;
  }

  const linkId = `${contexto.telegramUserId}_${contexto.telegramChatId}`;
  await firestore.collection("telegram_links").doc(linkId).set({
    appUserId: contexto.appUserId,
    appUserNome: contexto.appUserNome,
    telegramChatId: contexto.telegramChatId,
    telegramUserId: contexto.telegramUserId,
    vinculado: true,
    sessaoAtiva: contexto.sessaoAtiva,
    sessaoExpiraEm: contexto.sessaoExpiraEm,
    atualizadoEm: FieldValue.serverTimestamp()
  }, { merge: true });

  await firestore.collection("telegram_users").doc(contexto.appUserId).set({
    appUserNome: contexto.appUserNome,
    currentTelegramChatId: contexto.telegramChatId,
    currentTelegramUserId: contexto.telegramUserId,
    vinculado: true,
    sessaoAtiva: contexto.sessaoAtiva,
    sessaoExpiraEm: contexto.sessaoExpiraEm,
    atualizadoEm: FieldValue.serverTimestamp()
  }, { merge: true });
}

async function sincronizarVinculoNoBackend(token: string, telegramChatId: string, telegramUserId: string) {
  if (!config.kofreBackendUrl || !config.kofreInternalSecret) {
    return null;
  }

  const resposta = await fetch(`${config.kofreBackendUrl}/api/v1/telegram/bridge/connect`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-Kofre-Internal-Secret": config.kofreInternalSecret
    },
    body: JSON.stringify({
      token,
      telegramChatId,
      telegramUserId
    })
  });

  if (!resposta.ok) {
    const corpo = await resposta.text();
    throw new Error(`Falha ao sincronizar vinculo no backend local: ${resposta.status} ${corpo}`);
  }

  return await resposta.json() as KofreBridgeContext;
}

export async function consumirTokenConexao(
  token: string,
  telegramChatId: string,
  telegramUserId: string
): Promise<KofreBridgeContext> {
  const tokenHash = createHash("sha256").update(token).digest("hex");
  const tokenSnapshot = await firestore.collection("telegram_connect_tokens").doc(tokenHash).get();

  if (!tokenSnapshot.exists) {
    throw new Error("Codigo de conexao inexistente");
  }

  const tokenData = tokenSnapshot.data() as FirebaseTelegramConnectToken | undefined;
  if (!tokenData?.appUserId) {
    throw new Error("Codigo de conexao invalido");
  }

  if (tokenData.utilizado) {
    throw new Error("Codigo de conexao ja utilizado");
  }

  const expiraEm = tokenData.expiraEm ? new Date(tokenData.expiraEm) : null;
  if (!expiraEm || Number.isNaN(expiraEm.getTime()) || expiraEm.getTime() < Date.now()) {
    throw new Error("Codigo de conexao expirado");
  }

  const sessaoExpiraEm = new Date(Date.now() + config.telegramSessionTtlHours * 60 * 60 * 1000).toISOString();

  await tokenSnapshot.ref.set({
    utilizado: true,
    usadoEm: FieldValue.serverTimestamp(),
    telegramChatId,
    telegramUserId
  }, { merge: true });

  const contexto: KofreBridgeContext = {
    vinculado: true,
    sessaoAtiva: true,
    appUserId: tokenData.appUserId,
    appUserNome: tokenData.appUserNome ?? null,
    telegramChatId,
    telegramUserId,
    sessaoExpiraEm
  };

  const contextoBackend = await sincronizarVinculoNoBackend(token, telegramChatId, telegramUserId).catch(() => null);
  const contextoFinal = contextoBackend ?? contexto;

  await salvarLinkTelegram(contextoFinal);
  return contextoFinal;
}

export async function buscarContextoTelegram(
  telegramChatId: string,
  telegramUserId: string
): Promise<KofreBridgeContext> {
  const linkId = `${telegramUserId}_${telegramChatId}`;
  const linkSnapshot = await firestore.collection("telegram_links").doc(linkId).get();

  if (!linkSnapshot.exists) {
    return {
      vinculado: false,
      sessaoAtiva: false,
      appUserId: null,
      appUserNome: null,
      telegramChatId,
      telegramUserId,
      sessaoExpiraEm: null
    };
  }

  const linkData = linkSnapshot.data() as Record<string, unknown> | undefined;
  const appUserId = typeof linkData?.appUserId === "string" ? linkData.appUserId : null;

  if (!appUserId) {
    return {
      vinculado: false,
      sessaoAtiva: false,
      appUserId: null,
      appUserNome: null,
      telegramChatId,
      telegramUserId,
      sessaoExpiraEm: null
    };
  }

  const userSnapshot = await firestore.collection("telegram_users").doc(appUserId).get();
  const userData = userSnapshot.exists
    ? (userSnapshot.data() as Record<string, unknown> | undefined)
    : undefined;

  const sessaoExpiraEm = typeof userData?.sessaoExpiraEm === "string"
    ? userData.sessaoExpiraEm
    : typeof linkData?.sessaoExpiraEm === "string"
      ? linkData.sessaoExpiraEm
      : null;

  const sessaoAtiva = Boolean(userData?.sessaoAtiva ?? linkData?.sessaoAtiva)
    && (!sessaoExpiraEm || new Date(sessaoExpiraEm).getTime() >= Date.now());

  return {
    vinculado: Boolean(userData?.vinculado ?? linkData?.vinculado ?? true),
    sessaoAtiva,
    appUserId,
    appUserNome: typeof userData?.appUserNome === "string"
      ? userData.appUserNome
      : typeof linkData?.appUserNome === "string"
        ? linkData.appUserNome
        : null,
    telegramChatId,
    telegramUserId,
    sessaoExpiraEm
  };
}

export async function salvarMensagem(input: SaveMessageInput) {
  const idBase = input.telegramUpdateId != null
    ? `u_${input.telegramUpdateId}_${input.direction}`
    : `${input.direction}_${Date.now()}`;

  await firestore.collection("telegram_users")
    .doc(input.appUserId)
    .collection("messages")
    .doc(idBase)
    .set({
      appUserId: input.appUserId,
      telegramChatId: input.telegramChatId,
      telegramUserId: input.telegramUserId,
      text: input.text,
      direction: input.direction,
      status: input.status,
      source: input.source,
      telegramUpdateId: input.telegramUpdateId ?? null,
      metadata: input.metadata ?? {},
      createdAt: FieldValue.serverTimestamp()
    }, { merge: true });
}

export async function salvarEventoPendente(input: SaveEventInput) {
  const eventId = input.telegramUpdateId != null
    ? `evt_${input.telegramUpdateId}`
    : `evt_${Date.now()}`;

  const payload = {
    appUserId: input.appUserId,
    telegramChatId: input.telegramChatId,
    telegramUserId: input.telegramUserId,
    text: input.text,
    status: input.status ?? "pending",
    source: "telegram",
    telegramUpdateId: input.telegramUpdateId ?? null,
    metadata: input.metadata ?? {},
    createdAt: FieldValue.serverTimestamp()
  };

  await firestore.collection("telegram_users")
    .doc(input.appUserId)
    .collection("events")
    .doc(eventId)
    .set(payload, { merge: true });

  await firestore.collection("telegram_pending_events")
    .doc(eventId)
    .set(payload, { merge: true });
}

export async function listarMensagensRecentes(appUserId: string, limite = 8): Promise<TelegramHistoricoMensagem[]> {
  const snapshot = await firestore.collection("telegram_users")
    .doc(appUserId)
    .collection("messages")
    .orderBy("createdAt")
    .limitToLast(limite)
    .get();

  return snapshot.docs
    .map((doc) => doc.data())
    .map((data) => ({
      direction: (data.direction === "outgoing" ? "outgoing" : "incoming") as TelegramHistoricoMensagem["direction"],
      text: typeof data.text === "string" ? data.text : ""
    }))
    .filter((item) => item.text.trim().length > 0);
}

export async function buscarUsuarioTelegram(appUserId: string) {
  const snapshot = await firestore.collection("telegram_users").doc(appUserId).get();
  return snapshot.exists ? snapshot.data() : null;
}

export async function buscarResumoFinanceiroTelegram(appUserId: string): Promise<TelegramFinancialSnapshot | null> {
  const snapshot = await firestore.collection("telegram_users").doc(appUserId).get();
  if (!snapshot.exists) {
    return null;
  }

  const data = snapshot.data() as Record<string, unknown> | undefined;
  if (!data?.financialSnapshot || typeof data.financialSnapshot !== "object") {
    return null;
  }

  return data.financialSnapshot as TelegramFinancialSnapshot;
}

export async function registrarStatusSessao(contexto: KofreBridgeContext) {
  if (!contexto.appUserId) {
    return;
  }

  await firestore.collection("telegram_users").doc(contexto.appUserId).set({
    vinculado: contexto.vinculado,
    sessaoAtiva: contexto.sessaoAtiva,
    sessaoExpiraEm: contexto.sessaoExpiraEm,
    atualizadoEm: FieldValue.serverTimestamp()
  }, { merge: true });

  if (contexto.telegramUserId && contexto.telegramChatId) {
    await firestore.collection("telegram_links")
      .doc(`${contexto.telegramUserId}_${contexto.telegramChatId}`)
      .set({
        vinculado: contexto.vinculado,
        sessaoAtiva: contexto.sessaoAtiva,
        sessaoExpiraEm: contexto.sessaoExpiraEm,
        atualizadoEm: FieldValue.serverTimestamp()
      }, { merge: true });
  }
}

export async function salvarMensagemNaoVinculada(
  telegramChatId: string,
  telegramUserId: string,
  text: string,
  telegramUpdateId?: number
) {
  const docId = telegramUpdateId != null ? `u_${telegramUpdateId}` : `u_${Date.now()}`;

  await firestore.collection("telegram_unlinked_messages").doc(docId).set({
    telegramChatId,
    telegramUserId,
    text,
    telegramUpdateId: telegramUpdateId ?? null,
    createdAt: FieldValue.serverTimestamp()
  }, { merge: true });
}
