import { config } from "./config.js";

interface GerarRespostaAiInput {
  appUserNome?: string | null
  mensagemAtual: string
  historico: Array<{
    direction: "incoming" | "outgoing"
    text: string
  }>
}

export interface IntencaoTransacao {
  tipo: "RECEITA" | "DESPESA" | null
  descricao: string | null
  valor: number | null
  moeda: "BRL"
  categoriaSugerida: string | null
  parcelas: number | null
  dataLancamento: string | null
  observacao: string | null
}

export interface ConsultaTelegram {
  metric: "balance" | "summary" | "expense_total" | "income_total" | null
  scope: "day" | "month" | "category" | "custom" | null
  dataInicio: string | null
  dataFim: string | null
  categoriaSugerida: string | null
  tipo: "RECEITA" | "DESPESA" | null
  descricao: string | null
}

export interface ResultadoProcessamentoAi {
  assistantReply: string
  intentType: "create_transaction" | "update_transaction" | "delete_transaction" | "query_balance" | "question" | "unknown"
  needsReview: boolean
  transaction: IntencaoTransacao | null
  query: ConsultaTelegram | null
}

function obterDataHojeSaoPaulo() {
  const formatter = new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Sao_Paulo",
    year: "numeric",
    month: "2-digit",
    day: "2-digit"
  });

  return formatter.format(new Date());
}

function montarPrompt(input: GerarRespostaAiInput) {
  const historico = input.historico
    .slice(-8)
    .map((item) => `${item.direction === "incoming" ? "Usuario" : "Kofre"}: ${item.text}`)
    .join("\n");
  const hoje = obterDataHojeSaoPaulo();

  return [
    "Voce e o assistente do Kofre no Telegram.",
    "Responda sempre em portugues do Brasil.",
    "Interprete a mensagem do usuario e devolva um JSON estruturado curto.",
    "Nao diga que a transacao ja foi cadastrada.",
    "Se o usuario descrever uma transacao, extraia os campos estruturados.",
    "Se faltar informacao importante, marque needsReview=true e faca no maximo uma pergunta curta em assistantReply.",
    "Use intentType=create_transaction quando o usuario quiser registrar receita ou despesa.",
    "Use intentType=update_transaction quando o usuario estiver corrigindo uma transacao recente com frases como 'corrigindo', 'na verdade', 'foi 47', 'altera para 47'.",
    "Use intentType=delete_transaction quando o usuario quiser apagar, excluir, remover ou cancelar uma transacao ja registrada.",
    "Use intentType=query_balance quando o usuario quiser consultar saldo, resumo, quanto gastou, quanto recebeu ou total por categoria/periodo.",
    "Use tipo=DESPESA para gastos e tipo=RECEITA para entradas.",
    "Use categoriaSugerida curta, como Uber, Transporte, Alimentacao, Mercado, Salario.",
    "Se parcelas nao forem citadas, use 1.",
    `Considere que a data de hoje e ${hoje}.`,
    "Se o usuario disser 'hoje', use exatamente a data de hoje.",
    "Se o usuario disser 'ontem', use a data anterior a hoje.",
    "Se o usuario nao informar data, use null em dataLancamento.",
    "Use dataLancamento em formato YYYY-MM-DD quando a data puder ser inferida com seguranca; caso contrario null.",
    "Para update_transaction e delete_transaction, preencha transaction com os filtros conhecidos mesmo que alguns campos fiquem null.",
    "Para query_balance, use transaction=null e preencha query.",
    "Em query.metric, use balance para saldo atual das contas, summary para resumo de entradas/saidas/saldo liquido em periodo, expense_total para total de despesas e income_total para total de receitas.",
    "Em query.scope, use day, month, category ou custom.",
    "Se o usuario citar categoria, loja, local ou descricao em uma consulta, preencha query.categoriaSugerida ou query.descricao quando fizer sentido.",
    "Se nao for uma mensagem de transacao nem consulta financeira, use transaction=null e query=null.",
    "Responda somente com JSON valido, sem markdown.",
    "Mantenha assistantReply curta, com no maximo 160 caracteres.",
    "Formato esperado: {\"assistantReply\":\"...\",\"intentType\":\"create_transaction|update_transaction|delete_transaction|query_balance|question|unknown\",\"needsReview\":true|false,\"transaction\":{\"tipo\":\"RECEITA|DESPESA|null\",\"descricao\":\"...\",\"valor\":0,\"moeda\":\"BRL\",\"categoriaSugerida\":\"...\",\"parcelas\":1,\"dataLancamento\":\"YYYY-MM-DD|null\",\"observacao\":\"...\"}|null,\"query\":{\"metric\":\"balance|summary|expense_total|income_total|null\",\"scope\":\"day|month|category|custom|null\",\"dataInicio\":\"YYYY-MM-DD|null\",\"dataFim\":\"YYYY-MM-DD|null\",\"categoriaSugerida\":\"...\",\"tipo\":\"RECEITA|DESPESA|null\",\"descricao\":\"...\"}|null}",
    input.appUserNome ? `Nome do usuario no Kofre: ${input.appUserNome}.` : "",
    historico ? `Historico recente:\n${historico}` : "",
    `Mensagem atual do usuario: ${input.mensagemAtual}`,
  ]
    .filter(Boolean)
    .join("\n\n");
}

