const required = (value: string | undefined, name: string) => {
  if (!value || !value.trim()) {
    throw new Error(`Variavel obrigatoria ausente: ${name}`);
  }

  return value;
};

const aiEnabled = (process.env.AI_ENABLED?.trim() || (process.env.GEMINI_API_KEY ? "true" : "false")) === "true";
const aiProvider = process.env.AI_PROVIDER?.trim() || "gemini";
const geminiApiKey = process.env.GEMINI_API_KEY?.trim() || "";

export const config = {
  telegramBotToken: required(process.env.TELEGRAM_BOT_TOKEN, "TELEGRAM_BOT_TOKEN"),
  telegramWebhookSecret: required(process.env.TELEGRAM_WEBHOOK_SECRET, "TELEGRAM_WEBHOOK_SECRET"),
  telegramSessionTtlHours: Number(process.env.TELEGRAM_SESSION_TTL_HOURS ?? "24"),
  aiEnabled,
  aiProvider,
  aiConfigured: aiEnabled && aiProvider === "gemini" && geminiApiKey.length > 0,
  geminiApiKey,
  geminiModel: process.env.GEMINI_MODEL?.trim() || "gemini-2.5-flash",
  geminiFallbackModels: (process.env.GEMINI_FALLBACK_MODELS?.trim() || "gemini-2.5-flash-lite,gemini-2.0-flash")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean),
  geminiRetryAttempts: Number(process.env.GEMINI_RETRY_ATTEMPTS ?? "2"),
  kofreBackendUrl: process.env.KOFRE_BACKEND_URL?.trim() || "",
  kofreInternalSecret: process.env.KOFRE_INTERNAL_SECRET?.trim() || "",
  firebaseProjectId: required(process.env.FIREBASE_PROJECT_ID, "FIREBASE_PROJECT_ID"),
  firebaseClientEmail: required(process.env.FIREBASE_CLIENT_EMAIL, "FIREBASE_CLIENT_EMAIL"),
  firebasePrivateKey: required(process.env.FIREBASE_PRIVATE_KEY, "FIREBASE_PRIVATE_KEY").replace(/\\n/g, "\n")
};
