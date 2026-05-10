import { obterMoedaPreferida } from "@/shared/lib/preferencias-usuario"

const localePorMoeda: Record<string, string> = {
  BRL: "pt-BR",
  USD: "en-US",
  EUR: "de-DE",
  GBP: "en-GB",
  ARS: "es-AR",
}

export function formatarMoeda(valor: number, moeda = obterMoedaPreferida()) {
  return new Intl.NumberFormat(localePorMoeda[moeda] ?? "pt-BR", {
    style: "currency",
    currency: moeda,
    maximumFractionDigits: 2,
  }).format(valor)
}

export function obterSimboloMoeda(moeda = obterMoedaPreferida()) {
  return new Intl.NumberFormat(localePorMoeda[moeda] ?? "pt-BR", {
    style: "currency",
    currency: moeda,
    minimumFractionDigits: 0,
    maximumFractionDigits: 0,
  })
    .formatToParts(0)
    .find((parte) => parte.type === "currency")?.value ?? moeda
}

export function formatarPercentual(valor: number) {
  return `${valor >= 0 ? "+" : ""}${valor.toFixed(1)}%`
}

export function formatarData(valor: string) {
  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(new Date(valor))
}

export function obterIniciais(nome: string) {
  return nome
    .split(" ")
    .filter(Boolean)
    .slice(0, 2)
    .map((parte) => parte[0]?.toUpperCase() ?? "")
    .join("")
}