function extrairTextoGemini(payload: unknown) {
  const data = payload as {
    candidates?: Array<{
      content?: {
        parts?: Array<{ text?: string }>
      }
    }>
  };

  const texto = data.candidates?.[0]?.content?.parts
    ?.map((parte) => parte.text?.trim() ?? "")
    .filter(Boolean)
    .join("\n")
    .trim();

  return texto || null;
}

function sleep(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function limparBlocosMarkdown(texto: string) {
  return texto
    .replace(/^```json\s*/i, "")
    .replace(/^```\s*/i, "")
    .replace(/\s*```$/i, "")
    .trim();
}

function extrairPrimeiroJson(texto: string) {
  const limpo = limparBlocosMarkdown(texto);
  const inicio = limpo.indexOf("{");
  const fim = limpo.lastIndexOf("}");

  if (inicio >= 0 && fim > inicio) {
    return limpo.slice(inicio, fim + 1);
  }

  return limpo;
}

function sanitizarResultado(resultado: Partial<ResultadoProcessamentoAi> | null): ResultadoProcessamentoAi | null {
  if (!resultado?.assistantReply || typeof resultado.assistantReply !== "string") {
    return null;
  }

  const intentType = resultado.intentType === "create_transaction"
    || resultado.intentType === "update_transaction"
    || resultado.intentType === "delete_transaction"
    || resultado.intentType === "query_balance"
    || resultado.intentType === "question"
    || resultado.intentType === "unknown"
    ? resultado.intentType
    : "unknown";

  const transaction = resultado.transaction
    ? {
        tipo: resultado.transaction.tipo === "RECEITA" || resultado.transaction.tipo === "DESPESA"
          ? resultado.transaction.tipo
          : null,
        descricao: typeof resultado.transaction.descricao === "string" ? resultado.transaction.descricao : null,
        valor: typeof resultado.transaction.valor === "number" && Number.isFinite(resultado.transaction.valor)
          ? resultado.transaction.valor
          : null,
        moeda: "BRL" as const,
        categoriaSugerida: typeof resultado.transaction.categoriaSugerida === "string"
          ? resultado.transaction.categoriaSugerida
          : null,
        parcelas: typeof resultado.transaction.parcelas === "number" && Number.isFinite(resultado.transaction.parcelas)
          ? Math.max(1, Math.trunc(resultado.transaction.parcelas))
          : null,
        dataLancamento: typeof resultado.transaction.dataLancamento === "string"
          ? resultado.transaction.dataLancamento
          : null,
        observacao: typeof resultado.transaction.observacao === "string"
          ? resultado.transaction.observacao
          : null
      }
    : null;

  const query = resultado.query
    ? {
        metric: resultado.query.metric === "balance"
          || resultado.query.metric === "summary"
          || resultado.query.metric === "expense_total"
          || resultado.query.metric === "income_total"
          ? resultado.query.metric
          : null,
        scope: resultado.query.scope === "day"
          || resultado.query.scope === "month"
          || resultado.query.scope === "category"
          || resultado.query.scope === "custom"
          ? resultado.query.scope
          : null,
        dataInicio: typeof resultado.query.dataInicio === "string"
          ? resultado.query.dataInicio
          : null,
        dataFim: typeof resultado.query.dataFim === "string"
          ? resultado.query.dataFim
          : null,
        categoriaSugerida: typeof resultado.query.categoriaSugerida === "string"
          ? resultado.query.categoriaSugerida
          : null,
        tipo: resultado.query.tipo === "RECEITA" || resultado.query.tipo === "DESPESA"
          ? resultado.query.tipo
          : null,
        descricao: typeof resultado.query.descricao === "string"
          ? resultado.query.descricao
          : null
      }
    : null;

  return {
    assistantReply: resultado.assistantReply.trim(),
    intentType,
    needsReview: Boolean(resultado.needsReview),
    transaction,
    query
  };
}

async function chamarGemini(model: string, prompt: string, jsonMode = true) {
  const resposta = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${config.geminiApiKey}`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        contents: [
          {
            role: "user",
            parts: [
              {
                text: prompt
              }
            ]
          }
        ],
        generationConfig: {
          temperature: 0.2,
          maxOutputTokens: 512,
          ...(jsonMode ? { responseMimeType: "application/json" } : {})
        }
      })
    }
  );

  if (!resposta.ok) {
    const body = await resposta.text();
    throw new Error(`Falha ao consultar IA Gemini no modelo ${model}: ${resposta.status} ${body}`);
  }

  const json = await resposta.json();
  return extrairTextoGemini(json);
}

