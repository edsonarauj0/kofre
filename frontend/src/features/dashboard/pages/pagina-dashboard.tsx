import * as React from "react"
import { useQuery } from "@tanstack/react-query"
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts"
import {
  IconChevronRight,
  IconCreditCard,
  IconLayoutGrid,
  IconTarget,
  IconTrendingUp,
} from "@tabler/icons-react"

import { useAuth } from "@/app/auth"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Checkbox } from "@/components/ui/checkbox"
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover"
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select"
import { listarContasApi } from "@/features/contas/api/contas-api"
import {
  listarCategoriasApi,
  listarTransacoesApi,
} from "@/features/transacoes/api/transacoes-api"
import { cn } from "@/lib/utils"
import { LogoBanco } from "@/shared/components/logo-banco"
import {
  formatarData,
  formatarMoeda,
  formatarPercentual,
  obterSimboloMoeda,
} from "@/shared/lib/formatadores"

const CHAVE_VISIBILIDADE_DASHBOARD = "kofre.dashboard.sections.v1"

const paletaCategorias = [
  "#8A93A5",
  "#B96018",
  "#1CB6D4",
  "#6F52F5",
  "#5C667A",
  "#F59E0B",
  "#10B981",
  "#F97316",
]

type ModoComparacao = "despesa" | "receita"

type SectionId =
  | "saldo"
  | "faturas"
  | "investimentos-nacionais"
  | "investimentos-internacionais"
  | "comparacao"
  | "categorias"
  | "orcamento"
  | "revisar"
  | "transacoes"
  | "principais-categorias"
  | "evolucao-grupo"
  | "despesas-grupo"

type ConfiguracaoSecoes = Record<SectionId, boolean>

const configuracaoPadrao: ConfiguracaoSecoes = {
  saldo: true,
  faturas: true,
  "investimentos-nacionais": true,
  "investimentos-internacionais": true,
  comparacao: true,
  categorias: true,
  orcamento: true,
  revisar: true,
  transacoes: true,
  "principais-categorias": true,
  "evolucao-grupo": true,
  "despesas-grupo": true,
}

const secoesConfiguraveis: Array<{
  id: SectionId
  titulo: string
  descricao: string
}> = [
  {
    id: "saldo",
    titulo: "Saldo em Conta",
    descricao: "Saldo total e distribuicao por conta.",
  },
  {
    id: "faturas",
    titulo: "Faturas de Cartao",
    descricao: "Comprometimento atual dos cartoes.",
  },
  {
    id: "investimentos-nacionais",
    titulo: "Investimentos Nacionais",
    descricao: "Posicao das contas de investimento.",
  },
  {
    id: "investimentos-internacionais",
    titulo: "Investimentos Internacionais",
    descricao: "Posicao de corretoras e ativos externos.",
  },
  {
    id: "comparacao",
    titulo: "Comparacao 30 dias",
    descricao: "Linha acumulada entre mes atual e anterior.",
  },
  {
    id: "categorias",
    titulo: "Gastos por Categoria",
    descricao: "Distribuicao e peso das categorias.",
  },
  {
    id: "orcamento",
    titulo: "Orcamento",
    descricao: "Estado vazio para criacao de budgets.",
  },
  {
    id: "revisar",
    titulo: "Para Revisar",
    descricao: "Itens recentes para confirmar classificacao.",
  },
  {
    id: "transacoes",
    titulo: "Transacoes",
    descricao: "Lista das movimentacoes mais recentes.",
  },
  {
    id: "principais-categorias",
    titulo: "Principais Categorias",
    descricao: "Ranking atual contra periodo anterior.",
  },
  {
    id: "evolucao-grupo",
    titulo: "Evolucao por Grupo",
    descricao: "Serie temporal por grupo selecionado.",
  },
  {
    id: "despesas-grupo",
    titulo: "Despesas por Grupo",
    descricao: "Composicao mensal empilhada.",
  },
]

const heroSections: SectionId[] = [
  "saldo",
  "faturas",
  "investimentos-nacionais",
  "investimentos-internacionais",
]

const detailSections: SectionId[] = [
  "comparacao",
  "categorias",
  "orcamento",
  "revisar",
  "transacoes",
  "principais-categorias",
  "evolucao-grupo",
  "despesas-grupo",
]

const nomesTipoConta: Record<string, string> = {
  corrente: "Conta Corrente",
  poupanca: "Poupanca",
  investimento: "Investimentos",
  carteira: "Carteira",
  cartao_credito: "Cartao de credito",
  cripto: "Cripto",
}

function obterDataLocal(dataIso: string) {
  const [ano, mes, dia] = dataIso.split("-").map(Number)
  return new Date(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)
}

function obterInicioMes(data: Date) {
  return new Date(data.getFullYear(), data.getMonth(), 1)
}

function adicionarMes(data: Date, quantidade: number) {
  return new Date(data.getFullYear(), data.getMonth() + quantidade, 1)
}

function formatarRotuloMes(data: Date) {
  return new Intl.DateTimeFormat("pt-BR", {
    month: "short",
    year: "2-digit",
  })
    .format(data)
    .replace(".", "")
}

function obterEmojiCategoria(categoria: string) {
  const chave = categoria.toLowerCase()

  if (chave.includes("morad")) return "🏠"
  if (chave.includes("transport")) return "🚗"
  if (chave.includes("emprest")) return "🏦"
  if (chave.includes("imposto")) return "📋"
  if (chave.includes("merc") || chave.includes("super")) return "🛍️"
  if (chave.includes("saude")) return "💊"
  if (chave.includes("aliment")) return "🍽️"
  if (chave.includes("compra")) return "🛒"
  if (chave.includes("serv")) return "💻"
  if (chave.includes("telecom")) return "📱"

  return "📦"
}

function obterConfigDaCategoria(categoria: string, indice: number) {
  return {
    cor: paletaCategorias[indice % paletaCategorias.length],
    emoji: obterEmojiCategoria(categoria),
  }
}

function variantPorVariacao(valor: number | null) {
  if (valor === null) return "secondary" as const
  if (valor <= 0) return "success" as const
  return "destructive" as const
}

function lerConfiguracaoSecoes() {
  try {
    if (typeof window === "undefined") {
      return configuracaoPadrao
    }

    const salvo = window.localStorage.getItem(CHAVE_VISIBILIDADE_DASHBOARD)
    if (!salvo) {
      return configuracaoPadrao
    }

    const parsed = JSON.parse(salvo) as Partial<ConfiguracaoSecoes>
    return {
      ...configuracaoPadrao,
      ...parsed,
    }
  } catch {
    return configuracaoPadrao
  }
}

