import * as React from "react"
import { useQuery } from "@tanstack/react-query"
import {
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts"
import {
  IconAdjustmentsHorizontal,
  IconArrowDownRight,
  IconChevronDown,
  IconChevronUp,
  IconCreditCard,
  IconEye,
  IconEyeOff,
  IconFilter,
  IconGripVertical,
  IconLayoutDashboard,
  IconPigMoney,
  IconWallet,
} from "@tabler/icons-react"

import { listarContasApi } from "@/features/contas/api/contas-api"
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
import { cn } from "@/lib/utils"
import { dadosIniciais } from "@/shared/lib/dados-mock"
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
type WidgetId =
  | "saldo-contas"
  | "faturas-cartao"
  | "despesas-mes"
  | "saude-financeira"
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
  { id: "saude-financeira", visivel: true, tamanho: "M" },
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
  const [filtroAtivo, setFiltroAtivo] = React.useState<FiltroDashboard>("TODOS")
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

  const { metas, orcamentos, saude, serieMensal, gastosPorCategoria, cartoes: cartoesMock } =
    dadosIniciais
  const contas = contasQuery.data ?? dadosIniciais.contas
  const transacoes = transacoesQuery.data ?? dadosIniciais.transacoes
  const cartoes = cartoesMock

  const agora = new Date()
  const mesAtual = agora.getMonth()
  const anoAtual = agora.getFullYear()
  const nomeMesAtual = obterNomeMesAtual()

  const transacoesDoMes = transacoes.filter((item) => {
    const data = obterDataLocal(item.data)
    return data.getMonth() === mesAtual && data.getFullYear() === anoAtual
  })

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
  const cartaoProximoVencimento = [...cartoes].sort(
    (a, b) => new Date(a.vencimento).getTime() - new Date(b.vencimento).getTime()
  )[0]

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
          apoio={`${cartoes.length} cartoes monitorados neste ciclo`}
          tendencia={`${cartoes.filter((cartao) => cartao.faturaAtual > 0).length} em aberto`}
          icone={<IconCreditCard className="size-5" />}
          itens={[
            {
              rotulo: "Maior fatura",
              valor: maiorFatura ? formatarMoeda(maiorFatura.faturaAtual) : "R$ 0,00",
            },
            {
              rotulo: "Vencimento mais proximo",
              valor: cartaoProximoVencimento
                ? formatarData(cartaoProximoVencimento.vencimento)
                : "-",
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
    "evolucao-saldo": {
      id: "evolucao-saldo",
      titulo: "Evolucao do saldo",
      descricao: "Ultimos 12 meses com leitura de tendencia",
      categoria: "ANALISE",
      tamanhosDisponiveis: ["G", "XL"],
      render: (tamanho) => (
        <CardWidget
          titulo="Evolucao do saldo"
          descricao="Linha principal do caixa consolidado ao longo dos ultimos 12 meses."
          acoes={<Badge variant="secondary">12 meses</Badge>}
        >
          <div className="mb-4 grid gap-3 md:grid-cols-3">
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Saldo atual</p>
              <p className="mt-1 text-lg font-semibold">
                {formatarMoeda(serieMensal.at(-1)?.saldo ?? saldoEmConta)}
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Melhor mes</p>
              <p className="mt-1 text-lg font-semibold">
                {
                  serieMensal.reduce(
                    (melhor, atual) => (atual.saldo > melhor.saldo ? atual : melhor),
                    serieMensal[0]
                  ).mes
                }
              </p>
            </div>
            <div className="border border-border/60 bg-muted/20 p-3">
              <p className="text-xs text-muted-foreground">Tendencia</p>
              <p className="mt-1 text-lg font-semibold">Crescimento gradual</p>
            </div>
          </div>
          <div className={alturaGraficoLinha(tamanho)}>
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={serieMensal}>
                <XAxis dataKey="mes" tickLine={false} axisLine={false} />
                <YAxis tickLine={false} axisLine={false} />
                <Tooltip />
                <Line
                  dataKey="saldo"
                  stroke="var(--color-primary)"
                  strokeWidth={3}
                  dot={false}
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
