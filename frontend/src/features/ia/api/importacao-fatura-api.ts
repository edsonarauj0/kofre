import { garantirCsrfCookie, http } from "@/shared/lib/http"

export interface AnaliseFaturaResumoApi {
  totalItens: number
  totalSelecionados: number
  totalCategoriasNovas: number
  totalParceladasBanco: number
  totalParceladasExternas: number
  totalAvista: number
  valorSelecionado: number
  valorIgnorado: number
}

export interface AnaliseFaturaItemApi {
  id: string
  descricao: string
  valor: number
  dataLancamento: string
  dataCompraOriginal: string | null
  categoriaId: string | null
  categoriaNome: string
  categoriaNova: boolean
  grupoCategoria: string
  tipoDespesaCategoria: "FIXA" | "VARIAVEL"
  secaoOrigem: "DESPESAS" | "PARCELAMENTOS"
  tipoParcelamento: "AVISTA" | "PARCELADA_EXTERNA" | "PARCELADA_BANCO"
  parcelaAtual: number | null
  totalParcelas: number | null
  selecionado: boolean
  observacao: string | null
}

export interface AnaliseFaturaItemIgnoradoApi {
  descricao: string
  valor: number
  secaoOrigem: string
  motivo: string
}

export interface AnaliseFaturaApi {
  contaId: string
  contaNome: string
  nomeArquivo: string
  referencia: string
  cartaoFinal: string | null
  vencimento: string
  periodoInicio: string | null
  periodoFim: string | null
  totalFatura: number
  totalComprasIdentificadas: number
  provedorCategorizacao: string
  resumo: AnaliseFaturaResumoApi
  itens: AnaliseFaturaItemApi[]
  itensIgnorados: AnaliseFaturaItemIgnoradoApi[]
}

export interface ProcessarFaturaRequestApi {
  contaId: string
  referencia: string
  cartaoFinal?: string | null
  itens: AnaliseFaturaItemApi[]
}

export interface ProcessarFaturaResponseApi {
  contaId: string
  contaNome: string
  referencia: string
  totalProcessado: number
  valorTotalProcessado: number
  categoriasCriadas: number
  categoriasCriadasNomes: string[]
  transacaoIdsCriadas: string[]
}

export async function analisarFaturaCartaoApi(contaId: string, arquivo: File) {
  await garantirCsrfCookie()

  const formData = new FormData()
  formData.append("contaId", contaId)
  formData.append("arquivo", arquivo)

  const { data } = await http.post<AnaliseFaturaApi>("/faturas-cartao/analisar", formData, {
    headers: {
      "Content-Type": "multipart/form-data",
    },
    timeout: 60000,
  })

  return data
}

export async function processarFaturaCartaoApi(payload: ProcessarFaturaRequestApi) {
  await garantirCsrfCookie()

  const { data } = await http.post<ProcessarFaturaResponseApi>("/faturas-cartao/processar", payload, {
    timeout: 60000,
  })

  return data
}