export async function processarMensagemComAi(input: GerarRespostaAiInput) {
  if (!config.aiConfigured || config.aiProvider !== "gemini" || !config.geminiApiKey) {
    return null;
  }

  const prompt = montarPrompt(input);
  const modelos = [config.geminiModel, ...config.geminiFallbackModels]
    .filter(Boolean)
    .filter((model, index, array) => array.indexOf(model) === index);

  let ultimoErro: Error | null = null;
  let texto: string | null = null;
  const promptFallback = `${prompt}\n\nIMPORTANTE: devolva um unico JSON valido em uma linha, sem markdown e sem texto antes ou depois do objeto.`;

  for (const model of modelos) {
    for (let tentativa = 1; tentativa <= Math.max(1, config.geminiRetryAttempts); tentativa++) {
      try {
        texto = await chamarGemini(model, prompt, true);
        if (!texto) {
          texto = await chamarGemini(model, promptFallback, false);
        }
        if (texto) {
          break;
        }
      } catch (error) {
        ultimoErro = error instanceof Error ? error : new Error(String(error));
        const mensagem = ultimoErro.message;
        const erroTemporario = mensagem.includes(": 503 ") || mensagem.includes(": 429 ");
        const ultimaTentativaDoModelo = tentativa >= Math.max(1, config.geminiRetryAttempts);

        if (!erroTemporario || ultimaTentativaDoModelo) {
          break;
        }

        await sleep(700 * tentativa);
      }
    }

    if (texto) {
      break;
    }
  }

  if (!texto) {
    if (ultimoErro) {
      throw ultimoErro;
    }

    return null;
  }

  const resultado = JSON.parse(extrairPrimeiroJson(texto)) as Partial<ResultadoProcessamentoAi>;
  return sanitizarResultado(resultado);
}
