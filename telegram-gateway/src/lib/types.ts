export interface TelegramUpdate {
  update_id?: number
  message?: TelegramMessage
}

export interface TelegramMessage {
  message_id?: number
  text?: string
  date?: number
  chat?: {
    id?: number | string
    type?: string
  }
  from?: {
    id?: number | string
    first_name?: string
    username?: string
  }
}

export interface KofreBridgeContext {
  vinculado: boolean
  sessaoAtiva: boolean
  appUserId: string | null
  appUserNome: string | null
  telegramChatId: string | null
  telegramUserId: string | null
  sessaoExpiraEm: string | null
}

export interface KofreBridgeConnectResponse extends KofreBridgeContext {}

export interface FirebaseTelegramConnectToken {
  appUserId: string
  appUserNome: string | null
  tokenHash: string
  expiraEm: string | null
  utilizado: boolean
}

export interface TelegramSendPayload {
  appUserId?: string
  chatId?: string
  text: string
  metadata?: Record<string, unknown>
}

export interface TelegramCategorySnapshot {
  name: string
  incomeTotal: number
  expenseTotal: number
  net: number
  transactionCount: number
}

export interface TelegramPeriodSnapshot {
  reference: string
  incomeTotal: number
  expenseTotal: number
  net: number
  transactionCount: number
  categories: TelegramCategorySnapshot[]
}

export interface TelegramFinancialSnapshot {
  currentBalance: number
  today?: TelegramPeriodSnapshot | null
  month?: TelegramPeriodSnapshot | null
  updatedAt?: string | null
}
