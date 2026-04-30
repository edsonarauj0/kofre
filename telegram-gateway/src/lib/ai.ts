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

export interface ResultadoProcessamentoAi {
  assistantReply: string
  intentType: "create_transaction" | "question" | "unknown"
  needsReview: boolean
  transaction: IntencaoTransacao | null
}

function montarPrompt(input: GerarRespostaAiInput) {
  const historico = input.historico
    .slice(-8)
    .map((item) => `${item.direction === "incoming" ? "Usuario" : "Kofre"}: ${item.text}`)
    .join("\n");

  return [
    "Voce e o assistente do Kofre no Telegram.",
    "Responda sempre em portugues do Brasil.",
    "Interprete a mensagem do usuario e devolva um JSON estruturado curto.",
    "Nao diga que a transacao ja foi cadastrada.",
    "Se o usuario descrever uma transacao, extraia os campos estruturados.",
    "Se faltar informacao importante, marque needsReview=true e faca no maximo uma pergunta curta em assistantReply.",
    "Use intentType=create_transaction quando o usuario quiser registrar receita ou despesa.",
    "Use tipo=DESPESA para gastos e tipo=RECEITA para entradas.",
    "Use categoriaSugerida curta, como Uber, Transporte, Alimentacao, Mercado, Salario.",
    "Se parcelas nao forem citadas, use 1.",
    "Use dataLancamento em formato YYYY-MM-DD quando a data puder ser inferida com seguranca; caso contrario null.",
    "Se nao for uma mensagem de transacao, use transaction=null.",
    "Responda somente com JSON valido, sem markdown.",
    "Mantenha assistantReply curta, com no maximo 160 caracteres.",
    "Formato esperado: {\"assistantReply\":\"...\",\"intentType\":\"create_transaction|question|unknown\",\"needsReview\":true|false,\"transaction\":{\"tipo\":\"RECEITA|DESPESA|null\",\"descricao\":\"...\",\"valor\":0,\"moeda\":\"BRL\",\"categoriaSugerida\":\"...\",\"parcelas\":1,\"dataLancamento\":\"YYYY-MM-DD|null\",\"observacao\":\"...\"}|null}",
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

  return {
    assistantReply: resultado.assistantReply.trim(),
    intentType,
    needsReview: Boolean(resultado.needsReview),
    transaction
  };
}

async function chamarGemini(model: string, prompt: string) {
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
          responseMimeType: "application/json"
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

  for (const model of modelos) {
    for (let tentativa = 1; tentativa <= Math.max(1, config.geminiRetryAttempts); tentativa++) {
      try {
        texto = await chamarGemini(model, prompt);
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
