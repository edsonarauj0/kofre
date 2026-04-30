import {
  buscarContextoTelegram,
  consumirTokenConexao,
  listarMensagensRecentes,
  registrarStatusSessao,
  salvarEventoPendente,
  salvarLinkTelegram,
  salvarMensagem,
  salvarMensagemNaoVinculada
} from "./firestore-telegram.js";
import { processarMensagemComAi } from "./ai.js";
import type { IntencaoTransacao } from "./ai.js";
import { config } from "./config.js";
import { enviarMensagemTelegram } from "./telegram.js";
import type { TelegramUpdate } from "./types.js";

function resumirErro(error: unknown) {
  if (error instanceof Error) {
    return error.message.slice(0, 400);
  }

  if (typeof error === "string") {
    return error.slice(0, 400);
  }

  try {
    return JSON.stringify(error).slice(0, 400);
  } catch {
    return "unknown_error";
  }
}

function extrairTokenConexao(texto: string) {
  const restante = texto.replace("/conectar", "").trim();
  if (!restante) {
    return "";
  }

  const primeiroBloco = restante.split(/\s+/)[0] ?? "";
  return primeiroBloco.includes("@")
    ? primeiroBloco.substring(0, primeiroBloco.indexOf("@"))
    : primeiroBloco;
}

export async function processarUpdateTelegram(update: TelegramUpdate) {
  const message = update.message;
  if (!message?.text || !message.chat?.id || !message.from?.id) {
    return;
  }

  const text = message.text.trim();
  const telegramChatId = String(message.chat.id);
  const telegramUserId = String(message.from.id);
  const updateId = update.update_id;

  if (text === "/start") {
    await enviarMensagemTelegram(
      telegramChatId,
      "Kofre conectado. Use /conectar CODIGO para vincular sua conta e depois envie suas mensagens por aqui."
    );
    return;
  }

  if (text.startsWith("/conectar")) {
    const token = extrairTokenConexao(text);
    if (!token) {
      await enviarMensagemTelegram(telegramChatId, "Envie no formato /conectar 123456.");
      return;
    }

    try {
      const contexto = await consumirTokenConexao(token, telegramChatId, telegramUserId);
      await salvarLinkTelegram(contexto);

      if (contexto.appUserId) {
        await salvarMensagem({
          appUserId: contexto.appUserId,
          telegramChatId,
          telegramUserId,
          text,
          direction: "incoming",
          status: "processed",
          source: "telegram_gateway",
          telegramUpdateId: updateId
        });
      }

      const resposta = `Conta conectada com sucesso ao usuario ${contexto.appUserNome ?? "Kofre"}.`;
      await enviarMensagemTelegram(telegramChatId, resposta);

      if (contexto.appUserId) {
        await salvarMensagem({
          appUserId: contexto.appUserId,
          telegramChatId,
          telegramUserId,
          text: resposta,
          direction: "outgoing",
          status: "sent",
          source: "telegram_gateway",
          telegramUpdateId: updateId
        });
      }
    } catch {
      await enviarMensagemTelegram(telegramChatId, "Nao foi possivel validar o codigo informado.");
    }
    return;
  }

  const contexto = await buscarContextoTelegram(telegramChatId, telegramUserId);
  await registrarStatusSessao(contexto);

  if (!contexto.vinculado || !contexto.appUserId) {
    await salvarMensagemNaoVinculada(telegramChatId, telegramUserId, text, updateId);
    await enviarMensagemTelegram(telegramChatId, "Voce precisa conectar sua conta primeiro com /conectar CODIGO.");
    return;
  }

  await salvarMensagem({
    appUserId: contexto.appUserId,
    telegramChatId,
    telegramUserId,
    text,
    direction: "incoming",
    status: contexto.sessaoAtiva ? "pending_processing" : "session_expired",
    source: "telegram_gateway",
    telegramUpdateId: updateId
  });

  if (!contexto.sessaoAtiva) {
    const resposta = "Sessao expirada. Gere um novo codigo no app e conecte novamente.";
    await enviarMensagemTelegram(telegramChatId, resposta);
    await salvarMensagem({
      appUserId: contexto.appUserId,
      telegramChatId,
      telegramUserId,
      text: resposta,
      direction: "outgoing",
      status: "sent",
      source: "telegram_gateway",
      telegramUpdateId: updateId
    });
    return;
  }

  let resposta = "Mensagem recebida com seguranca. Ela ja foi salva no Firebase para o Kofre processar.";
  let aiUtilizada = false;
  let aiFallbackMotivo = "ai_disabled";
  let aiErrorMessage: string | null = null;
  let aiIntentType: string | null = null;
  let aiNeedsReview = true;
  let aiTransaction: IntencaoTransacao | null = null;

  try {
    const historico = await listarMensagensRecentes(contexto.appUserId, 8);
    const resultadoAi = await processarMensagemComAi({
      appUserNome: contexto.appUserNome,
      mensagemAtual: text,
      historico
    });

    if (resultadoAi) {
      resposta = resultadoAi.assistantReply;
      aiUtilizada = true;
      aiIntentType = resultadoAi.intentType;
      aiNeedsReview = resultadoAi.needsReview;
      aiTransaction = resultadoAi.transaction;
      aiFallbackMotivo = "";
    } else {
      aiFallbackMotivo = config.aiConfigured ? "empty_ai_response" : "ai_not_configured";
      console.warn("[telegram-gateway] Resposta de IA indisponivel, usando fallback.", {
        appUserId: contexto.appUserId,
        telegramChatId,
        telegramUserId,
        aiConfigured: config.aiConfigured,
        aiProvider: config.aiProvider
      });
    }
  } catch (error) {
    resposta = "Mensagem recebida com seguranca. Ela ja foi salva no Firebase para o Kofre processar.";
    aiFallbackMotivo = "ai_error";
    aiErrorMessage = resumirErro(error);
    console.error("[telegram-gateway] Falha ao gerar resposta com IA.", {
      appUserId: contexto.appUserId,
      telegramChatId,
      telegramUserId,
      aiProvider: config.aiProvider,
      error
    });
  }

  await salvarEventoPendente({
    appUserId: contexto.appUserId,
    telegramChatId,
    telegramUserId,
    text,
    telegramUpdateId: updateId,
    status: aiUtilizada ? "parsed" : "pending",
    metadata: {
      aiEnabled: config.aiEnabled,
      aiConfigured: config.aiConfigured,
      aiProvider: config.aiProvider,
      aiUtilizada,
      aiFallbackMotivo: aiFallbackMotivo || null,
      aiErrorMessage,
      intentType: aiIntentType,
      needsReview: aiNeedsReview,
      transaction: aiTransaction
    }
  });

  await enviarMensagemTelegram(telegramChatId, resposta);
  await salvarMensagem({
    appUserId: contexto.appUserId,
    telegramChatId,
    telegramUserId,
    text: resposta,
    direction: "outgoing",
    status: "sent",
    source: "telegram_gateway",
    telegramUpdateId: updateId,
    metadata: {
      aiEnabled: config.aiEnabled,
      aiConfigured: config.aiConfigured,
      aiProvider: config.aiProvider,
      aiUtilizada,
      aiFallbackMotivo: aiFallbackMotivo || null,
      aiErrorMessage,
      intentType: aiIntentType,
      needsReview: aiNeedsReview,
      transaction: aiTransaction
    }
  });
}
