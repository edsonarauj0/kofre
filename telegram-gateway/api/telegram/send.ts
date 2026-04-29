import type { IncomingMessage, ServerResponse } from "node:http";

import { config } from "../../src/lib/config.js";
import { buscarUsuarioTelegram, salvarMensagem } from "../../src/lib/firestore-telegram.js";
import { enviarMensagemTelegram } from "../../src/lib/telegram.js";
import type { TelegramSendPayload } from "../../src/lib/types.js";

async function readJson(req: IncomingMessage) {
  const chunks: Buffer[] = [];
  for await (const chunk of req) {
    chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk));
  }

  return JSON.parse(Buffer.concat(chunks).toString("utf-8")) as TelegramSendPayload;
}

export default async function handler(req: IncomingMessage & { method?: string; headers: Record<string, string | string[] | undefined> }, res: ServerResponse) {
  if (req.method !== "POST") {
    res.statusCode = 405;
    res.end("Method not allowed");
    return;
  }

  const secret = req.headers["x-kofre-internal-secret"];
  if (secret !== config.kofreInternalSecret) {
    res.statusCode = 401;
    res.end("Unauthorized");
    return;
  }

  const payload = await readJson(req);
  if (!payload.text?.trim()) {
    res.statusCode = 400;
    res.end("Texto obrigatorio");
    return;
  }

  let appUserId = payload.appUserId;
  let chatId = payload.chatId;
  let telegramUserId: string | undefined;

  if (!chatId && appUserId) {
    const telegramUser = await buscarUsuarioTelegram(appUserId);
    chatId = typeof telegramUser?.currentTelegramChatId === "string" ? telegramUser.currentTelegramChatId : undefined;
    telegramUserId = typeof telegramUser?.currentTelegramUserId === "string" ? telegramUser.currentTelegramUserId : undefined;
  }

  if (!chatId || !appUserId) {
    res.statusCode = 400;
    res.end("Nao foi possivel resolver o destinatario do Telegram");
    return;
  }

  await enviarMensagemTelegram(chatId, payload.text);
  await salvarMensagem({
    appUserId,
    telegramChatId: chatId,
    telegramUserId: telegramUserId ?? "",
    text: payload.text,
    direction: "outgoing",
    status: "sent",
    source: "kofre_backend",
    metadata: payload.metadata
  });

  res.statusCode = 200;
  res.setHeader("Content-Type", "application/json");
  res.end(JSON.stringify({ ok: true }));
}