function CardBase({
  titulo,
  action,
  children,
  className,
  contentClassName,
}: {
  titulo: React.ReactNode
  action?: React.ReactNode
  children: React.ReactNode
  className?: string
  contentClassName?: string
}) {
  return (
    <Card
      className={cn(
        "rounded-md border-border/60 bg-card/80 shadow-none backdrop-blur",
        className
      )}
    >
      <CardHeader className="gap-2 px-5 pt-5 pb-3 sm:px-6">
        <div className="flex items-start justify-between gap-4">
          <CardTitle className="text-sm font-semibold text-muted-foreground">
            {titulo}
          </CardTitle>
          {action ? <div className="shrink-0">{action}</div> : null}
        </div>
      </CardHeader>
      <CardContent className={cn("px-5 pb-5 sm:px-6", contentClassName)}>
        {children}
      </CardContent>
    </Card>
  )
}

function HeroMetricCard({
  titulo,
  children,
  className,
}: {
  titulo: string
  children: React.ReactNode
  className?: string
}) {
  return (
    <Card
      className={cn(
        "min-w-[280px] rounded-md border-border/60 bg-card/80 shadow-none backdrop-blur sm:min-w-0",
        className
      )}
    >
      <CardHeader className="px-5 pt-5 pb-0">
        <CardTitle className="text-sm font-semibold text-muted-foreground">
          {titulo}
        </CardTitle>
      </CardHeader>
      <CardContent className="px-5 pt-3 pb-5">{children}</CardContent>
    </Card>
  )
}

function EstadoVazioCard({
  titulo,
  descricao,
  icon,
  action,
}: {
  titulo: string
  descricao: string
  icon: React.ReactNode
  action?: React.ReactNode
}) {
  return (
    <div className="flex h-full min-h-[180px] flex-col items-center justify-center px-4 py-6 text-center">
      <div className="mb-3 flex size-14 items-center justify-center rounded-md bg-gradient-to-br from-primary/15 to-primary/5 text-primary">
        {icon}
      </div>
      <p className="text-base font-medium text-foreground">{titulo}</p>
      <p className="mt-1 max-w-[180px] text-xs leading-5 text-muted-foreground">
        {descricao}
      </p>
      {action ? <div className="mt-4">{action}</div> : null}
    </div>
  )
}

function TooltipComparacao({
  active,
  payload,
  label,
  formatarValor,
}: {
  active?: boolean
  payload?: Array<{
    value?: number | null
    dataKey?: string
    payload?: {
      atual?: number | null
      anterior?: number
      principalAnteriorDescricao?: string
      principalAnteriorValor?: number
    }
  }>
  label?: string | number
  formatarValor: (valor: number) => string
}) {
  if (!active || !payload?.length) {
    return null
  }

  const item = payload[0]?.payload
  const atual = item?.atual ?? 0
  const anterior = item?.anterior ?? 0

  return (
    <div className="min-w-[280px] rounded-md border border-border/70 bg-popover/95 p-4 shadow-2xl backdrop-blur">
      <p className="text-lg font-semibold text-foreground">
        Dia {label} - Comparacao
      </p>
      <div className="mt-3 space-y-4">
        <div className="border-t border-border/60 pt-4">
          <div className="flex items-center gap-2">
            <span className="size-2.5 rounded-md bg-emerald-400" />
            <span className="text-sm text-muted-foreground">Mes atual</span>
          </div>
          <div className="mt-3 flex items-center justify-between gap-3">
            <span className="text-sm text-muted-foreground">Acumulado:</span>
            <span className="text-[1.75rem] font-semibold text-emerald-400">
              {formatarValor(atual)}
            </span>
          </div>
        </div>

        <div className="border-t border-border/60 pt-4">
          <div className="flex items-center gap-2">
            <span className="size-2.5 rounded-md bg-slate-400" />
            <span className="text-sm text-muted-foreground">Mes passado</span>
          </div>
          <div className="mt-3 flex items-center justify-between gap-3">
            <span className="text-sm text-muted-foreground">Acumulado:</span>
            <span className="text-[1.75rem] font-semibold text-slate-300">
              {formatarValor(anterior)}
            </span>
          </div>
          <div className="mt-2 text-sm text-muted-foreground">
            Principais transacoes dia:
          </div>
          <div className="mt-1 flex items-center justify-between gap-3 text-sm">
            <span className="truncate text-foreground/85">
              {item?.principalAnteriorDescricao ?? "Sem destaque"}
            </span>
            <span className="shrink-0 font-medium text-amber-400">
              {formatarValor(item?.principalAnteriorValor ?? 0)}
            </span>
          </div>
        </div>
      </div>
    </div>
  )
}

function TooltipPadrao({
  active,
  payload,
  label,
  formatarValor,
}: {
  active?: boolean
  payload?: Array<{ name?: string; value?: number; color?: string }>
  label?: string | number
  formatarValor: (valor: number) => string
}) {
  if (!active || !payload?.length) {
    return null
  }

  return (
    <div className="rounded-[18px] border border-border/70 bg-popover/95 p-3 shadow-xl backdrop-blur">
      {label ? (
        <p className="mb-2 text-sm font-semibold text-foreground">{label}</p>
      ) : null}
      <div className="space-y-2">
        {payload.map((item) => (
          <div
            key={`${item.name}-${item.color}`}
            className="flex items-center justify-between gap-4"
          >
            <div className="flex items-center gap-2">
              <span
                className="size-2.5 rounded-md"
                style={{ backgroundColor: item.color ?? "currentColor" }}
              />
              <span className="text-xs text-muted-foreground">{item.name}</span>
            </div>
            <span className="text-sm font-medium text-foreground">
              {formatarValor(item.value ?? 0)}
            </span>
          </div>
        ))}
      </div>
    </div>
  )
}

function construirComparacaoAcumulada({
  diaAtual,
  modoComparacao,
  transacoesDoMes,
  transacoesMesAnterior,
}: {
  diaAtual: number
  modoComparacao: ModoComparacao
  transacoesDoMes: Array<{
    data: string
    tipo: "receita" | "despesa" | "transferencia"
    valor: number
  }>
  transacoesMesAnterior: Array<{
    data: string
    tipo: "receita" | "despesa" | "transferencia"
    valor: number
    descricao: string
  }>
}) {
  const atualPorDia = new Map<number, number>()
  const anteriorPorDia = new Map<number, number>()
  const maiorAnteriorPorDia = new Map<
    number,
    { descricao: string; valor: number }
  >()

  transacoesDoMes
    .filter((item) => item.tipo === modoComparacao)
    .forEach((item) => {
      const dia = obterDataLocal(item.data).getDate()
      atualPorDia.set(dia, (atualPorDia.get(dia) ?? 0) + item.valor)
    })

  transacoesMesAnterior
    .filter((item) => item.tipo === modoComparacao)
    .forEach((item) => {
      const dia = obterDataLocal(item.data).getDate()
      anteriorPorDia.set(dia, (anteriorPorDia.get(dia) ?? 0) + item.valor)

      const atual = maiorAnteriorPorDia.get(dia)
      if (!atual || item.valor > atual.valor) {
        maiorAnteriorPorDia.set(dia, {
          descricao: item.descricao,
          valor: item.valor,
        })
      }
    })

  const resultado: Array<{
    dia: string
    atual: number | null
    anterior: number
    principalAnteriorDescricao: string
    principalAnteriorValor: number
  }> = []

  let acumuladoAtual = 0
  let acumuladoAnterior = 0
  let maiorAnteriorCorrente = { descricao: "Sem destaque", valor: 0 }

  for (let indice = 0; indice < 30; indice += 1) {
    const dia = indice + 1

    if (dia <= diaAtual) {
      acumuladoAtual += atualPorDia.get(dia) ?? 0
    }

    acumuladoAnterior += anteriorPorDia.get(dia) ?? 0

    const maiorDoDia = maiorAnteriorPorDia.get(dia)
    if (maiorDoDia && maiorDoDia.valor >= maiorAnteriorCorrente.valor) {
      maiorAnteriorCorrente = maiorDoDia
    }

    resultado.push({
      dia: String(dia),
      atual: dia <= diaAtual ? acumuladoAtual : null,
      anterior: acumuladoAnterior,
      principalAnteriorDescricao: maiorAnteriorCorrente.descricao,
      principalAnteriorValor: maiorAnteriorCorrente.valor,
    })
  }

  return resultado
}

