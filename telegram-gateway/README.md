# Kofre Telegram Gateway

Serviço TypeScript pensado para deploy em Vercel, responsável por:

- receber o webhook do Telegram
- salvar mensagens e eventos no Firebase Firestore
- chamar o backend Java para validar vínculo e sessão
- enviar respostas de volta ao Telegram

## Variáveis de ambiente

Use as chaves do arquivo [.env.example](/D:/Projetos/kofre/telegram-gateway/.env.example:1):

- `TELEGRAM_BOT_TOKEN`
- `TELEGRAM_WEBHOOK_SECRET`
- `KOFRE_BACKEND_URL`
- `KOFRE_INTERNAL_SECRET`
- `FIREBASE_PROJECT_ID`
- `FIREBASE_CLIENT_EMAIL`
- `FIREBASE_PRIVATE_KEY`

## Endpoints

- `POST /api/telegram/webhook`
- `POST /api/telegram/send`
- `GET /api/health`

## Estrutura no Firestore

- `telegram_links/{telegramUserId}_{chatId}`
- `telegram_users/{appUserId}`
- `telegram_users/{appUserId}/messages/{messageId}`
- `telegram_users/{appUserId}/events/{eventId}`
