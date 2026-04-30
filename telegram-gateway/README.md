# Kofre Telegram Gateway

Serviço TypeScript pensado para deploy em Vercel, responsável por:

- receber o webhook do Telegram
- salvar mensagens e eventos no Firebase Firestore
- validar vínculo e sessão diretamente no Firebase
- gerar resposta com IA opcional no próprio gateway
- enviar respostas de volta ao Telegram

## Variáveis de ambiente

Use as chaves do arquivo [.env.example](/D:/Projetos/kofre/telegram-gateway/.env.example:1):

- `TELEGRAM_BOT_TOKEN`
- `TELEGRAM_WEBHOOK_SECRET`
- `TELEGRAM_SESSION_TTL_HOURS`
- `AI_ENABLED`
- `AI_PROVIDER`
- `GEMINI_API_KEY`
- `GEMINI_MODEL`
  - valor recomendado atual: `gemini-2.5-flash`
- `FIREBASE_PROJECT_ID`
- `FIREBASE_CLIENT_EMAIL`
- `FIREBASE_PRIVATE_KEY`

## Endpoints

- `POST /api/telegram/webhook`
- `POST /api/telegram/send`
- `GET /api/health`

## Estrutura no Firestore

- `telegram_connect_tokens/{tokenHash}`
- `telegram_links/{telegramUserId}_{chatId}`
- `telegram_users/{appUserId}`
- `telegram_users/{appUserId}/messages/{messageId}`
- `telegram_users/{appUserId}/events/{eventId}`
