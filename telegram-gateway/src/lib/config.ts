const required = (value: string | undefined, name: string) => {
  if (!value || !value.trim()) {
    throw new Error(`Variavel obrigatoria ausente: ${name}`);
  }

  return value;
};

export const config = {
  telegramBotToken: required(process.env.TELEGRAM_BOT_TOKEN, "TELEGRAM_BOT_TOKEN"),
  telegramWebhookSecret: required(process.env.TELEGRAM_WEBHOOK_SECRET, "TELEGRAM_WEBHOOK_SECRET"),
  kofreBackendUrl: required(process.env.KOFRE_BACKEND_URL, "KOFRE_BACKEND_URL").replace(/\/+$/, ""),
  kofreInternalSecret: required(process.env.KOFRE_INTERNAL_SECRET, "KOFRE_INTERNAL_SECRET"),
  firebaseProjectId: required(process.env.FIREBASE_PROJECT_ID, "FIREBASE_PROJECT_ID"),
  firebaseClientEmail: required(process.env.FIREBASE_CLIENT_EMAIL, "FIREBASE_CLIENT_EMAIL"),
  firebasePrivateKey: required(process.env.FIREBASE_PRIVATE_KEY, "FIREBASE_PRIVATE_KEY").replace(/\\n/g, "\n")
};
