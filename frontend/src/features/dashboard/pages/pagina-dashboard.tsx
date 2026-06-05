import * as React from "react"
import { useQuery } from "@tanstack/react-query"
import {
  Bar,
  BarChart,
  Cell,
  CartesianGrid,
  Line,
  LineChart,
  Legend,
  Pie,
  PieChart,
  ReferenceArea,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts"
import {
  IconAdjustmentsHorizontal,
  IconAlertTriangle,
  IconArrowDownRight,
  IconBulb,
  IconCalendarStats,
  IconChevronDown,
  IconChevronUp,
  IconCreditCard,
  IconEye,
  IconEyeOff,
  IconFilter,
  IconGripVertical,
  IconLayoutDashboard,
  IconPigMoney,
  IconTrendingDown,
  IconWallet,
} from "@tabler/icons-react"

import { listarContasApi } from "@/features/contas/api/contas-api"
import { useAuth } from "@/app/auth"

import {
  listarCategoriasApi,
  listarTransacoesApi,
} from "@/features/transacoes/api/transacoes-api"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card"
import { Progress } from "@/components/ui/progress"
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select"
import { cn } from "@/lib/utils"
import { LogoBanco } from "@/shared/components/logo-banco"

import {
  formatarData,
  formatarMoeda,
  formatarPercentual,
} from "@/shared/lib/formatadores"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"
import { CardMetrica } from "@/shared/components/card-metrica"

const cores = [
  "var(--color-chart-1)",
  "var(--color-chart-2)",
  "var(--color-chart-3)",
  "var(--color-chart-4)",
  "var(--color-chart-5)",
  "var(--color-primary)",
]

const CHAVE_LOCAL_STORAGE_DASHBOARD = "kofre.dashboard.widgets.v2"

type FiltroDashboard = "TODOS" | "GERAL" | "ANALISE" | "PLANEJAMENTO" | "MOVIMENTO"
type CategoriaWidget = "GERAL" | "ANALISE" | "PLANEJAMENTO" | "MOVIMENTO"
type TamanhoWidget = "P" | "M" | "G" | "XL"
type HorizonteFuturo = "3" | "6" | "12"
type WidgetId =
  | "saldo-contas"
  | "faturas-cartao"
  | "despesas-mes"
  | "parcelas-futuras"
  | "gastos-futuros"
  | "compromissos-futuros"
  | "saude-financeira"
  | "insights-projecao"
  | "evolucao-saldo"
  | "distribuicao-gastos"
  | "transacoes-recentes"
  | "metas-andamento"
  | "orcamentos"

type ConfiguracaoWidget = {
  id: WidgetId
  visivel: boolean
  tamanho: TamanhoWidget
}

type DefinicaoWidget = {
  id: WidgetId
  titulo: string
  descricao: string
  categoria: CategoriaWidget
  tamanhosDisponiveis: TamanhoWidget[]
  render: (tamanho: TamanhoWidget) => React.ReactNode
}

const filtrosDashboard: { id: FiltroDashboard; rotulo: string }[] = [
  { id: "TODOS", rotulo: "Todos" },
  { id: "GERAL", rotulo: "Geral" },
  { id: "ANALISE", rotulo: "Analise" },
  { id: "PLANEJAMENTO", rotulo: "Planejamento" },
  { id: "MOVIMENTO", rotulo: "Movimento" },
]

const configuracaoWidgetPadrao: ConfiguracaoWidget[] = [
  { id: "saldo-contas", visivel: true, tamanho: "M" },
  { id: "faturas-cartao", visivel: true, tamanho: "M" },
  { id: "despesas-mes", visivel: true, tamanho: "M" },
  { id: "parcelas-futuras", visivel: true, tamanho: "M" },
  { id: "gastos-futuros", visivel: true, tamanho: "G" },
  { id: "compromissos-futuros", visivel: true, tamanho: "M" },
  { id: "saude-financeira", visivel: true, tamanho: "M" },
  { id: "insights-projecao", visivel: true, tamanho: "G" },
  { id: "evolucao-saldo", visivel: true, tamanho: "XL" },
  { id: "distribuicao-gastos", visivel: true, tamanho: "G" },
  { id: "transacoes-recentes", visivel: true, tamanho: "G" },
  { id: "metas-andamento", visivel: true, tamanho: "G" },
  { id: "orcamentos", visivel: true, tamanho: "M" },
]

function obterDataLocal(dataIso: string) {
  const [ano, mes, dia] = dataIso.split("-").map(Number)
  return new Date(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)
}

function obterNomeMesAtual() {
  return new Intl.DateTimeFormat("pt-BR", { month: "long" }).format(new Date())
}

function obterInicioMes(data: Date) {
  return new Date(data.getFullYear(), data.getMonth(), 1)
}

function adicionarMes(data: Date, quantidade: number) {
  return new Date(data.getFullYear(), data.getMonth() + quantidade, 1)
}

function obterChaveMes(data: Date) {
  return `${data.getFullYear()}-${String(data.getMonth() + 1).padStart(2, "0")}`
}

function formatarRotuloMes(data: Date) {
  return new Intl.DateTimeFormat("pt-BR", {
    month: "short",
    year: "2-digit",
  })
    .format(data)
    .replace(".", "")
}

function calcularFluxoLiquido(valor: number, tipo: "receita" | "despesa" | "transferencia") {
  return tipo === "receita" ? valor : -valor
}

function classNameTamanhoWidget(tamanho: TamanhoWidget) {
  switch (tamanho) {
    case "P":
      return "xl:col-span-3"
    case "M":
      return "xl:col-span-4"
    case "G":
      return "xl:col-span-6"
    case "XL":
      return "xl:col-span-12"
    default:
      return "xl:col-span-4"
  }
}

function alturaGraficoLinha(tamanho: TamanhoWidget) {
  switch (tamanho) {
    case "P":
      return "h-60"
    case "M":
      return "h-72"
    case "G":
      return "h-80"
    case "XL":
      return "h-96"
    default:
      return "h-80"
  }
}

function alturaGraficoRosca(tamanho: TamanhoWidget) {
  switch (tamanho) {
    case "P":
      return "h-56"
    case "M":
      return "h-60"
    case "G":
      return "h-68"
    case "XL":
      return "h-72"
    default:
      return "h-60"
  }
}

function CardWidget({
  titulo,
  descricao,
  children,
  acoes,
}: {
  titulo: string
  descricao: string
  children: React.ReactNode
  acoes?: React.ReactNode
}) {
  return (
    <Card className="border-border/70">
      <CardHeader className="flex flex-row items-start justify-between gap-4 space-y-0">
        <div className="space-y-1">
          <CardTitle className="text-base">{titulo}</CardTitle>
          <CardDescription>{descricao}</CardDescription>
        </div>
        {acoes ? <div className="shrink-0">{acoes}</div> : null}
      </CardHeader>
      <CardContent>{children}</CardContent>
    </Card>
  )
}

export function PaginaDashboard() {
  const { nome, email } = useAuth()
  const [filtroAtivo, setFiltroAtivo] = React.useState<FiltroDashboard>("TODOS")
  const [horizonteFuturo, setHorizonteFuturo] = React.useState<HorizonteFuturo>("3")
  const [customizacaoAberta, setCustomizacaoAberta] = React.useState(false)
  const [configuracaoWidgets, setConfiguracaoWidgets] =
    React.useState<ConfiguracaoWidget[]>(configuracaoWidgetPadrao)
  const [widgetArrastandoId, setWidgetArrastandoId] = React.useState<WidgetId | null>(
    null
  )
  const [widgetAlvoId, setWidgetAlvoId] = React.useState<WidgetId | null>(null)

  const contasQuery = useQuery({
    queryKey: ["contas"],
    queryFn: listarContasApi,
  })
  const categoriasQuery = useQuery({
    queryKey: ["categorias"],
    queryFn: listarCategoriasApi,
  })
  const transacoesQuery = useQuery({
    queryKey: ["transacoes", "dashboard", contasQuery.data, categoriasQuery.data],
    queryFn: () =>
      listarTransacoesApi(categoriasQuery.data ?? [], contasQuery.data ?? []),
    enabled: Boolean(contasQuery.data && categoriasQuery.data),
  })

  const contas = contasQuery.data ?? []
  const transacoes = transacoesQuery.data ?? []

  const agora = new Date()
  const mesAtual = agora.getMonth()
  const anoAtual = agora.getFullYear()
  const nomeMesAtual = obterNomeMesAtual()
  const hoje = new Date(agora.getFullYear(), agora.getMonth(), agora.getDate())

  const transacoesDoMes = transacoes.filter((item) => {
    const data = obterDataLocal(item.data)
    return data.getMonth() === mesAtual && data.getFullYear() === anoAtual
  })

  // gastosPorCategoria calculado a partir das transacoes reais do mes
  const gastosPorCategoria = React.useMemo(() => {
    const totalDespesas = transacoesDoMes
      .filter((item) => item.tipo === "despesa")
      .reduce((total, item) => total + item.valor, 0)

    const porCategoria = new Map<string, number>()
    transacoesDoMes
      .filter((item) => item.tipo === "despesa")
      .forEach((item) => {
        const cat = item.categoria || "Sem categoria"
        porCategoria.set(cat, (porCategoria.get(cat) ?? 0) + item.valor)
      })

    return Array.from(porCategoria.entries())
      .map(([categoria, valor]) => ({
        categoria,
        valor,
        percentual: totalDespesas > 0 ? Math.round((valor / totalDespesas) * 100) : 0,
      }))
      .sort((a, b) => b.valor - a.valor)
  }, [transacoesDoMes])

  // serieMensal calculada a partir de transacoes reais (agrupadas por mes)
  const serieMensal = React.useMemo(() => {
    const agrupado = new Map<string, { mes: string; saldo: number; receitas: number; despesas: number }>()
    transacoes.forEach((item) => {
      const [ano, mesNum] = item.data.split("-").map(Number)
      if (!ano || !mesNum) return
      const chave = `${ano}-${String(mesNum).padStart(2, "0")}`
      const rotulo = new Intl.DateTimeFormat("pt-BR", { month: "short" })
        .format(new Date(ano, mesNum - 1, 1))
        .replace(".", "")
      const atual = agrupado.get(chave) ?? { mes: rotulo, saldo: 0, receitas: 0, despesas: 0 }
      if (item.tipo === "receita") {
        atual.receitas += item.valor
        atual.saldo += item.valor
      } else if (item.tipo === "despesa") {
        atual.despesas += item.valor
        atual.saldo -= item.valor
      }
      agrupado.set(chave, atual)
    })
    return Array.from(agrupado.entries())
      .sort((a, b) => a[0].localeCompare(b[0]))
      .map(([, v]) => v)
      .slice(-12)
  }, [transacoes])

  // saude calculada a partir de dados reais
  const saude = React.useMemo(() => {
    const totalReceitas = transacoesDoMes
      .filter((item) => item.tipo === "receita")
      .reduce((total, item) => total + item.valor, 0)
    const totalDespesas = transacoesDoMes
      .filter((item) => item.tipo === "despesa")
      .reduce((total, item) => total + item.valor, 0)

    if (totalReceitas === 0 && totalDespesas === 0) {
      return {
        pontuacao: 0,
        nivel: "atencao" as const,
        resumo: "Nenhum dado financeiro registrado neste mes.",
      }
    }

    const taxaPoupanca = totalReceitas > 0
      ? ((totalReceitas - totalDespesas) / totalReceitas) * 100
      : -100

    let pontuacao: number
    let nivel: "excelente" | "boa" | "atencao"
    let resumo: string

    if (taxaPoupanca >= 20) {
      pontuacao = Math.min(100, Math.round(60 + taxaPoupanca))
      nivel = "excelente"
      resumo = `Excelente controle financeiro. Voce esta poupando ${taxaPoupanca.toFixed(0)}% da receita.`
    } else if (taxaPoupanca >= 0) {
      pontuacao = Math.round(40 + taxaPoupanca)
      nivel = "boa"
      resumo = `Fluxo positivo no mes. Margem de ${taxaPoupanca.toFixed(0)}% entre receita e despesa.`
    } else {
      pontuacao = Math.max(0, Math.round(40 + taxaPoupanca))
      nivel = "atencao"
      resumo = `Despesas superam as receitas em ${Math.abs(taxaPoupanca).toFixed(0)}%. Revise os gastos.`
    }

    return { pontuacao, nivel, resumo }
  }, [transacoesDoMes])

  // metas e orcamentos: arrays vazios (sem API dedicada ainda)
  const metas: Array<{ id: string; nome: string; valorAlvo: number; valorAtual: number; prazo: string; contribuicaoMensal: number; conta: string; status: "no-prazo" | "atencao" | "concluida" }> = []
  const orcamentos: Array<{ id: string; categoria: string; planejado: number; realizado: number; alerta: 50 | 80 | 100 }> = []

  // Calcula faturas de cartao a partir das contas do tipo cartao_credito
  // e das despesas do mes registradas nelas.
  const cartoes = React.useMemo(() => {
    const contasCartao = contas.filter((conta) => conta.tipo === "cartao_credito")
    return contasCartao.map((conta) => {
      const faturaAtual = transacoesDoMes
        .filter((item) => item.contaId === conta.id && item.tipo === "despesa")
        .reduce((total, item) => total + item.valor, 0)
      return {
        id: conta.id,
        nome: conta.nome,
        bandeira: conta.instituicao,
        // saldoAtual no cartao representa o limite disponivel retornado pelo backend.
        // Como nao temos campo dedicado, usamos o valor absoluto.
        limite: Math.abs(conta.saldoAtual),
        faturaAtual,
      }
    })
  }, [contas, transacoesDoMes])

  const receitas = transacoesDoMes
    .filter((item) => item.tipo === "receita")
    .reduce((total, item) => total + item.valor, 0)
  const despesas = transacoesDoMes
    .filter((item) => item.tipo === "despesa")
    .reduce((total, item) => total + item.valor, 0)
  const saldo = receitas - despesas
  const saldoEmConta = contas.reduce((total, conta) => total + conta.saldoAtual, 0)
  const totalFaturas = cartoes.reduce((total, cartao) => total + cartao.faturaAtual, 0)
  const maiorCategoria = [...gastosPorCategoria].sort((a, b) => b.valor - a.valor)[0]
  const contaMaiorSaldo = [...contas].sort((a, b) => b.saldoAtual - a.saldoAtual)[0]
  const maiorFatura = [...cartoes].sort((a, b) => b.faturaAtual - a.faturaAtual)[0]
  const parcelasFuturas = transacoes
    .filter((item) => item.parcelada && obterDataLocal(item.data).getTime() > hoje.getTime())
    .sort((a, b) => obterDataLocal(a.data).getTime() - obterDataLocal(b.data).getTime())
  const totalParcelasFuturas = parcelasFuturas.reduce((total, item) => total + item.valor, 0)
  const quantidadeMesesFuturos = Number(horizonteFuturo)

  const serieEvolucao = React.useMemo(() => {
    const baseHistorica = serieMensal.slice(-12)
    if (baseHistorica.length === 0) {
      return []
    }

    const mesAtualBase = obterInicioMes(new Date(anoAtual, mesAtual, 1))
    const primeiroMesHistorico = adicionarMes(
      mesAtualBase,
      -(baseHistorica.length - 1)
    )

    const historico = baseHistorica.map((item, indice) => {
      const dataMes = adicionarMes(primeiroMesHistorico, indice)
      return {
        chave: obterChaveMes(dataMes),
        dataMes,
        mes: formatarRotuloMes(dataMes),
        saldoHistorico:
          indice === baseHistorica.length - 1 && transacoesQuery.data
            ? saldoEmConta
            : item.saldo,
        saldoProjetado: null as number | null,
        receitas: item.receitas,
        despesas: item.despesas,
        futuro: false,
      }
    })

    const movimentosFuturos = new Map<
      string,
      { receitas: number; despesas: number; liquido: number }
    >()

    transacoes
      .filter((item) => obterInicioMes(obterDataLocal(item.data)).getTime() > mesAtualBase.getTime())
      .forEach((item) => {
        const dataMes = obterInicioMes(obterDataLocal(item.data))
        const chaveMes = obterChaveMes(dataMes)
        const acumulado = movimentosFuturos.get(chaveMes) ?? {
          receitas: 0,
          despesas: 0,
          liquido: 0,
        }

        const liquido = calcularFluxoLiquido(item.valor, item.tipo)
        movimentosFuturos.set(chaveMes, {
          receitas:
            item.tipo === "receita" ? acumulado.receitas + item.valor : acumulado.receitas,
          despesas:
            item.tipo !== "receita" ? acumulado.despesas + item.valor : acumulado.despesas,
          liquido: acumulado.liquido + liquido,
        })
      })

    let saldoProjetado = historico.at(-1)?.saldoHistorico ?? saldoEmConta
    const futuros = Array.from({ length: quantidadeMesesFuturos }, (_, indice) => {
      const dataMes = adicionarMes(mesAtualBase, indice + 1)
      const chaveMes = obterChaveMes(dataMes)
      const movimentoMes = movimentosFuturos.get(chaveMes) ?? {
        receitas: 0,
        despesas: 0,
        liquido: 0,
      }

      saldoProjetado += movimentoMes.liquido

      return {
        chave: chaveMes,
        dataMes,
        mes: formatarRotuloMes(dataMes),
        saldoHistorico: null as number | null,
        saldoProjetado,
        receitas: movimentoMes.receitas,
        despesas: movimentoMes.despesas,
        futuro: true,
      }
    })

    if (historico.length > 0) {
      historico[historico.length - 1] = {
        ...historico[historico.length - 1],
        saldoProjetado: historico[historico.length - 1].saldoHistorico,
      }
    }

    return [...historico, ...futuros]
  }, [
    anoAtual,
    mesAtual,
    quantidadeMesesFuturos,
    saldoEmConta,
    serieMensal,
    transacoes,
    transacoesQuery.data,
  ])

  const mesesFuturosNoGrafico = serieEvolucao.filter((item) => item.futuro)
  const ultimoPontoHistorico =
    [...serieEvolucao].reverse().find((item) => !item.futuro) ?? null
  const saldoProjetadoFinal =
    mesesFuturosNoGrafico.at(-1)?.saldoProjetado ?? ultimoPontoHistorico?.saldoHistorico ?? saldoEmConta
  const melhorMesHistorico =
    serieEvolucao
      .filter((item) => !item.futuro)
      .reduce<(typeof serieEvolucao)[number] | null>(
        (melhor, atual) =>
          !melhor || (atual.saldoHistorico ?? 0) > (melhor.saldoHistorico ?? 0)
            ? atual
            : melhor,
        null
      ) ?? ultimoPontoHistorico
  const tendenciaProjetada =
    saldoProjetadoFinal > (ultimoPontoHistorico?.saldoHistorico ?? saldoEmConta)
      ? "Alta prevista"
      : saldoProjetadoFinal < (ultimoPontoHistorico?.saldoHistorico ?? saldoEmConta)
        ? "Pressao futura"
        : "Estabilidade"

  const parcelasAgrupadasPorMes = React.useMemo(() => {
    const agrupadas = new Map<string, { mes: string; valor: number; quantidade: number }>()
    parcelasFuturas.forEach((item) => {
      const dataMes = obterInicioMes(obterDataLocal(item.data))
      const chaveMes = obterChaveMes(dataMes)
      const acumulado = agrupadas.get(chaveMes) ?? {
        mes: formatarRotuloMes(dataMes),
        valor: 0,
        quantidade: 0,
      }

      agrupadas.set(chaveMes, {
        mes: formatarRotuloMes(dataMes),
        valor: acumulado.valor + item.valor,
        quantidade: acumulado.quantidade + 1,
      })
    })

    return Array.from(agrupadas.values()).slice(0, quantidadeMesesFuturos)
  }, [parcelasFuturas, quantidadeMesesFuturos])

  const movimentosFuturosPorMes = React.useMemo(() => {
    const base = Array.from({ length: quantidadeMesesFuturos }, (_, indice) => {
      const dataMes = adicionarMes(obterInicioMes(hoje), indice + 1)
      return {
        chave: obterChaveMes(dataMes),
        dataMes,
        mes: formatarRotuloMes(dataMes),
        receitas: 0,
        despesas: 0,
        liquido: 0,
        parcelas: 0,
        lancamentos: 0,
        categorias: new Map<string, number>(),
      }
    })

    const mapa = new Map(base.map((item) => [item.chave, item]))

    transacoes
      .filter((item) => obterInicioMes(obterDataLocal(item.data)).getTime() > obterInicioMes(hoje).getTime())
      .forEach((item) => {
        const dataMes = obterInicioMes(obterDataLocal(item.data))
        const chaveMes = obterChaveMes(dataMes)
        const alvo = mapa.get(chaveMes)

        if (!alvo) {
          return
        }

        alvo.lancamentos += 1
        alvo.liquido += calcularFluxoLiquido(item.valor, item.tipo)
        if (item.tipo === "receita") {
          alvo.receitas += item.valor
        } else {
          alvo.despesas += item.valor
        }
        if (item.parcelada) {
          alvo.parcelas += 1
        }

        const chaveCategoria = item.categoria || "Sem categoria"
        alvo.categorias.set(
          chaveCategoria,
          (alvo.categorias.get(chaveCategoria) ?? 0) + item.valor
        )
      })

    return base.map((item) => {
      const maiorCategoria =
        Array.from(item.categorias.entries()).sort((a, b) => b[1] - a[1])[0] ?? null

      return {
        mes: item.mes,
        receitas: item.receitas,
        despesas: item.despesas,
        liquido: item.liquido,
        parcelas: item.parcelas,
        lancamentos: item.lancamentos,
        maiorCategoria: maiorCategoria?.[0] ?? "Sem compromisso",
        valorMaiorCategoria: maiorCategoria?.[1] ?? 0,
      }
    })
  }, [hoje, quantidadeMesesFuturos, transacoes])

  const mesMaiorPressaoFutura =
    movimentosFuturosPorMes.reduce<(typeof movimentosFuturosPorMes)[number] | null>(
      (maior, atual) => (!maior || atual.despesas > maior.despesas ? atual : maior),
      null
    ) ?? null

  const proximoMesProjetado = movimentosFuturosPorMes[0] ?? null

  const insightsProjecao = React.useMemo(() => {
    const lista: Array<{
      id: string
      nivel: "positivo" | "atencao" | "critico"
      titulo: string
      descricao: string
    }> = []

    if (proximoMesProjetado && proximoMesProjetado.despesas > 0) {
      const diferenca = proximoMesProjetado.despesas - despesas
      lista.push({
        id: "proximo-mes",
        nivel: diferenca > 0 ? "atencao" : "positivo",
        titulo:
          diferenca > 0
            ? "Proximo mes mais carregado"
            : "Proximo mes sob controle",
        descricao:
          diferenca > 0
            ? `O proximo mes projeta ${formatarMoeda(proximoMesProjetado.despesas)}, ${formatarMoeda(
                Math.abs(diferenca)
              )} acima das despesas do mes atual.`
            : `O proximo mes projeta ${formatarMoeda(proximoMesProjetado.despesas)}, abaixo do gasto atual em ${formatarMoeda(
                Math.abs(diferenca)
              )}.`,
      })
    }

    if (mesMaiorPressaoFutura && mesMaiorPressaoFutura.despesas > 0) {
      lista.push({
        id: "mes-pressao",
        nivel: mesMaiorPressaoFutura.despesas > despesas ? "critico" : "atencao",
        titulo: `Maior pressao em ${mesMaiorPressaoFutura.mes}`,
        descricao: `${mesMaiorPressaoFutura.mes} concentra ${formatarMoeda(
          mesMaiorPressaoFutura.despesas
        )} em saidas, com destaque para ${mesMaiorPressaoFutura.maiorCategoria}.`,
      })
    }

    if (saldoProjetadoFinal < (ultimoPontoHistorico?.saldoHistorico ?? saldoEmConta)) {
      lista.push({
        id: "queda-saldo",
        nivel: "critico",
        titulo: "Saldo projetado em queda",
        descricao: `No horizonte selecionado, o saldo projetado cai para ${formatarMoeda(
          saldoProjetadoFinal
        )}. Vale revisar parcelas e compromissos dos proximos meses.`,
      })
    }

    const mesSemReceita = movimentosFuturosPorMes.find(
      (item) => item.receitas === 0 && item.despesas > 0
    )
    if (mesSemReceita) {
      lista.push({
        id: "sem-receita",
        nivel: "atencao",
        titulo: `${mesSemReceita.mes} sem receita prevista`,
        descricao: `Ha ${formatarMoeda(
          mesSemReceita.despesas
        )} em gastos previstos sem entrada mapeada no mesmo mes.`,
      })
    }

    if (lista.length === 0) {
      return [
        {
          id: "equilibrio",
          nivel: "positivo" as const,
          titulo: "Cenario futuro equilibrado",
          descricao:
            "Os proximos meses nao mostram concentracao forte de gastos nem pressao relevante sobre o saldo projetado.",
        },
      ]
    }

    return lista.slice(0, 4)
  }, [
    despesas,
    mesMaiorPressaoFutura,
    movimentosFuturosPorMes,
    proximoMesProjetado,
    saldoEmConta,
    saldoProjetadoFinal,
    ultimoPontoHistorico?.saldoHistorico,
  ])

  React.useEffect(() => {
    if (typeof window === "undefined") {
      return
    }

    const salvo = window.localStorage.getItem(CHAVE_LOCAL_STORAGE_DASHBOARD)
    if (!salvo) {
      return
    }

    try {
      const configuracaoSalva = JSON.parse(salvo) as Array<
        Partial<ConfiguracaoWidget> & { id?: string; visivel?: boolean }
      >

      if (!Array.isArray(configuracaoSalva)) {
        return
      }

      const normalizada = configuracaoWidgetPadrao.map((padrao) => {
        const salvoDoWidget = configuracaoSalva.find((item) => item.id === padrao.id)
        return {
          ...padrao,
          visivel: salvoDoWidget?.visivel ?? padrao.visivel,
          tamanho:
            salvoDoWidget?.tamanho &&
            ["P", "M", "G", "XL"].includes(salvoDoWidget.tamanho)
              ? (salvoDoWidget.tamanho as TamanhoWidget)
              : padrao.tamanho,
        }
      })

      setConfiguracaoWidgets(normalizada)
    } catch {
      // Mantem o layout padrao quando o cache local estiver invalido.
    }
  }, [])

  React.useEffect(() => {
    if (typeof window === "undefined") {
      return
    }

    window.localStorage.setItem(
      CHAVE_LOCAL_STORAGE_DASHBOARD,
      JSON.stringify(configuracaoWidgets)
    )
  }, [configuracaoWidgets])

  const atualizarWidget = (
    widgetId: WidgetId,
    atualizador: (atual: ConfiguracaoWidget) => ConfiguracaoWidget
  ) => {
    setConfiguracaoWidgets((atual) =>
      atual.map((item) => (item.id === widgetId ? atualizador(item) : item))
    )
  }

  const moverWidget = (widgetId: WidgetId, direcao: "CIMA" | "BAIXO") => {
    setConfiguracaoWidgets((atual) => {
      const indiceAtual = atual.findIndex((item) => item.id === widgetId)
      if (indiceAtual < 0) {
        return atual
      }

      const novoIndice = direcao === "CIMA" ? indiceAtual - 1 : indiceAtual + 1
      if (novoIndice < 0 || novoIndice >= atual.length) {
        return atual
      }

      const copia = [...atual]
      const [item] = copia.splice(indiceAtual, 1)
      copia.splice(novoIndice, 0, item)
      return copia
    })
  }

  const reordenarWidgetPorDrag = (origemId: WidgetId, destinoId: WidgetId) => {
    if (origemId === destinoId) {
      return
    }

    setConfiguracaoWidgets((atual) => {
      const origemIndice = atual.findIndex((item) => item.id === origemId)
      const destinoIndice = atual.findIndex((item) => item.id === destinoId)

      if (origemIndice < 0 || destinoIndice < 0) {
        return atual
      }

      const copia = [...atual]
      const [item] = copia.splice(origemIndice, 1)
      copia.splice(destinoIndice, 0, item)
      return copia
    })
  }

  const iniciarDragWidget = (
    event: React.DragEvent<HTMLButtonElement>,
    widgetId: WidgetId
  ) => {
    setWidgetArrastandoId(widgetId)
    setWidgetAlvoId(widgetId)
    event.dataTransfer.effectAllowed = "move"
    event.dataTransfer.setData("text/plain", widgetId)
  }

  const arrastarSobreWidget = (
    event: React.DragEvent<HTMLDivElement>,
    widgetId: WidgetId
  ) => {
    if (!customizacaoAberta || !widgetArrastandoId) {
      return
    }

    event.preventDefault()
    event.dataTransfer.dropEffect = "move"

    if (widgetAlvoId !== widgetId) {
      setWidgetAlvoId(widgetId)
    }
  }

  const soltarWidget = (event: React.DragEvent<HTMLDivElement>, widgetId: WidgetId) => {
    if (!customizacaoAberta || !widgetArrastandoId) {
      return
    }

    event.preventDefault()
    reordenarWidgetPorDrag(widgetArrastandoId, widgetId)
    setWidgetArrastandoId(null)
    setWidgetAlvoId(null)
  }

  const finalizarDragWidget = () => {
    setWidgetArrastandoId(null)
    setWidgetAlvoId(null)
  }

  const definicoesWidgets: Record<WidgetId, DefinicaoWidget> = {
    "saldo-contas": {
      id: "saldo-contas",
      titulo: "Saldo em contas",
      descricao: "Posicao consolidada nas contas conectadas",
      categoria: "GERAL",
      tamanhosDisponiveis: ["P", "M", "G"],
      render: () => (
        <CardMetrica
          titulo="Saldo em contas"
          valor={formatarMoeda(saldoEmConta)}
          apoio={`${contas.length} contas ativas com saldo consolidado`}
          tendencia={formatarPercentual(8.4)}
          icone={<IconWallet className="size-5" />}
          itens={[
            {
              rotulo: "Maior saldo",
              valor: contaMaiorSaldo
                ? formatarMoeda(contaMaiorSaldo.saldoAtual)
                : "R$ 0,00",
            },
            {
              rotulo: "Instituicoes",
              valor: `${new Set(contas.map((conta) => conta.instituicao)).size}`,
            },
          ]}
        />
      ),
    },
    "faturas-cartao": {
      id: "faturas-cartao",
      titulo: "Faturas de cartao",
      descricao: "Limite e valor comprometido nos cartoes",
      categoria: "GERAL",
      tamanhosDisponiveis: ["P", "M", "G"],
      render: () => (
        <CardMetrica
          titulo="Faturas de cartao"
          valor={formatarMoeda(totalFaturas)}
          apoio={
            cartoes.length > 0
              ? `${cartoes.length} ${cartoes.length === 1 ? "cartao monitorado" : "cartoes monitorados"} neste ciclo`
              : "Nenhum cartao de credito cadastrado"
          }
          tendencia={`${cartoes.filter((cartao) => cartao.faturaAtual > 0).length} com gastos no mes`}
          icone={<IconCreditCard className="size-5" />}
          itens={[
            {
              rotulo: "Maior fatura",
              valor: maiorFatura ? formatarMoeda(maiorFatura.faturaAtual) : "R$ 0,00",
            },
            {
              rotulo: "Cartao com mais gastos",
              valor: maiorFatura ? maiorFatura.nome : "-",
            },
          ]}
        />
      ),
    },
    "despesas-mes": {
      id: "despesas-mes",
      titulo: "Despesas do mes",
      descricao: "Saidas registradas no periodo corrente",
      categoria: "MOVIMENTO",
      tamanhosDisponiveis: ["P", "M", "G"],
      render: () => (
        <CardMetrica
          titulo="Despesas do mes"
          valor={formatarMoeda(despesas)}
          apoio={`Saidas confirmadas em ${nomeMesAtual}`}
          tendencia={formatarPercentual(-4.2)}
          icone={<IconArrowDownRight className="size-5" />}
          itens={[
            { rotulo: "Receitas do mes", valor: formatarMoeda(receitas) },
            { rotulo: "Saldo liquido", valor: formatarMoeda(saldo) },
          ]}
        />
      ),
    },
    "parcelas-futuras": {
      id: "parcelas-futuras",
      titulo: "Parcelas futuras",
      descricao: "Compromissos parcelados que ainda vao entrar",
      categoria: "MOVIMENTO",
      tamanhosDisponiveis: ["M", "G", "XL"],
      render: () => (
        <CardWidget
          titulo="Parcelas futuras"
          descricao="Visibilidade das proximas parcelas previstas para os meses seguintes."
          acoes={
            <div className="flex items-center gap-2">
              <Badge variant="outline">{parcelasFuturas.length} lancamentos</Badge>
              <Badge variant="secondary">{horizonteFuturo} meses</Badge>
            </div>
          }
        >
          <div className="mb-4 grid gap-3 md:grid-cols-2">
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Total futuro</p>
              <p className="mt-1 text-lg font-semibold">
                {formatarMoeda(totalParcelasFuturas)}
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Proxima parcela</p>
              <p className="mt-1 text-lg font-semibold">
                {parcelasFuturas[0] ? formatarData(parcelasFuturas[0].data) : "-"}
              </p>
            </div>
          </div>

          {parcelasAgrupadasPorMes.length > 0 ? (
            <div className="mb-4 grid gap-3 md:grid-cols-3">
              {parcelasAgrupadasPorMes.map((item) => (
                <div key={item.mes} className="border border-border/60 bg-background p-3">
                  <p className="text-xs text-muted-foreground">{item.mes}</p>
                  <p className="mt-1 text-base font-semibold">{formatarMoeda(item.valor)}</p>
                  <p className="text-xs text-muted-foreground">
                    {item.quantidade} parcela(s)
                  </p>
                </div>
              ))}
            </div>
          ) : null}

          {parcelasFuturas.length === 0 ? (
            <div className="border border-border/60 bg-muted/10 p-4 text-sm text-muted-foreground">
              Nenhuma parcela futura identificada para o perfil atual.
            </div>
          ) : (
            <div className="space-y-3">
              {parcelasFuturas.slice(0, 6).map((item) => (
                <div
                  key={item.id}
                  className="flex items-center justify-between gap-3 border border-border/60 px-4 py-3"
                >
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium">{item.descricao}</p>
                    <p className="text-xs text-muted-foreground">
                      {item.parcelaNumero}/{item.parcelaTotal} • {formatarData(item.data)} •{" "}
                      {item.conta}
                    </p>
                  </div>
                  <span className="text-sm font-semibold">
                    {formatarMoeda(item.valor)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </CardWidget>
      ),
    },
    "gastos-futuros": {
      id: "gastos-futuros",
      titulo: "Gastos futuros por mes",
      descricao: "Saidas e entradas previstas no horizonte selecionado",
      categoria: "MOVIMENTO",
      tamanhosDisponiveis: ["G", "XL"],
      render: (tamanho) => (
        <CardWidget
          titulo="Gastos futuros por mes"
          descricao="Comparacao entre despesas e receitas ja previstas para os proximos meses."
          acoes={
            <Select
              value={horizonteFuturo}
              onValueChange={(valor) => setHorizonteFuturo(valor as HorizonteFuturo)}
            >
              <SelectTrigger className="h-8 w-[124px]">
                <SelectValue placeholder="Horizonte" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="3">+3 meses</SelectItem>
                <SelectItem value="6">+6 meses</SelectItem>
                <SelectItem value="12">+12 meses</SelectItem>
              </SelectContent>
            </Select>
          }
        >
          <div className="mb-4 grid gap-3 md:grid-cols-3">
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Mes mais pressionado</p>
              <p className="mt-1 text-lg font-semibold">
                {mesMaiorPressaoFutura?.mes ?? "-"}
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Maior gasto previsto</p>
              <p className="mt-1 text-lg font-semibold">
                {formatarMoeda(mesMaiorPressaoFutura?.despesas ?? 0)}
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Top categoria futura</p>
              <p className="mt-1 text-lg font-semibold">
                {mesMaiorPressaoFutura?.maiorCategoria ?? "Sem dados"}
              </p>
            </div>
          </div>
          <div className={alturaGraficoLinha(tamanho)}>
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={movimentosFuturosPorMes} margin={{ top: 8, right: 12, bottom: 8, left: 0 }}>
                <CartesianGrid vertical={false} strokeDasharray="3 3" className="stroke-border/60" />
                <XAxis dataKey="mes" tickLine={false} axisLine={false} />
                <YAxis tickLine={false} axisLine={false} />
                <Tooltip />
                <Legend />
                <Bar dataKey="despesas" name="Despesas" fill="var(--color-chart-3)" radius={[4, 4, 0, 0]} />
                <Bar dataKey="receitas" name="Receitas" fill="var(--color-chart-2)" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </CardWidget>
      ),
    },
    "compromissos-futuros": {
      id: "compromissos-futuros",
      titulo: "Compromissos futuros",
      descricao: "Meses com concentracao de parcelas e saidas previstas",
      categoria: "MOVIMENTO",
      tamanhosDisponiveis: ["M", "G", "XL"],
      render: () => (
        <CardWidget
          titulo="Compromissos futuros"
          descricao="Resumo rapido dos meses mais carregados no seu horizonte."
          acoes={<Badge variant="outline">{horizonteFuturo} meses</Badge>}
        >
          <div className="space-y-3">
            {movimentosFuturosPorMes.map((item) => (
              <div key={item.mes} className="border border-border/60 p-3">
                <div className="flex items-center justify-between gap-3">
                  <div>
                    <p className="text-sm font-medium">{item.mes}</p>
                    <p className="text-xs text-muted-foreground">
                      {item.lancamentos} lancamento(s) • {item.parcelas} parcela(s)
                    </p>
                  </div>
                  <span className="text-sm font-semibold">
                    {formatarMoeda(item.despesas)}
                  </span>
                </div>
                <div className="mt-3 grid gap-2 md:grid-cols-2">
                  <div className="border border-border/60 bg-background px-3 py-2">
                    <p className="text-[11px] text-muted-foreground uppercase">Maior categoria</p>
                    <p className="mt-1 text-sm font-medium">{item.maiorCategoria}</p>
                  </div>
                  <div className="border border-border/60 bg-background px-3 py-2">
                    <p className="text-[11px] text-muted-foreground uppercase">Liquido do mes</p>
                    <p className="mt-1 text-sm font-medium">{formatarMoeda(item.liquido)}</p>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </CardWidget>
      ),
    },
    "saude-financeira": {
      id: "saude-financeira",
      titulo: "Saude financeira",
      descricao: "Leitura geral do equilibrio do periodo",
      categoria: "ANALISE",
      tamanhosDisponiveis: ["P", "M", "G"],
      render: () => (
        <CardMetrica
          titulo="Saude financeira"
          valor={`${saude.pontuacao}/100`}
          apoio={saude.resumo}
          tendencia={saude.nivel}
          icone={<IconPigMoney className="size-5" />}
          itens={[
            {
              rotulo: "Categoria dominante",
              valor: maiorCategoria?.categoria ?? "Sem dados",
            },
            {
              rotulo: "Gasto dominante",
              valor: maiorCategoria ? formatarMoeda(maiorCategoria.valor) : "R$ 0,00",
            },
          ]}
        />
      ),
    },
    "insights-projecao": {
      id: "insights-projecao",
      titulo: "Insights futuros",
      descricao: "Leituras acionaveis a partir dos proximos meses",
      categoria: "ANALISE",
      tamanhosDisponiveis: ["M", "G", "XL"],
      render: () => (
        <CardWidget
          titulo="Insights futuros"
          descricao="Alertas e oportunidades com base no saldo projetado e nos compromissos futuros."
          acoes={<Badge variant="secondary">{insightsProjecao.length} insights</Badge>}
        >
          <div className="space-y-3">
            {insightsProjecao.map((insight) => (
              <div key={insight.id} className="border border-border/60 p-4">
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-start gap-3">
                    <div className="border border-border/70 bg-muted/20 p-2 text-muted-foreground">
                      {insight.nivel === "critico" ? (
                        <IconAlertTriangle className="size-4" />
                      ) : insight.nivel === "atencao" ? (
                        <IconTrendingDown className="size-4" />
                      ) : (
                        <IconBulb className="size-4" />
                      )}
                    </div>
                    <div>
                      <p className="text-sm font-semibold">{insight.titulo}</p>
                      <p className="mt-1 text-sm text-muted-foreground">
                        {insight.descricao}
                      </p>
                    </div>
                  </div>
                  <Badge
                    variant={
                      insight.nivel === "critico"
                        ? "destructive"
                        : insight.nivel === "atencao"
                          ? "outline"
                          : "secondary"
                    }
                  >
                    {insight.nivel}
                  </Badge>
                </div>
              </div>
            ))}
          </div>
        </CardWidget>
      ),
    },
    "evolucao-saldo": {
      id: "evolucao-saldo",
      titulo: "Evolucao do saldo",
      descricao: "Ultimos 12 meses com leitura de tendencia",
      categoria: "ANALISE",
      tamanhosDisponiveis: ["G", "XL"],
      render: (tamanho) => (
        <CardWidget
          titulo="Evolucao do saldo"
          descricao="Historico recente com projecao futura baseada nos lancamentos ja previstos."
          acoes={
            <div className="flex items-center gap-2">
              <Badge variant="secondary">12 + {horizonteFuturo} meses</Badge>
              <Select
                value={horizonteFuturo}
                onValueChange={(valor) => setHorizonteFuturo(valor as HorizonteFuturo)}
              >
                <SelectTrigger className="h-8 w-[124px]">
                  <SelectValue placeholder="Horizonte" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="3">+3 meses</SelectItem>
                  <SelectItem value="6">+6 meses</SelectItem>
                  <SelectItem value="12">+12 meses</SelectItem>
                </SelectContent>
              </Select>
            </div>
          }
        >
          <div className="mb-4 grid gap-3 md:grid-cols-3">
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Saldo atual</p>
              <p className="mt-1 text-lg font-semibold">
                {formatarMoeda(ultimoPontoHistorico?.saldoHistorico ?? saldoEmConta)}
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Melhor mes</p>
              <p className="mt-1 text-lg font-semibold">
                {melhorMesHistorico?.mes ?? "-"}
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Tendencia</p>
              <p className="mt-1 text-lg font-semibold">{tendenciaProjetada}</p>
            </div>
          </div>
          <div className="mb-4 grid gap-3 md:grid-cols-2">
            <div className="border border-border/60 bg-background p-3">
              <p className="text-xs text-muted-foreground">Saldo projetado final</p>
              <p className="mt-1 text-lg font-semibold">{formatarMoeda(saldoProjetadoFinal)}</p>
            </div>
            <div className="border border-border/60 bg-background p-3">
              <p className="text-xs text-muted-foreground">Compromissos futuros mapeados</p>
              <p className="mt-1 text-lg font-semibold">{mesesFuturosNoGrafico.length} meses</p>
            </div>
          </div>
          <div className={alturaGraficoLinha(tamanho)}>
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={serieEvolucao} margin={{ top: 8, right: 12, bottom: 8, left: 0 }}>
                <CartesianGrid vertical={false} strokeDasharray="3 3" className="stroke-border/60" />
                <XAxis dataKey="mes" tickLine={false} axisLine={false} />
                <YAxis tickLine={false} axisLine={false} />
                <Tooltip />
                {mesesFuturosNoGrafico.length > 0 ? (
                  <ReferenceArea
                    x1={mesesFuturosNoGrafico[0]?.mes}
                    x2={mesesFuturosNoGrafico.at(-1)?.mes}
                    fill="var(--color-primary)"
                    fillOpacity={0.05}
                    strokeOpacity={0}
                  />
                ) : null}
                <Line
                  dataKey="saldoHistorico"
                  stroke="var(--color-primary)"
                  strokeWidth={3}
                  dot={false}
                  connectNulls
                  name="Historico"
                />
                <Line
                  dataKey="saldoProjetado"
                  stroke="var(--color-chart-2)"
                  strokeWidth={2.5}
                  strokeDasharray="6 6"
                  dot={false}
                  connectNulls
                  name="Projecao"
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </CardWidget>
      ),
    },
    "distribuicao-gastos": {
      id: "distribuicao-gastos",
      titulo: "Distribuicao de gastos",
      descricao: "Composicao do gasto por categoria",
      categoria: "ANALISE",
      tamanhosDisponiveis: ["M", "G", "XL"],
      render: (tamanho) => (
        <CardWidget
          titulo="Distribuicao de gastos"
          descricao="Quais categorias mais pesam no seu mes agora."
          acoes={<Badge variant="outline">{gastosPorCategoria.length} categorias</Badge>}
        >
          <div
            className={cn(
              "grid gap-5",
              tamanho === "XL" ? "xl:grid-cols-[0.9fr_1.1fr]" : "xl:grid-cols-1"
            )}
          >
            <div className={alturaGraficoRosca(tamanho)}>
              <ResponsiveContainer width="100%" height="100%">
                <PieChart margin={{ top: 8, right: 8, bottom: 8, left: 8 }}>
                  <Pie
                    data={gastosPorCategoria}
                    dataKey="valor"
                    nameKey="categoria"
                    cx="50%"
                    cy="50%"
                    innerRadius={54}
                    outerRadius={70}
                    paddingAngle={3}
                  >
                    {gastosPorCategoria.map((item, indice) => (
                      <Cell
                        key={item.categoria}
                        fill={cores[indice % cores.length]}
                      />
                    ))}
                  </Pie>
                  <Tooltip />
                </PieChart>
              </ResponsiveContainer>
            </div>

            <div className="space-y-3">
              {gastosPorCategoria.slice(0, 5).map((item, indice) => (
                <div key={item.categoria} className="border border-border/60 p-3">
                  <div className="flex items-center justify-between gap-3">
                    <div className="flex items-center gap-2">
                      <span
                        className="size-2.5 rounded-md"
                        style={{ backgroundColor: cores[indice % cores.length] }}
                      />
                      <p className="text-sm font-medium">{item.categoria}</p>
                    </div>
                    <span className="text-sm font-semibold">
                      {formatarMoeda(item.valor)}
                    </span>
                  </div>
                  <div className="mt-2 flex items-center justify-between text-xs text-muted-foreground">
                    <span>{item.percentual}% do total</span>
                    <span>{indice === 0 ? "Principal foco" : "Acompanhar"}</span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </CardWidget>
      ),
    },
    "transacoes-recentes": {
      id: "transacoes-recentes",
      titulo: "Transacoes recentes",
      descricao: "Ultimos lancamentos processados",
      categoria: "MOVIMENTO",
      tamanhosDisponiveis: ["M", "G", "XL"],
      render: () => (
        <CardWidget
          titulo="Transacoes recentes"
          descricao="Movimentacoes mais novas entrando no painel."
          acoes={<Badge variant="secondary">{transacoes.slice(0, 5).length} itens</Badge>}
        >
          <div className="space-y-3">
            {transacoes.slice(0, 5).map((item) => (
              <div
                key={item.id}
                className="flex items-center justify-between border border-border/70 px-4 py-3"
              >
                <div className="flex items-center gap-3">
                  <LogoBanco instituicao={item.contaInstituicao} tamanho="sm" />
                  <div>
                    <p className="text-sm font-medium">{item.descricao}</p>
                    <p className="text-xs text-muted-foreground">
                      {item.categoria} • {formatarData(item.data)} • {item.conta}
                    </p>
                  </div>
                </div>
                <span
                  className={
                    item.tipo === "receita"
                      ? "text-sm font-semibold text-emerald-600 dark:text-emerald-400"
                      : "text-sm font-semibold"
                  }
                >
                  {item.tipo === "receita" ? "+" : "-"}
                  {formatarMoeda(item.valor)}
                </span>
              </div>
            ))}
          </div>
        </CardWidget>
      ),
    },
    "metas-andamento": {
      id: "metas-andamento",
      titulo: "Metas em andamento",
      descricao: "Progresso das prioridades financeiras",
      categoria: "PLANEJAMENTO",
      tamanhosDisponiveis: ["M", "G", "XL"],
      render: () => (
        <CardWidget
          titulo="Metas em andamento"
          descricao="Acompanhe o ritmo das suas principais metas."
          acoes={<Badge variant="outline">{metas.length} metas</Badge>}
        >
          <div className="space-y-4">
            {metas.map((meta) => {
              const progresso = (meta.valorAtual / meta.valorAlvo) * 100
              return (
                <div key={meta.id} className="space-y-2 border border-border/60 p-3">
                  <div className="flex items-center justify-between gap-3">
                    <div>
                      <p className="text-sm font-medium">{meta.nome}</p>
                      <p className="text-xs text-muted-foreground">
                        {formatarMoeda(meta.valorAtual)} de{" "}
                        {formatarMoeda(meta.valorAlvo)}
                      </p>
                    </div>
                    <Badge variant="secondary">{meta.status}</Badge>
                  </div>
                  <Progress value={progresso} />
                  <div className="flex items-center justify-between text-xs text-muted-foreground">
                    <span>
                      Contribuicao mensal {formatarMoeda(meta.contribuicaoMensal)}
                    </span>
                    <span>{Math.round(progresso)}%</span>
                  </div>
                </div>
              )
            })}
          </div>
        </CardWidget>
      ),
    },
    orcamentos: {
      id: "orcamentos",
      titulo: "Orcamentos",
      descricao: "Status por categoria e consumo",
      categoria: "PLANEJAMENTO",
      tamanhosDisponiveis: ["P", "M", "G", "XL"],
      render: () => (
        <CardWidget
          titulo="Orcamentos"
          descricao="Quais categorias estao dentro ou acima do plano."
          acoes={<Badge variant="outline">{orcamentos.length} categorias</Badge>}
        >
          <div className="space-y-4">
            {orcamentos.map((orcamento) => {
              const percentual = (orcamento.realizado / orcamento.planejado) * 100
              return (
                <div key={orcamento.id} className="space-y-2 border border-border/60 p-3">
                  <div className="flex items-center justify-between">
                    <p className="text-sm font-medium">{orcamento.categoria}</p>
                    <span className="text-xs text-muted-foreground">
                      {Math.round(percentual)}%
                    </span>
                  </div>
                  <Progress value={percentual} />
                  <div className="flex items-center justify-between text-xs text-muted-foreground">
                    <span>Planejado {formatarMoeda(orcamento.planejado)}</span>
                    <span>Realizado {formatarMoeda(orcamento.realizado)}</span>
                  </div>
                </div>
              )
            })}
          </div>
        </CardWidget>
      ),
    },
  }

  const widgetsVisiveisOrdenados = configuracaoWidgets
    .filter((item) => item.visivel)
    .map((item) => ({
      configuracao: item,
      widget: definicoesWidgets[item.id],
    }))
    .filter((item) =>
      filtroAtivo === "TODOS" ? true : item.widget.categoria === filtroAtivo
    )

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo=""
        descricao=""
        acoes={
          <>
            <div className="flex flex-wrap items-center gap-2">
              {filtrosDashboard.map((filtro) => (
                <Button
                  key={filtro.id}
                  size="sm"
                  variant={filtroAtivo === filtro.id ? "default" : "outline"}
                  onClick={() => setFiltroAtivo(filtro.id)}
                >
                  <IconFilter className="size-3.5" />
                  {filtro.rotulo}
                </Button>
              ))}
            </div>

            <Button
              size="sm"
              variant={customizacaoAberta ? "default" : "outline"}
              onClick={() => setCustomizacaoAberta((atual) => !atual)}
            >
              <IconAdjustmentsHorizontal className="size-3.5" />
              {customizacaoAberta ? "Editando dashboard" : "Customizar cards"}
            </Button>
          </>
        }
      />

      {transacoesQuery.isError ? (
        <Card>
          <CardContent className="p-5 text-sm text-destructive">
            Nao foi possivel carregar os dados reais do backend. Exibindo dados
            locais onde necessario.
          </CardContent>
        </Card>
      ) : null}

      {customizacaoAberta ? (
        <Card className="border-border/70">
          <CardHeader className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
            <div className="space-y-1">
              <CardTitle className="text-base">Editar layout do dashboard</CardTitle>
              <CardDescription>
                Ajuste visibilidade, tamanho e ordem dos widgets sem sair da tela. Para
                mover um card, passe o mouse sobre ele e arraste o icone do topo.
              </CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <Button
                variant="outline"
                onClick={() => setConfiguracaoWidgets(configuracaoWidgetPadrao)}
              >
                Resetar layout
              </Button>
              <Button onClick={() => setCustomizacaoAberta(false)}>Concluir edicao</Button>
            </div>
          </CardHeader>
          <CardContent className="grid gap-4 xl:grid-cols-[0.92fr_1.08fr]">
            <div className="border border-border/70 bg-muted/20 p-4">
              <p className="text-xs uppercase tracking-[0.18em] text-muted-foreground">
                Resumo
              </p>
              <div className="mt-4 grid gap-3">
                <div className="border border-border/60 bg-background p-3">
                  <p className="text-xs text-muted-foreground">Widgets visiveis</p>
                  <p className="mt-1 text-2xl font-semibold">
                    {configuracaoWidgets.filter((item) => item.visivel).length}
                  </p>
                </div>
                <div className="border border-border/60 bg-background p-3">
                  <p className="text-xs text-muted-foreground">Categoria filtrada</p>
                  <p className="mt-1 text-lg font-semibold">{filtroAtivo.toLowerCase()}</p>
                </div>
                <div className="border border-border/60 bg-background p-3">
                  <p className="text-xs text-muted-foreground">Modo de edicao</p>
                  <p className="mt-1 text-lg font-semibold">Ativo</p>
                </div>
              </div>
            </div>

            <div className="max-h-[60vh] space-y-3 overflow-y-auto pr-1">
              {configuracaoWidgets.map((item, indice) => {
                const widget = definicoesWidgets[item.id]
                const indiceTamanho = widget.tamanhosDisponiveis.indexOf(item.tamanho)

                return (
                  <div key={item.id} className="border border-border/70 p-4">
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <div className="flex items-center gap-2">
                          <p className="text-sm font-semibold">{widget.titulo}</p>
                          <Badge variant="secondary">{widget.categoria.toLowerCase()}</Badge>
                        </div>
                        <p className="mt-1 text-xs text-muted-foreground">
                          {widget.descricao}
                        </p>
                      </div>
                      <Button
                        size="icon-sm"
                        variant={item.visivel ? "secondary" : "outline"}
                        onClick={() =>
                          atualizarWidget(item.id, (atual) => ({
                            ...atual,
                            visivel: !atual.visivel,
                          }))
                        }
                      >
                        {item.visivel ? (
                          <IconEye className="size-3.5" />
                        ) : (
                          <IconEyeOff className="size-3.5" />
                        )}
                      </Button>
                    </div>

                    <div className="mt-4 flex flex-wrap items-center gap-2">
                      {widget.tamanhosDisponiveis.map((tamanho) => (
                        <Button
                          key={tamanho}
                          size="sm"
                          variant={item.tamanho === tamanho ? "default" : "outline"}
                          onClick={() =>
                            atualizarWidget(item.id, (atual) => ({
                              ...atual,
                              tamanho,
                            }))
                          }
                        >
                          {tamanho}
                        </Button>
                      ))}
                    </div>

                    <div className="mt-4 flex items-center justify-between gap-3">
                      <span className="text-xs text-muted-foreground">
                        Posicao #{indice + 1} • Tamanho {item.tamanho}
                      </span>
                      <div className="flex items-center gap-2">
                        <Button
                          size="icon-sm"
                          variant="outline"
                          disabled={indiceTamanho <= 0}
                          onClick={() =>
                            atualizarWidget(item.id, (atual) => ({
                              ...atual,
                              tamanho:
                                widget.tamanhosDisponiveis[Math.max(0, indiceTamanho - 1)],
                            }))
                          }
                        >
                          -
                        </Button>
                        <Button
                          size="icon-sm"
                          variant="outline"
                          disabled={indiceTamanho >= widget.tamanhosDisponiveis.length - 1}
                          onClick={() =>
                            atualizarWidget(item.id, (atual) => ({
                              ...atual,
                              tamanho:
                                widget.tamanhosDisponiveis[
                                  Math.min(
                                    widget.tamanhosDisponiveis.length - 1,
                                    indiceTamanho + 1
                                  )
                                ],
                            }))
                          }
                        >
                          +
                        </Button>
                        <Button
                          size="icon-sm"
                          variant="outline"
                          disabled={indice === 0}
                          onClick={() => moverWidget(item.id, "CIMA")}
                        >
                          <IconChevronUp className="size-3.5" />
                        </Button>
                        <Button
                          size="icon-sm"
                          variant="outline"
                          disabled={indice === configuracaoWidgets.length - 1}
                          onClick={() => moverWidget(item.id, "BAIXO")}
                        >
                          <IconChevronDown className="size-3.5" />
                        </Button>
                      </div>
                    </div>
                  </div>
                )
              })}
            </div>
          </CardContent>
        </Card>
      ) : null}

      <section className="grid gap-4 xl:grid-cols-12">
        {widgetsVisiveisOrdenados.length === 0 ? (
          <Card className="xl:col-span-12">
            <CardContent className="flex flex-col items-center justify-center gap-3 p-10 text-center">
              <div className="border border-border/70 bg-muted/20 p-3 text-muted-foreground">
                <IconLayoutDashboard className="size-5" />
              </div>
              <div>
                <p className="text-sm font-medium">Nenhum widget visivel neste filtro</p>
                <p className="text-xs text-muted-foreground">
                  Altere o filtro atual ou abra a personalizacao para reexibir os cards que quiser.
                </p>
              </div>
            </CardContent>
          </Card>
        ) : null}

        {widgetsVisiveisOrdenados.map(({ configuracao, widget }) => (
          <div
            key={widget.id}
            className={cn(
              "group/widget relative md:col-span-2 xl:col-span-12 transition-all",
              classNameTamanhoWidget(configuracao.tamanho)
            )}
            onDragOver={(event) => arrastarSobreWidget(event, widget.id)}
            onDrop={(event) => soltarWidget(event, widget.id)}
          >
            {customizacaoAberta ? (
              <div className="pointer-events-none absolute inset-x-0 -top-4 z-10 flex justify-center opacity-0 transition-opacity duration-150 group-hover/widget:opacity-100">
                <button
                  type="button"
                  draggable
                  onDragStart={(event) => iniciarDragWidget(event, widget.id)}
                  onDragEnd={finalizarDragWidget}
                  className="pointer-events-auto border border-border/80 bg-background p-2 text-muted-foreground shadow-sm transition-colors hover:text-foreground active:cursor-grabbing"
                  title="Segure e arraste para reposicionar o card"
                >
                  <IconGripVertical className="size-4 cursor-grab" />
                </button>
              </div>
            ) : null}
            {customizacaoAberta ? (
              <div className="mb-2 flex items-center justify-between border border-dashed border-border/70 bg-muted/15 px-3 py-2 text-xs text-muted-foreground">
                <span>{widget.titulo}</span>
                <span>Tamanho {configuracao.tamanho}</span>
              </div>
            ) : null}
            <div
              className={cn(
                "transition-all",
                customizacaoAberta &&
                  "outline outline-1 outline-transparent outline-offset-4 group-hover/widget:outline-border",
                widgetAlvoId === widget.id && "outline outline-1 outline-primary outline-offset-4"
              )}
            >
              {widget.render(configuracao.tamanho)}
            </div>
          </div>
        ))}
      </section>
    </div>
  )
}