export function PaginaDashboard() {
  const { nome, moeda } = useAuth()
  const [modoComparacao, setModoComparacao] =
    React.useState<ModoComparacao>("despesa")
  const [configuracaoSecoes, setConfiguracaoSecoes] =
    React.useState<ConfiguracaoSecoes>(lerConfiguracaoSecoes)
  const [grupoSelecionado, setGrupoSelecionado] = React.useState("")

  const contasQuery = useQuery({
    queryKey: ["contas"],
    queryFn: listarContasApi,
  })

  const categoriasQuery = useQuery({
    queryKey: ["categorias"],
    queryFn: listarCategoriasApi,
  })

  const transacoesQuery = useQuery({
    queryKey: [
      "transacoes",
      "dashboard",
      contasQuery.data,
      categoriasQuery.data,
    ],
    queryFn: () =>
      listarTransacoesApi(categoriasQuery.data ?? [], contasQuery.data ?? []),
    enabled: Boolean(contasQuery.data && categoriasQuery.data),
  })

  const contas = React.useMemo(() => contasQuery.data ?? [], [contasQuery.data])
  const transacoes = React.useMemo(
    () => transacoesQuery.data ?? [],
    [transacoesQuery.data]
  )

  const agora = React.useMemo(() => new Date(), [])
  const hoje = React.useMemo(
    () => new Date(agora.getFullYear(), agora.getMonth(), agora.getDate()),
    [agora]
  )
  const anoAtual = agora.getFullYear()
  const mesAtual = agora.getMonth()
  const inicioMesAtual = React.useMemo(
    () => new Date(anoAtual, mesAtual, 1),
    [anoAtual, mesAtual]
  )
  const inicioMesAnterior = React.useMemo(
    () => new Date(anoAtual, mesAtual - 1, 1),
    [anoAtual, mesAtual]
  )
  const diaAtual = Math.min(agora.getDate(), 30)

  const primeiroNome = nome?.split(" ").filter(Boolean)[0] ?? "de volta"
  const formatarValor = React.useCallback(
    (valor: number) => formatarMoeda(valor, moeda),
    [moeda]
  )
  const simboloMoeda = React.useMemo(() => obterSimboloMoeda(moeda), [moeda])

  const transacoesOrdenadas = React.useMemo(
    () =>
      [...transacoes].sort(
        (a, b) =>
          obterDataLocal(b.data).getTime() - obterDataLocal(a.data).getTime()
      ),
    [transacoes]
  )

  const transacoesDoMes = React.useMemo(
    () =>
      transacoes.filter((item) => {
        const data = obterDataLocal(item.data)
        return data.getFullYear() === anoAtual && data.getMonth() === mesAtual
      }),
    [anoAtual, mesAtual, transacoes]
  )

  const transacoesMesAnterior = React.useMemo(
    () =>
      transacoes.filter((item) => {
        const data = obterDataLocal(item.data)
        return (
          data.getFullYear() === inicioMesAnterior.getFullYear() &&
          data.getMonth() === inicioMesAnterior.getMonth()
        )
      }),
    [inicioMesAnterior, transacoes]
  )

  const despesas = transacoesDoMes
    .filter((item) => item.tipo === "despesa")
    .reduce((total, item) => total + item.valor, 0)

  const saldoEmConta = contas.reduce(
    (total, conta) => total + conta.saldoAtual,
    0
  )
  const contasOrdenadas = React.useMemo(
    () => [...contas].sort((a, b) => b.saldoAtual - a.saldoAtual),
    [contas]
  )

  const saldoPorTipoConta = React.useMemo(() => {
    const mapa = new Map<string, number>()

    contas.forEach((conta) => {
      mapa.set(conta.tipo, (mapa.get(conta.tipo) ?? 0) + conta.saldoAtual)
    })

    return Array.from(mapa.entries())
      .map(([tipo, valor]) => ({
        tipo,
        rotulo: nomesTipoConta[tipo] ?? tipo,
        valor,
      }))
      .sort((a, b) => b.valor - a.valor)
  }, [contas])

  const cartoes = React.useMemo(() => {
    const contasCartao = contas.filter(
      (conta) => conta.tipo === "cartao_credito"
    )

    return contasCartao.map((conta) => {
      const faturaAtual = transacoesDoMes
        .filter((item) => item.contaId === conta.id && item.tipo === "despesa")
        .reduce((total, item) => total + item.valor, 0)

      return {
        id: conta.id,
        nome: conta.nome,
        instituicao: conta.instituicao,
        limite: Math.abs(conta.saldoAtual),
        faturaAtual,
      }
    })
  }, [contas, transacoesDoMes])

  const totalFaturas = cartoes.reduce(
    (total, cartao) => total + cartao.faturaAtual,
    0
  )

  const investimentosNacionais = React.useMemo(
    () => contas.filter((conta) => conta.tipo === "investimento"),
    [contas]
  )
  const totalInvestimentosNacionais = investimentosNacionais.reduce(
    (total, conta) => total + conta.saldoAtual,
    0
  )
  const totalInvestimentosInternacionais = 0

  const transacoesParaRevisarBase = React.useMemo(
    () =>
      transacoesOrdenadas.filter(
        (item) =>
          !item.categoriaId ||
          !item.categoria ||
          item.categoria.toLowerCase() === "sem categoria"
      ),
    [transacoesOrdenadas]
  )

  const transacoesParaRevisar = React.useMemo(
    () =>
      (transacoesParaRevisarBase.length > 0
        ? transacoesParaRevisarBase
        : transacoesOrdenadas
      ).slice(0, 6),
    [transacoesOrdenadas, transacoesParaRevisarBase]
  )

  const gastosPorCategoria = React.useMemo(() => {
    const mapa = new Map<string, number>()
    const total = transacoesDoMes
      .filter((item) => item.tipo === "despesa")
      .reduce((acc, item) => {
        const categoria = item.categoria || "Sem categoria"
        mapa.set(categoria, (mapa.get(categoria) ?? 0) + item.valor)
        return acc + item.valor
      }, 0)

    return Array.from(mapa.entries())
      .map(([categoria, valor], indice) => {
        const config = obterConfigDaCategoria(categoria, indice)
        return {
          categoria,
          valor,
          percentual: total > 0 ? Math.round((valor / total) * 100) : 0,
          cor: config.cor,
          emoji: config.emoji,
        }
      })
      .sort((a, b) => b.valor - a.valor)
  }, [transacoesDoMes])

  const categoriasPrincipais = React.useMemo(() => {
    const atualMap = new Map<string, number>()
    const anteriorMap = new Map<string, number>()

    transacoesDoMes
      .filter((item) => item.tipo === "despesa")
      .forEach((item) => {
        const categoria = item.categoria || "Sem categoria"
        atualMap.set(categoria, (atualMap.get(categoria) ?? 0) + item.valor)
      })

    transacoesMesAnterior
      .filter((item) => item.tipo === "despesa")
      .forEach((item) => {
        const categoria = item.categoria || "Sem categoria"
        anteriorMap.set(
          categoria,
          (anteriorMap.get(categoria) ?? 0) + item.valor
        )
      })

    const maiorValorAtual = Math.max(...Array.from(atualMap.values()), 0)

    return Array.from(atualMap.entries())
      .map(([categoria, valor], indice) => {
        const anterior = anteriorMap.get(categoria) ?? 0
        const variacao =
          anterior > 0 ? ((valor - anterior) / anterior) * 100 : null
        const config = obterConfigDaCategoria(categoria, indice)

        return {
          categoria,
          valor,
          anterior,
          variacao,
          barra: maiorValorAtual > 0 ? (valor / maiorValorAtual) * 100 : 0,
          cor: config.cor,
          emoji: config.emoji,
        }
      })
      .sort((a, b) => b.valor - a.valor)
      .slice(0, 10)
  }, [transacoesDoMes, transacoesMesAnterior])

  const gruposDisponiveis = React.useMemo(() => {
    const grupos = new Set<string>()

    transacoes
      .filter((item) => item.tipo === "despesa")
      .forEach((item) => {
        grupos.add(item.categoriaGrupo || item.categoria || "Sem grupo")
      })

    return Array.from(grupos)
  }, [transacoes])

  const grupoEfetivo =
    grupoSelecionado && gruposDisponiveis.includes(grupoSelecionado)
      ? grupoSelecionado
      : (gruposDisponiveis[0] ?? "")

  const serieGrupoSelecionado = React.useMemo(() => {
    if (!grupoEfetivo) {
      return []
    }

    const inicio = adicionarMes(obterInicioMes(hoje), -5)

    return Array.from({ length: 6 }, (_, indice) => {
      const dataMes = adicionarMes(inicio, indice)
      const inicioMes = obterInicioMes(dataMes)
      const total = transacoes
        .filter((item) => {
          const data = obterDataLocal(item.data)
          return (
            item.tipo === "despesa" &&
            (item.categoriaGrupo || item.categoria || "Sem grupo") ===
              grupoEfetivo &&
            data.getFullYear() === inicioMes.getFullYear() &&
            data.getMonth() === inicioMes.getMonth()
          )
        })
        .reduce((acc, item) => acc + item.valor, 0)

      return {
        mes: formatarRotuloMes(dataMes),
        valor: total,
      }
    })
  }, [grupoEfetivo, hoje, transacoes])

  const categoriasStack = React.useMemo(() => {
    const inicio = adicionarMes(obterInicioMes(hoje), -5)
    const mapaCategorias = new Map<string, number>()

    transacoes
      .filter((item) => item.tipo === "despesa")
      .forEach((item) => {
        const data = obterDataLocal(item.data)
        if (data.getTime() < inicio.getTime()) {
          return
        }

        const categoria = item.categoria || "Sem categoria"
        mapaCategorias.set(
          categoria,
          (mapaCategorias.get(categoria) ?? 0) + item.valor
        )
      })

    return Array.from(mapaCategorias.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 8)
      .map(([categoria]) => categoria)
  }, [hoje, transacoes])

  const despesasPorGrupoMensal = React.useMemo(() => {
    const inicio = adicionarMes(obterInicioMes(hoje), -5)

    return Array.from({ length: 6 }, (_, indice) => {
      const dataMes = adicionarMes(inicio, indice)
      const itemBase: Record<string, string | number> = {
        mes: formatarRotuloMes(dataMes),
      }

      categoriasStack.forEach((categoria) => {
        itemBase[categoria] = 0
      })

      transacoes
        .filter((transacao) => transacao.tipo === "despesa")
        .forEach((transacao) => {
          const data = obterDataLocal(transacao.data)
          if (
            data.getFullYear() !== dataMes.getFullYear() ||
            data.getMonth() !== dataMes.getMonth()
          ) {
            return
          }

          const categoria = transacao.categoria || "Sem categoria"
          if (!categoriasStack.includes(categoria)) {
            return
          }

          itemBase[categoria] =
            Number(itemBase[categoria] ?? 0) + transacao.valor
        })

      return itemBase
    })
  }, [categoriasStack, hoje, transacoes])

  const comparacaoAcumulada = React.useMemo(() => {
    return construirComparacaoAcumulada({
      diaAtual,
      modoComparacao,
      transacoesDoMes,
      transacoesMesAnterior,
    })
  }, [diaAtual, modoComparacao, transacoesDoMes, transacoesMesAnterior])

  const valorAtualComparacao =
    [...comparacaoAcumulada].reverse().find((item) => item.atual !== null)
      ?.atual ?? 0
  const valorAnteriorComparacao =
    comparacaoAcumulada[diaAtual - 1]?.anterior ?? 0
  const variacaoComparacao =
    valorAnteriorComparacao > 0
      ? ((valorAtualComparacao - valorAnteriorComparacao) /
          valorAnteriorComparacao) *
        100
      : null

  const comparacaoFavoravel =
    modoComparacao === "despesa"
      ? valorAtualComparacao <= valorAnteriorComparacao
      : valorAtualComparacao >= valorAnteriorComparacao

  const diferencaComparacao = Math.abs(
    valorAnteriorComparacao - valorAtualComparacao
  )
  const tituloComparacao =
    modoComparacao === "despesa"
      ? "Comparacao Gastos Acumulados 30 dias"
      : "Comparacao Receitas Acumuladas 30 dias"

  React.useEffect(() => {
    if (typeof window === "undefined") {
      return
    }

    window.localStorage.setItem(
      CHAVE_VISIBILIDADE_DASHBOARD,
      JSON.stringify(configuracaoSecoes)
    )
  }, [configuracaoSecoes])

  const secoesHeroVisiveis = heroSections.filter((id) => configuracaoSecoes[id])
  const secoesDetalheVisiveis = detailSections.filter(
    (id) => configuracaoSecoes[id]
  )
  const totalWidgetsAtivos = secoesConfiguraveis.filter(
    ({ id }) => configuracaoSecoes[id]
  ).length

  const cardsHero: Record<SectionId, React.ReactNode> = {
    saldo: (
      <HeroMetricCard titulo="Saldo em Conta">
        <div className="space-y-4">
          <div>
            <p className="text-2xl font-semibold tracking-tight text-foreground">
              {formatarValor(saldoEmConta)}
            </p>
            <p className="mt-1 text-xs text-muted-foreground">
              {contas.length} contas • Atualizado agora
            </p>
          </div>

          <div className="space-y-3 border-t border-border/40 pt-3">
            {contasOrdenadas.slice(0, 2).map((conta) => (
              <div
                key={conta.id}
                className="flex items-center justify-between gap-3 rounded-lg px-2 py-1.5 transition-colors hover:bg-muted/40"
              >
                <div className="flex min-w-0 items-center gap-3">
                  <LogoBanco instituicao={conta.instituicao} tamanho="sm" />
                  <span className="truncate text-sm text-foreground/85">
                    {conta.instituicao}
                  </span>
                </div>
                <span className="text-sm font-semibold text-foreground tabular-nums">
                  {formatarValor(conta.saldoAtual)}
                </span>
              </div>
            ))}
          </div>

          <div className="space-y-1.5 border-t border-border/40 pt-3">
            {saldoPorTipoConta.slice(0, 2).map((item) => (
              <div
                key={item.tipo}
                className="flex items-center justify-between px-2 py-1 text-xs"
              >
                <span className="text-muted-foreground">{item.rotulo}</span>
                <span className="font-medium text-muted-foreground tabular-nums">
                  {formatarValor(item.valor)}
                </span>
              </div>
            ))}
          </div>

          <div className="border-t border-border/40 pt-2">
            <div className="flex items-center justify-between px-2 py-1">
              <span className="text-sm font-semibold text-foreground">
                Total
              </span>
              <span className="text-sm font-semibold text-foreground tabular-nums">
                {formatarValor(saldoEmConta)}
              </span>
            </div>
          </div>
        </div>
      </HeroMetricCard>
    ),
    faturas: (
      <HeroMetricCard titulo="Faturas de Cartao">
        {cartoes.length === 0 ? (
          <EstadoVazioCard
            titulo="Nenhum cartao"
            descricao="Conecte seus cartoes de credito para ver suas faturas"
            icon={<IconCreditCard className="size-6" />}
          />
        ) : (
          <div className="space-y-3">
            <div>
              <p className="text-2xl font-semibold tracking-tight text-foreground">
                {formatarValor(totalFaturas)}
              </p>
              <p className="mt-1 text-xs text-muted-foreground">
                {cartoes.length} cartoes monitorados neste ciclo
              </p>
            </div>
            {cartoes.slice(0, 3).map((cartao) => {
              const percentual =
                cartao.limite > 0
                  ? (cartao.faturaAtual / cartao.limite) * 100
                  : 0

              return (
                <div
                  key={cartao.id}
                  className="rounded-md border border-border/50 bg-muted/10 p-3"
                >
                  <div className="flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium text-foreground">
                        {cartao.nome}
                      </p>
                      <p className="text-xs text-muted-foreground">
                        {Math.round(percentual)}% do limite
                      </p>
                    </div>
                    <span className="text-sm font-semibold text-foreground">
                      {formatarValor(cartao.faturaAtual)}
                    </span>
                  </div>
                </div>
              )
            })}
          </div>
        )}
      </HeroMetricCard>
    ),
    "investimentos-nacionais": (
      <HeroMetricCard titulo="Investimentos Nacionais">
        {investimentosNacionais.length === 0 ? (
          <EstadoVazioCard
            titulo="Nenhum investimento"
            descricao="Conecte suas contas de investimento"
            icon={<IconTrendingUp className="size-6" />}
          />
        ) : (
          <div className="space-y-3">
            <div>
              <p className="text-2xl font-semibold tracking-tight text-foreground">
                {formatarValor(totalInvestimentosNacionais)}
              </p>
              <p className="mt-1 text-xs text-muted-foreground">
                {investimentosNacionais.length} contas de investimento
              </p>
            </div>
            {investimentosNacionais.slice(0, 3).map((conta) => (
              <div
                key={conta.id}
                className="rounded-md border border-border/50 bg-muted/10 p-3"
              >
                <div className="flex items-center justify-between gap-3">
                  <div className="flex min-w-0 items-center gap-3">
                    <LogoBanco instituicao={conta.instituicao} tamanho="sm" />
                    <span className="truncate text-sm text-foreground/85">
                      {conta.nome}
                    </span>
                  </div>
                  <span className="text-sm font-semibold text-foreground">
                    {formatarValor(conta.saldoAtual)}
                  </span>
                </div>
              </div>
            ))}
          </div>
        )}
      </HeroMetricCard>
    ),
    "investimentos-internacionais": (
      <HeroMetricCard titulo="Investimentos Internacionais">
        {totalInvestimentosInternacionais === 0 ? (
          <EstadoVazioCard
            titulo="Nenhum investimento"
            descricao="Conecte suas corretoras internacionais"
            icon={<IconTrendingUp className="size-6" />}
          />
        ) : (
          <div className="space-y-3">
            <p className="text-2xl font-semibold tracking-tight text-foreground">
              {formatarValor(totalInvestimentosInternacionais)}
            </p>
          </div>
        )}
      </HeroMetricCard>
    ),
    comparacao: null,
    categorias: null,
    orcamento: null,
    revisar: null,
    transacoes: null,
    "principais-categorias": null,
    "evolucao-grupo": null,
    "despesas-grupo": null,
  }

  return (
    <div className="space-y-6 bg-background px-6 py-6 md:px-8">
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-2 text-sm text-muted-foreground">
          <span className="text-lg font-semibold text-foreground/85">
            Bem vindo de volta, {primeiroNome}!
          </span>
        </div>

        <Popover>
          <PopoverTrigger asChild>
            <Button
              size="sm"
              variant="outline"
              className="h-11 rounded-md border-border/70 bg-background px-4 shadow-sm"
            >
              <IconLayoutGrid className="size-4" />
              Customizar
              <span className="ml-1 inline-flex size-5 items-center justify-center rounded-md bg-muted text-[11px] font-semibold text-muted-foreground">
                {totalWidgetsAtivos}
              </span>
            </Button>
          </PopoverTrigger>
          <PopoverContent
            align="end"
            sideOffset={10}
            className="z-[99999] w-72 p-0"
          >
            <div className="border-b border-border p-3">
              <h3 className="text-sm font-medium text-foreground">
                Widgets do Dashboard
              </h3>
              <p className="mt-0.5 text-xs text-muted-foreground">
                Escolha quais widgets exibir
              </p>
            </div>

            <div className="max-h-[320px] space-y-0.5 overflow-y-auto p-2">
              {secoesConfiguraveis.map((secao) => (
                <label
                  key={secao.id}
                  htmlFor={`widget-${secao.id}`}
                  className="flex cursor-pointer items-start gap-3 rounded-md p-2 transition-colors hover:bg-muted/50"
                >
                  <Checkbox
                    id={`widget-${secao.id}`}
                    checked={configuracaoSecoes[secao.id]}
                    onCheckedChange={(checked) =>
                      setConfiguracaoSecoes((atual) => ({
                        ...atual,
                        [secao.id]: checked === true,
                      }))
                    }
                    aria-label={`Alternar ${secao.titulo}`}
                    className="mt-0.5"
                  />
                  <div className="min-w-0">
                    <p className="text-sm font-medium leading-tight text-foreground">
                      {secao.titulo}
                    </p>
                    <p className="mt-0.5 text-xs text-muted-foreground">
                      {secao.descricao}
                    </p>
                  </div>
                </label>
              ))}
            </div>
          </PopoverContent>
        </Popover>
      </div>

      {transacoesQuery.isError ? (
        <Card className="rounded-[20px] border-destructive/30 bg-destructive/5">
          <CardContent className="p-4 text-sm text-destructive">
            Nao foi possivel carregar o dashboard completamente agora. Os blocos
            abaixo continuam usando os dados disponiveis.
          </CardContent>
        </Card>
      ) : null}

      {secoesHeroVisiveis.length > 0 ? (
        <section>
          <div
            className="grid gap-5"
            style={{
              gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 260px), 1fr))",
            }}
          >
            {secoesHeroVisiveis.map((sectionId) => (
              <div key={sectionId} className="min-w-0">
                {cardsHero[sectionId]}
              </div>
            ))}
          </div>
        </section>
      ) : null}

      {secoesDetalheVisiveis.length > 0 ? (
        <section className="grid gap-5 xl:grid-cols-3">
          {configuracaoSecoes.comparacao ? (
            <CardBase
              titulo={tituloComparacao}
              action={
                <div className="inline-flex rounded-md border border-border/60 bg-background/60 p-1">
                  <button
                    type="button"
                    className={cn(
                      "rounded-md px-3 py-1 text-xs font-medium transition-colors",
                      modoComparacao === "despesa"
                        ? "bg-secondary text-foreground"
                        : "text-muted-foreground hover:text-foreground"
                    )}
                    onClick={() => setModoComparacao("despesa")}
                  >
                    Despesa
                  </button>
                  <button
                    type="button"
                    className={cn(
                      "rounded-md px-3 py-1 text-xs font-medium transition-colors",
                      modoComparacao === "receita"
                        ? "bg-secondary text-foreground"
                        : "text-muted-foreground hover:text-foreground"
                    )}
                    onClick={() => setModoComparacao("receita")}
                  >
                    Receita
                  </button>
                </div>
              }
              className="xl:col-span-2"
            >
              <div className="space-y-5">
                <div>
                  <p className="text-4xl font-semibold tracking-tight text-foreground">
                    {formatarValor(valorAtualComparacao)}
                  </p>
                  <div className="mt-3 flex flex-wrap items-center gap-2 text-sm">
                    <span
                      className={cn(
                        "font-semibold",
                        comparacaoFavoravel
                          ? "text-emerald-400"
                          : "text-destructive"
                      )}
                    >
                      {formatarPercentual(variacaoComparacao ?? 0)}
                    </span>
                    <span className="text-muted-foreground">
                      vs {formatarValor(valorAnteriorComparacao)} mes anterior
                    </span>
                  </div>
                  <p
                    className={cn(
                      "mt-2 text-sm",
                      comparacaoFavoravel
                        ? "text-emerald-400"
                        : "text-destructive"
                    )}
                  >
                    {modoComparacao === "despesa"
                      ? comparacaoFavoravel
                        ? `Economizou ${formatarValor(diferencaComparacao)}`
                        : `Gastou ${formatarValor(diferencaComparacao)} a mais`
                      : comparacaoFavoravel
                        ? `Cresceu ${formatarValor(diferencaComparacao)}`
                        : `Recebeu ${formatarValor(diferencaComparacao)} a menos`}
                  </p>
                </div>

                <div className="h-[340px]">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={comparacaoAcumulada}>
                      <CartesianGrid
                        stroke="rgba(148,163,184,0.08)"
                        strokeDasharray="3 6"
                        vertical={false}
                      />
                      <XAxis
                        dataKey="dia"
                        tickLine={false}
                        axisLine={false}
                        tick={{
                          fill: "var(--color-muted-foreground)",
                          fontSize: 12,
                        }}
                      />
                      <YAxis
                        tickLine={false}
                        axisLine={false}
                        tick={{
                          fill: "var(--color-muted-foreground)",
                          fontSize: 12,
                        }}
                        tickFormatter={(valor) => `${simboloMoeda} ${valor}`}
                      />
                      <Tooltip
                        cursor={{
                          stroke: "rgba(255,255,255,0.5)",
                          strokeWidth: 1,
                        }}
                        content={
                          <TooltipComparacao formatarValor={formatarValor} />
                        }
                      />
                      <ReferenceLine
                        x={String(diaAtual)}
                        stroke="rgba(255,255,255,0.5)"
                        strokeWidth={1}
                      />
                      <Line
                        type="monotone"
                        dataKey="atual"
                        stroke="#36E58A"
                        strokeWidth={3}
                        dot={false}
                        connectNulls={false}
                        activeDot={{
                          r: 6,
                          fill: "#36E58A",
                          stroke: "#ffffff",
                          strokeWidth: 2,
                        }}
                      />
                      <Line
                        type="monotone"
                        dataKey="anterior"
                        stroke="#7E8799"
                        strokeDasharray="8 6"
                        strokeWidth={2.4}
                        dot={false}
                        activeDot={{
                          r: 5,
                          fill: "#7E8799",
                          stroke: "#ffffff",
                          strokeWidth: 2,
                        }}
                      />
                    </LineChart>
                  </ResponsiveContainer>
                </div>

                <div className="flex items-center justify-center gap-5 text-xs text-muted-foreground">
                  <div className="flex items-center gap-2">
                    <span className="size-2 rounded-md bg-emerald-400" />
                    <span>Mes atual</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="size-2 rounded-md bg-slate-400" />
                    <span>Mes passado</span>
                  </div>
                </div>
              </div>
            </CardBase>
          ) : null}

          {configuracaoSecoes.categorias ? (
            <CardBase titulo="Gastos por Categoria">
              <div className="space-y-4">
                <div className="relative flex items-center justify-center">
                  <div className="relative h-[220px] w-[220px]">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={gastosPorCategoria}
                          dataKey="valor"
                          nameKey="categoria"
                          innerRadius={62}
                          outerRadius={92}
                          paddingAngle={3}
                          strokeWidth={0}
                        >
                          {gastosPorCategoria.map((item) => (
                            <Cell key={item.categoria} fill={item.cor} />
                          ))}
                        </Pie>
                        <Tooltip
                          content={
                            <TooltipPadrao formatarValor={formatarValor} />
                          }
                        />
                      </PieChart>
                    </ResponsiveContainer>
                    <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
                      <span className="text-xs text-muted-foreground">
                        Total
                      </span>
                      <span className="text-4xl font-semibold text-foreground">
                        {despesas >= 1000
                          ? `${simboloMoeda} ${(despesas / 1000).toFixed(1)}K`
                          : formatarValor(despesas)}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="space-y-2">
                  {gastosPorCategoria.slice(0, 5).map((item) => (
                    <div
                      key={item.categoria}
                      className="flex items-center gap-3 rounded-lg p-2 transition-colors hover:bg-muted/40"
                    >
                      <div className="flex items-center gap-2">
                        <span className="text-lg">{item.emoji}</span>
                        <span
                          className="size-2 rounded-md"
                          style={{ backgroundColor: item.cor }}
                        />
                      </div>
                      <span className="flex-1 truncate text-sm text-foreground/90">
                        {item.categoria}
                      </span>
                      <div className="shrink-0 text-right">
                        <span className="text-sm font-medium text-foreground">
                          {formatarValor(item.valor)}
                        </span>
                        <span className="ml-2 text-xs text-muted-foreground">
                          {item.percentual}%
                        </span>
                      </div>
                    </div>
                  ))}

                  <button
                    type="button"
                    className="w-full py-2 text-center text-xs text-muted-foreground transition-colors hover:text-foreground"
                  >
                    Ver todas as {gastosPorCategoria.length} categorias →
                  </button>
                </div>
              </div>
            </CardBase>
          ) : null}

          {configuracaoSecoes.orcamento ? (
            <CardBase
              titulo="Gastos Mensal vs Orcamento"
              action={
                <button
                  type="button"
                  className="text-xs font-medium tracking-wide text-muted-foreground/70 transition-colors hover:text-muted-foreground"
                >
                  ORCAMENTO →
                </button>
              }
            >
              <div className="flex min-h-[320px] flex-col items-center justify-center gap-4 py-6">
                <IconTarget className="size-16 text-muted-foreground/30" />
                <div className="space-y-1 text-center">
                  <p className="text-sm font-semibold text-foreground">
                    Nenhum orcamento encontrado
                  </p>
                  <p className="text-xs text-muted-foreground">
                    Crie seu primeiro orcamento para{" "}
                    {formatarRotuloMes(inicioMesAtual)}
                  </p>
                </div>
                <Button className="bg-orange-500 hover:bg-orange-600">
                  Criar Orcamento
                </Button>
              </div>
            </CardBase>
          ) : null}

          {configuracaoSecoes.revisar ? (
            <CardBase
              titulo={
                <div className="flex items-center gap-2.5">
                  <span>Para Revisar</span>
                  <span className="inline-flex min-w-[22px] items-center justify-center rounded-md bg-amber-100 px-1.5 py-0.5 text-[11px] font-semibold text-amber-700 dark:bg-amber-900/40 dark:text-amber-300">
                    {transacoesParaRevisarBase.length > 0
                      ? transacoesParaRevisarBase.length
                      : transacoesParaRevisar.length}
                  </span>
                </div>
              }
              action={
                <button
                  type="button"
                  className="flex items-center gap-1 rounded-lg px-2 py-1 text-[13px] font-medium text-muted-foreground transition-colors hover:bg-muted/40 hover:text-foreground"
                >
                  <span>Ver todas</span>
                  <IconChevronRight className="size-4" />
                </button>
              }
            >
              <p className="mb-3 text-[13px] text-muted-foreground">
                Categorize ou confirme estes lancamentos
              </p>
              <div className="-mx-2 space-y-0.5">
                {transacoesParaRevisar.map((item) => (
                  <button
                    key={`revisar-${item.id}`}
                    type="button"
                    className="group flex w-full items-center gap-3 rounded-md px-3 py-2.5 text-left transition-all hover:bg-amber-50/70 dark:hover:bg-amber-900/15"
                  >
                    <div className="relative shrink-0">
                      <div className="flex size-10 items-center justify-center rounded-md bg-muted/40 ring-1 ring-black/[0.04] dark:ring-white/[0.06]">
                        <LogoBanco
                          instituicao={item.contaInstituicao}
                          tamanho="sm"
                        />
                      </div>
                      <div className="absolute -right-0.5 -bottom-0.5 flex size-4 items-center justify-center rounded-md bg-amber-400 ring-2 ring-background">
                        <span className="size-1.5 rounded-md bg-white" />
                      </div>
                    </div>
                    <div className="min-w-0 flex-1 py-0.5">
                      <p className="truncate text-[14px] leading-snug font-medium text-foreground">
                        {item.descricao}
                      </p>
                      <p className="mt-0.5 truncate text-[12px] text-muted-foreground">
                        {item.conta}
                        <span className="mx-1.5 opacity-40">·</span>
                        {formatarData(item.data)}
                      </p>
                    </div>
                    <div className="flex shrink-0 items-center gap-2">
                      <div className="text-right">
                        <p
                          className={cn(
                            "text-[14px] font-semibold tracking-tight",
                            item.tipo === "receita"
                              ? "text-emerald-500"
                              : "text-foreground"
                          )}
                        >
                          {item.tipo === "receita" ? "+" : "-"}{" "}
                          {formatarValor(item.valor)}
                        </p>
                      </div>
                      <IconChevronRight className="size-4 text-muted-foreground/50 transition-colors group-hover:text-muted-foreground" />
                    </div>
                  </button>
                ))}
              </div>
            </CardBase>
          ) : null}

          {configuracaoSecoes.transacoes ? (
            <CardBase
              titulo="Transacoes"
              action={
                <button
                  type="button"
                  className="text-xs font-medium text-muted-foreground/70 transition-colors hover:text-muted-foreground"
                >
                  Todas transacoes →
                </button>
              }
            >
              <p className="mb-3 text-[13px] text-muted-foreground">
                Mais recentes
              </p>
              <div className="space-y-2">
                {transacoesOrdenadas.slice(0, 5).map((item) => (
                  <div
                    key={`transacao-${item.id}`}
                    className="flex items-center justify-between gap-3 rounded-md py-2"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <LogoBanco
                        instituicao={item.contaInstituicao}
                        tamanho="sm"
                      />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-medium text-foreground">
                          {item.descricao}
                        </p>
                        <p className="truncate text-xs text-muted-foreground">
                          {item.categoria}
                          <span className="mx-1.5 opacity-40">·</span>
                          {formatarData(item.data)}
                        </p>
                      </div>
                    </div>
                    <span
                      className={cn(
                        "shrink-0 text-sm font-semibold",
                        item.tipo === "receita"
                          ? "text-emerald-500"
                          : "text-destructive"
                      )}
                    >
                      {item.tipo === "receita" ? "+" : "-"}
                      {formatarValor(item.valor)}
                    </span>
                  </div>
                ))}
              </div>
            </CardBase>
          ) : null}

          {configuracaoSecoes["principais-categorias"] ? (
            <CardBase
              titulo="PRINCIPAIS CATEGORIAS"
              action={
                <button
                  type="button"
                  className="flex items-center gap-1 text-xs font-medium text-muted-foreground/70 transition-colors hover:text-muted-foreground"
                >
                  Ver mais
                  <IconChevronRight className="size-3.5" />
                </button>
              }
              className="xl:col-span-2"
            >
              <div className="space-y-2">
                <div className="grid grid-cols-[minmax(0,1.5fr)_110px_minmax(160px,1fr)_82px_90px] gap-4 px-4 pb-2 text-[11px] text-muted-foreground">
                  <span>Categoria</span>
                  <span className="text-right">Atual</span>
                  <span>vs Anterior</span>
                  <span className="text-right">Var.</span>
                  <span className="text-right">Anterior</span>
                </div>

                {categoriasPrincipais.map((item) => (
                  <div
                    key={item.categoria}
                    className="grid grid-cols-[minmax(0,1.5fr)_110px_minmax(160px,1fr)_82px_90px] items-center gap-4 rounded-md px-4 py-2.5 transition-colors hover:bg-muted/30"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <span
                        className="size-2.5 rounded-md"
                        style={{ backgroundColor: item.cor }}
                      />
                      <span className="shrink-0 text-sm">{item.emoji}</span>
                      <span className="truncate text-sm font-medium text-foreground">
                        {item.categoria}
                      </span>
                    </div>

                    <div className="text-right text-sm font-semibold text-foreground">
                      {formatarValor(item.valor)}
                    </div>

                    <div className="h-3 rounded-md bg-muted/50">
                      <div
                        className={cn(
                          "h-full rounded-md",
                          item.variacao !== null && item.variacao > 0
                            ? "bg-red-500"
                            : "bg-emerald-500"
                        )}
                        style={{ width: `${Math.max(item.barra, 6)}%` }}
                      />
                    </div>

                    <div className="text-right">
                      <Badge variant={variantPorVariacao(item.variacao)}>
                        {item.variacao === null
                          ? "novo"
                          : formatarPercentual(item.variacao)}
                      </Badge>
                    </div>

                    <div className="text-right text-sm text-muted-foreground">
                      {item.anterior > 0 ? formatarValor(item.anterior) : "--"}
                    </div>
                  </div>
                ))}
              </div>
            </CardBase>
          ) : null}

          {configuracaoSecoes["evolucao-grupo"] ? (
            <CardBase
              titulo="Evolucao por Grupo"
              action={
                <Select
                  value={grupoEfetivo || "__vazio__"}
                  onValueChange={setGrupoSelecionado}
                >
                  <SelectTrigger className="h-10 w-[170px] rounded-md border-border/60 bg-background/60">
                    <SelectValue placeholder="Selecione um grupo" />
                  </SelectTrigger>
                  <SelectContent>
                    {gruposDisponiveis.length === 0 ? (
                      <SelectItem value="__vazio__" disabled>
                        Nenhum grupo
                      </SelectItem>
                    ) : (
                      gruposDisponiveis.map((grupo) => (
                        <SelectItem key={grupo} value={grupo}>
                          {grupo}
                        </SelectItem>
                      ))
                    )}
                  </SelectContent>
                </Select>
              }
            >
              {grupoEfetivo ? (
                <div className="space-y-4">
                  <div className="h-[260px]">
                    <ResponsiveContainer width="100%" height="100%">
                      <AreaChart data={serieGrupoSelecionado}>
                        <CartesianGrid
                          stroke="rgba(148,163,184,0.08)"
                          strokeDasharray="3 6"
                          vertical={false}
                        />
                        <XAxis
                          dataKey="mes"
                          tickLine={false}
                          axisLine={false}
                          tick={{
                            fill: "var(--color-muted-foreground)",
                            fontSize: 12,
                          }}
                        />
                        <YAxis
                          tickLine={false}
                          axisLine={false}
                          tick={{
                            fill: "var(--color-muted-foreground)",
                            fontSize: 12,
                          }}
                          tickFormatter={(valor) => `${simboloMoeda} ${valor}`}
                        />
                        <Tooltip
                          content={
                            <TooltipPadrao formatarValor={formatarValor} />
                          }
                        />
                        <Area
                          type="monotone"
                          dataKey="valor"
                          stroke="#36E58A"
                          fill="rgba(54,229,138,0.18)"
                          strokeWidth={2.5}
                        />
                      </AreaChart>
                    </ResponsiveContainer>
                  </div>
                </div>
              ) : (
                <div className="flex min-h-[300px] items-center justify-center text-center text-muted-foreground">
                  Selecione um grupo para ver a evolucao
                </div>
              )}
            </CardBase>
          ) : null}

          {configuracaoSecoes["despesas-grupo"] ? (
            <CardBase titulo="Despesas por Grupo" className="xl:col-span-2">
              <div className="space-y-4">
                <div className="h-[340px]">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={despesasPorGrupoMensal}>
                      <CartesianGrid
                        stroke="rgba(148,163,184,0.08)"
                        strokeDasharray="3 6"
                        vertical={false}
                      />
                      <XAxis
                        dataKey="mes"
                        tickLine={false}
                        axisLine={false}
                        tick={{
                          fill: "var(--color-muted-foreground)",
                          fontSize: 12,
                        }}
                      />
                      <YAxis
                        tickLine={false}
                        axisLine={false}
                        tick={{
                          fill: "var(--color-muted-foreground)",
                          fontSize: 12,
                        }}
                        tickFormatter={(valor) => `${valor / 1000} mil`}
                      />
                      <Tooltip
                        content={
                          <TooltipPadrao formatarValor={formatarValor} />
                        }
                      />
                      {categoriasStack.map((categoria, indice) => (
                        <Bar
                          key={categoria}
                          dataKey={categoria}
                          stackId="despesas"
                          fill={
                            paletaCategorias[indice % paletaCategorias.length]
                          }
                          radius={
                            indice === categoriasStack.length - 1
                              ? [4, 4, 0, 0]
                              : [0, 0, 0, 0]
                          }
                        />
                      ))}
                    </BarChart>
                  </ResponsiveContainer>
                </div>

                <div className="flex flex-wrap justify-center gap-x-3 gap-y-1">
                  {categoriasStack.map((categoria, indice) => (
                    <button
                      key={categoria}
                      type="button"
                      className="flex items-center gap-1 text-[11px] text-muted-foreground transition-colors hover:text-foreground"
                    >
                      <span
                        className="inline-block size-2.5 rounded-md"
                        style={{
                          backgroundColor:
                            paletaCategorias[indice % paletaCategorias.length],
                        }}
                      />
                      <span>{obterEmojiCategoria(categoria)}</span>
                      <span>{categoria}</span>
                    </button>
                  ))}
                </div>
              </div>
            </CardBase>
          ) : null}
        </section>
      ) : null}
    </div>
  )
}
