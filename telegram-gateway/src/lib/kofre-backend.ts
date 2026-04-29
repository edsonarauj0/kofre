import { config } from "./config.js";
import type { KofreBridgeConnectResponse, KofreBridgeContext } from "./types.js";

const headers = {
  "Content-Type": "application/json",
  "X-Kofre-Internal-Secret": config.kofreInternalSecret
};

export async function conectarContaTelegram(
  token: string,
  telegramChatId: string,
  telegramUserId: string
): Promise<KofreBridgeConnectResponse> {
  const response = await fetch(`${config.kofreBackendUrl}/api/v1/telegram/bridge/connect`, {
    method: "POST",
    headers,
    body: JSON.stringify({
      token,
      telegramChatId,
      telegramUserId
    })
  });

  if (!response.ok) {
    throw new Error(`Falha ao vincular conta Kofre (${response.status})`);
  }

  return (await response.json()) as KofreBridgeConnectResponse;
}

export async function consultarContextoTelegram(
  telegramChatId: string,
  telegramUserId: string
): Promise<KofreBridgeContext> {
  const params = new URLSearchParams({
    telegramChatId,
    telegramUserId
  });

  const response = await fetch(`${config.kofreBackendUrl}/api/v1/telegram/bridge/context?${params.toString()}`, {
    method: "GET",
    headers: {
      "X-Kofre-Internal-Secret": config.kofreInternalSecret
    }
  });

  if (!response.ok) {
    throw new Error(`Falha ao consultar contexto Kofre (${response.status})`);
  }

  return (await response.json()) as KofreBridgeContext;
}
