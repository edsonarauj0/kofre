import { http } from "@/shared/lib/http"
import type { Conta, TipoConta } from "@/shared/types/financeiro"

interface ContaResponseApi {
  id: string
  nome: string
  tipo: Uppercase<TipoConta>
  instituicao: string
  saldoAtual: number
}

interface CriarContaRequest {
  nome: string
  tipo: Uppercase<TipoConta>
  instituicao: string
  saldoAtual: number
}

function normalizarTipoConta(tipo: ContaResponseApi["tipo"]): TipoConta {
  return tipo.toLowerCase() as TipoConta
}

function mapearConta(conta: ContaResponseApi): Conta {
  return {
    id: conta.id,
    nome: conta.nome,
    tipo: normalizarTipoConta(conta.tipo),
    instituicao: conta.instituicao,
    saldoAtual: conta.saldoAtual,
    variacaoMensal: 0,
  }
}

export async function listarContasApi() {
  const { data } = await http.get<ContaResponseApi[]>("/contas")
  return data.map(mapearConta)
}

export async function criarContaApi(payload: CriarContaRequest) {
  const { data } = await http.post<ContaResponseApi>("/contas", payload)
  return mapearConta(data)
}
