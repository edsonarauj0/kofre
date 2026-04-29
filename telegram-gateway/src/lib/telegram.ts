import { config } from "./config.js";

export async function enviarMensagemTelegram(chatId: string, text: string) {
  const response = await fetch(`https://api.telegram.org/bot${config.telegramBotToken}/sendMessage`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      chat_id: chatId,
      text
    })
  });

  if (!response.ok) {
    const body = await response.text();
    throw new Error(`Falha ao enviar mensagem para o Telegram: ${response.status} ${body}`);
  }

  return response.json();
}
