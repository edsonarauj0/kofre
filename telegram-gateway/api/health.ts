import type { IncomingMessage, ServerResponse } from "node:http";
import { config } from "../src/lib/config.js";

export default async function handler(_req: IncomingMessage, res: ServerResponse) {
  res.statusCode = 200;
  res.setHeader("Content-Type", "application/json");
  res.end(JSON.stringify({
    ok: true,
    service: "kofre-telegram-gateway",
    ai: {
      enabled: config.aiEnabled,
      configured: config.aiConfigured,
      provider: config.aiProvider,
      model: config.geminiModel
    }
  }));
}
