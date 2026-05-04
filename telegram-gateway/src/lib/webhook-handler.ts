import {
  buscarContextoTelegram,
  buscarResumoFinanceiroTelegram,
  consumirTokenConexao,
  listarMensagensRecentes,
  registrarStatusSessao,
  salvarEventoPendente,
  salvarLinkTelegram,
  salvarMensagem,
  salvarMensagemNaoVinculada
} from "./firestore-telegram.js";
import { processarMensagemComAi } from "./ai.js";
import type { ConsultaTelegram, IntencaoTransacao } from "./ai.js";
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

function formatarValorBr(valor: number | null) {
  if (valor == null || Number.isNaN(valor)) {
    return "valor informado";
  }

  return `${valor.toFixed(2).replace(".", ",")} BRL`;
}

function montarRespostaTransacao(intentType: string | null, transaction: IntencaoTransacao | null) {
  if (!transaction) {
    return null;
  }

  const descricao = transaction.descricao?.trim() || "transacao recente";
  const categoria = transaction.categoriaSugerida?.trim();
  const data = transaction.dataLancamento?.trim();
  const complemento = [
    categoria && categoria.toLowerCase() !== descricao.toLowerCase() ? `em ${categoria}` : "",
    data ? `para ${data}` : ""
  ]
    .filter(Boolean)
    .join(" ");

  if (intentType === "create_transaction") {
    return `Entendido. Vou registrar ${transaction.tipo === "RECEITA" ? "uma receita" : "uma despesa"} de ${formatarValorBr(transaction.valor)} com ${descricao}${complemento ? ` ${complemento}` : ""}.`;
  }

  if (intentType === "update_transaction") {
    return `Entendido. Vou atualizar a transacao recente para ${formatarValorBr(transaction.valor)} com ${descricao}${complemento ? ` ${complemento}` : ""}.`;
  }

  if (intentType === "delete_transaction") {
    return `Entendido. Vou excluir a transacao${transaction.valor != null ? ` de ${formatarValorBr(transaction.valor)}` : ""}${transaction.descricao ? ` com ${transaction.descricao}` : ""}${complemento ? ` ${complemento}` : ""}.`;
  }

  return null;
}

function montarRespostaConsulta(query: ConsultaTelegram | null) {
  if (!query) {
    return "Entendido. Vou consultar isso no Kofre e te responder em seguida.";
  }

  const categoria = query.categoriaSugerida?.trim();
  const descricao = query.descricao?.trim();
  const alvo = categoria
    ? ` da categoria ${categoria}`
    : descricao
      ? ` sobre ${descricao}`
      : "";

  if (query.metric === "balance") {
    return `Entendido. Vou consultar seu saldo${alvo} e te responder em seguida.`;
  }

  if (query.metric === "expense_total") {
    return `Entendido. Vou consultar suas despesas${alvo} e te responder em seguida.`;
  }

  if (query.metric === "income_total") {
    return `Entendido. Vou consultar suas receitas${alvo} e te responder em seguida.`;
  }

  return `Entendido. Vou consultar seu resumo financeiro${alvo} e te responder em seguida.`;
}

function formatarMoedaBr(valor: number) {
  return new Intl.NumberFormat("pt-BR", {
    style: "currency",
    currency: "BRL"
  }).format(valor);
}

