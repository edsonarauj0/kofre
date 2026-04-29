import type { IncomingMessage, ServerResponse } from "node:http";

import { config } from "../../src/lib/config.js";
import { processarUpdateTelegram } from "../../src/lib/webhook-handler.js";
import type { TelegramUpdate } from "../../src/lib/types.js";

async function readJson(req: IncomingMessage) {
  const chunks: Buffer[] = [];
  for await (const chunk of req) {
    chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk));
  }

  return JSON.parse(Buffer.concat(chunks).toString("utf-8")) as TelegramUpdate;
}

export default async function handler(req: IncomingMessage & { method?: string; headers: Record<string, string | string[] | undefined> }, res: ServerResponse) {
  if (req.method !== "POST") {
    res.statusCode = 405;
    res.end("Method not allowed");
    return;
  }

  const secret = req.headers["x-telegram-bot-api-secret-token"];
  if (secret !== config.telegramWebhookSecret) {
    res.statusCode = 401;
    res.end("Unauthorized");
    return;
  }

  const update = await readJson(req);
  await processarUpdateTelegram(update);

  res.statusCode = 200;
  res.setHeader("Content-Type", "application/json");
  res.end(JSON.stringify({ ok: true }));
}
