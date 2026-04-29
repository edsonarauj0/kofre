import { FieldValue, Timestamp } from "firebase-admin/firestore";

import { firestore } from "./firebase.js";
import type { KofreBridgeContext } from "./types.js";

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
  telegramUpdateId?: number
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
    sessaoAtiva: contexto.sessaoAtiva,
    sessaoExpiraEm: contexto.sessaoExpiraEm,
    atualizadoEm: FieldValue.serverTimestamp()
  }, { merge: true });

  await firestore.collection("telegram_users").doc(contexto.appUserId).set({
    appUserNome: contexto.appUserNome,
    currentTelegramChatId: contexto.telegramChatId,
    currentTelegramUserId: contexto.telegramUserId,
    sessaoAtiva: contexto.sessaoAtiva,
    sessaoExpiraEm: contexto.sessaoExpiraEm,
    atualizadoEm: FieldValue.serverTimestamp()
  }, { merge: true });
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

  await firestore.collection("telegram_users")
    .doc(input.appUserId)
    .collection("events")
    .doc(eventId)
    .set({
      appUserId: input.appUserId,
      telegramChatId: input.telegramChatId,
      telegramUserId: input.telegramUserId,
      text: input.text,
      status: "pending",
      source: "telegram",
      telegramUpdateId: input.telegramUpdateId ?? null,
      createdAt: FieldValue.serverTimestamp()
    }, { merge: true });
}

export async function buscarUsuarioTelegram(appUserId: string) {
  const snapshot = await firestore.collection("telegram_users").doc(appUserId).get();
  return snapshot.exists ? snapshot.data() : null;
}

export async function registrarStatusSessao(contexto: KofreBridgeContext) {
  if (!contexto.appUserId) {
    return;
  }

  await firestore.collection("telegram_users").doc(contexto.appUserId).set({
    sessaoAtiva: contexto.sessaoAtiva,
    sessaoExpiraEm: contexto.sessaoExpiraEm,
    atualizadoEm: FieldValue.serverTimestamp()
  }, { merge: true });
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