function montarRespostaConsultaPorSnapshot(query: ConsultaTelegram | null, summary: Awaited<ReturnType<typeof buscarResumoFinanceiroTelegram>>) {
  if (!query || !summary) {
    return null;
  }

  const periodo = query.scope === "day" ? summary.today : query.scope === "month" ? summary.month : null;
  if (!periodo) {
    return null;
  }

  const categoria = query.categoriaSugerida?.trim().toLowerCase();
  const categoriaResumo = categoria
    ? periodo.categories.find((item) => item.name.trim().toLowerCase() === categoria)
    : null;

  if (query.metric === "balance") {
    if (query.scope === "month") {
      return `No mes ate agora, voce tem receitas de ${formatarMoedaBr(periodo.incomeTotal)}, despesas de ${formatarMoedaBr(periodo.expenseTotal)} e saldo liquido de ${formatarMoedaBr(periodo.net)}. Seu saldo atual consolidado e ${formatarMoedaBr(summary.currentBalance)}.`;
    }

    return `Hoje voce tem receitas de ${formatarMoedaBr(periodo.incomeTotal)}, despesas de ${formatarMoedaBr(periodo.expenseTotal)} e saldo liquido de ${formatarMoedaBr(periodo.net)}. Seu saldo atual consolidado e ${formatarMoedaBr(summary.currentBalance)}.`;
  }

  if (query.metric === "expense_total") {
    if (categoriaResumo) {
      return `Suas despesas${query.scope === "day" ? " de hoje" : " do mes"} na categoria ${categoriaResumo.name} somam ${formatarMoedaBr(categoriaResumo.expenseTotal)} em ${categoriaResumo.transactionCount} transacoes.`;
    }

    return `Suas despesas${query.scope === "day" ? " de hoje" : " do mes"} somam ${formatarMoedaBr(periodo.expenseTotal)} em ${periodo.transactionCount} transacoes.`;
  }

  if (query.metric === "income_total") {
    if (categoriaResumo) {
      return `Suas receitas${query.scope === "day" ? " de hoje" : " do mes"} na categoria ${categoriaResumo.name} somam ${formatarMoedaBr(categoriaResumo.incomeTotal)} em ${categoriaResumo.transactionCount} transacoes.`;
    }

    return `Suas receitas${query.scope === "day" ? " de hoje" : " do mes"} somam ${formatarMoedaBr(periodo.incomeTotal)} em ${periodo.transactionCount} transacoes.`;
  }

  if (categoriaResumo) {
    return `Resumo${query.scope === "day" ? " de hoje" : " do mes"} para ${categoriaResumo.name}: receitas ${formatarMoedaBr(categoriaResumo.incomeTotal)}, despesas ${formatarMoedaBr(categoriaResumo.expenseTotal)} e saldo liquido ${formatarMoedaBr(categoriaResumo.net)}.`;
  }

  return `Resumo${query.scope === "day" ? " de hoje" : " do mes"}: receitas ${formatarMoedaBr(periodo.incomeTotal)}, despesas ${formatarMoedaBr(periodo.expenseTotal)} e saldo liquido ${formatarMoedaBr(periodo.net)}.`;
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
  let aiQuery: ConsultaTelegram | null = null;
  let consultaResolvidaPorSnapshot = false;

  try {
    const historico = await listarMensagensRecentes(contexto.appUserId, 8);
    const resultadoAi = await processarMensagemComAi({
      appUserNome: contexto.appUserNome,
      mensagemAtual: text,
      historico
    });

    if (resultadoAi) {
      aiUtilizada = true;
      aiIntentType = resultadoAi.intentType;
      aiNeedsReview = resultadoAi.needsReview;
      aiTransaction = resultadoAi.transaction;
      aiQuery = resultadoAi.query;
      aiFallbackMotivo = "";
      if (resultadoAi.intentType === "query_balance") {
        const resumo = await buscarResumoFinanceiroTelegram(contexto.appUserId);
        const respostaResumo = montarRespostaConsultaPorSnapshot(resultadoAi.query, resumo);
        if (respostaResumo) {
          consultaResolvidaPorSnapshot = true;
          resposta = respostaResumo;
        } else {
          resposta = montarRespostaConsulta(resultadoAi.query);
        }
      } else {
        resposta = montarRespostaTransacao(resultadoAi.intentType, resultadoAi.transaction)
          ?? resultadoAi.assistantReply;
      }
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
    status: consultaResolvidaPorSnapshot ? "resolved" : aiUtilizada ? "parsed" : "pending",
    metadata: {
      aiEnabled: config.aiEnabled,
      aiConfigured: config.aiConfigured,
      aiProvider: config.aiProvider,
      aiUtilizada,
      aiFallbackMotivo: aiFallbackMotivo || null,
      aiErrorMessage,
      intentType: aiIntentType,
      needsReview: aiNeedsReview,
      transaction: aiTransaction,
      query: aiQuery,
      resolvedFromFinancialSnapshot: consultaResolvidaPorSnapshot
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
      transaction: aiTransaction,
      query: aiQuery,
      resolvedFromFinancialSnapshot: consultaResolvidaPorSnapshot
    }
  });
}
