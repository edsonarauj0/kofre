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
  IconArrowUpRight,
  IconChartDonut3,
  IconPigMoney,
  IconReceipt2,
} from "@tabler/icons-react"

import { listarContasApi } from "@/features/contas/api/contas-api"
import {
  listarCategoriasApi,
  listarTransacoesApi,
} from "@/features/transacoes/api/transacoes-api"
import { Badge } from "@/components/ui/badge"
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card"
import { Progress } from "@/components/ui/progress"
import { dadosIniciais } from "@/shared/lib/dados-mock"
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

function obterDataLocal(dataIso: string) {
  const [ano, mes, dia] = dataIso.split("-").map(Number)
  return new Date(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)
}

function obterNomeMesAtual() {
  return new Intl.DateTimeFormat("pt-BR", { month: "long" }).format(new Date())
}

export function PaginaDashboard() {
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
  const { metas, orcamentos, saude, serieMensal, gastosPorCategoria } = dadosIniciais
  const transacoes = transacoesQuery.data ?? dadosIniciais.transacoes
  const agora = new Date()
  const mesAtual = agora.getMonth()
  const anoAtual = agora.getFullYear()
  const transacoesDoMes = transacoes.filter((item) => {
    const data = obterDataLocal(item.data)
    return data.getMonth() === mesAtual && data.getFullYear() === anoAtual
  })
  const nomeMesAtual = obterNomeMesAtual()

  const receitas = transacoesDoMes
    .filter((item) => item.tipo === "receita")
    .reduce((total, item) => total + item.valor, 0)
  const despesas = transacoesDoMes
    .filter((item) => item.tipo === "despesa")
    .reduce((total, item) => total + item.valor, 0)
  const saldo = receitas - despesas

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="Dashboard principal"
        descricao="Resumo mensal, gastos por categoria, metas e saude financeira em uma unica visao."
      />
      {transacoesQuery.isError ? (
        <Card>
          <CardContent className="p-5 text-sm text-destructive">
            Nao foi possivel carregar os dados reais do backend. Exibindo dados
            locais onde necessario.
          </CardContent>
        </Card>
      ) : null}

      <section className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
        <CardMetrica
          titulo="Receitas do mes"
          valor={formatarMoeda(receitas)}
          apoio={`Entradas consolidadas em ${nomeMesAtual}`}
          tendencia={formatarPercentual(12.4)}
          icone={<IconArrowUpRight className="size-4" />}
        />
        <CardMetrica
          titulo="Despesas do mes"
          valor={formatarMoeda(despesas)}
          apoio="Saidas registradas e confirmadas"
          tendencia={formatarPercentual(-4.2)}
          icone={<IconReceipt2 className="size-4" />}
        />
        <CardMetrica
          titulo="Saldo projetado"
          valor={formatarMoeda(
            contasQuery.data?.reduce((total, conta) => total + conta.saldoAtual, 0) ??
              saldo
          )}
          apoio="Margem disponivel no fechamento"
          tendencia={formatarPercentual(7.1)}
          icone={<IconPigMoney className="size-4" />}
        />
        <CardMetrica
          titulo="Saude financeira"
          valor={`${saude.pontuacao}/100`}
          apoio={saude.resumo}
          tendencia={saude.nivel}
          icone={<IconChartDonut3 className="size-4" />}
        />
      </section>

      <section className="grid gap-4 xl:grid-cols-[1.6fr_1fr]">
        <Card>
          <CardHeader>
            <CardTitle>Evolucao do saldo</CardTitle>
            <CardDescription>Ultimos 12 meses</CardDescription>
          </CardHeader>
          <CardContent className="h-80">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={serieMensal}>
                <XAxis dataKey="mes" tickLine={false} axisLine={false} />
                <YAxis tickLine={false} axisLine={false} />
                <Tooltip />
                <Line
                  dataKey="saldo"
                  stroke="var(--color-primary)"
                  strokeWidth={2.5}
                  dot={false}
                />
              </LineChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Distribuicao de gastos</CardTitle>
            <CardDescription>Composicao por categoria</CardDescription>
          </CardHeader>
          <CardContent className="h-80">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={gastosPorCategoria}
                  dataKey="valor"
                  nameKey="categoria"
                  innerRadius={60}
                  outerRadius={90}
                  paddingAngle={3}
                >
                  {gastosPorCategoria.map((item, indice) => (
                    <Cell key={item.categoria} fill={cores[indice % cores.length]} />
                  ))}
                </Pie>
                <Tooltip />
              </PieChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>
      </section>

      <section className="grid gap-4 xl:grid-cols-[1.2fr_1fr_1fr]">
        <Card>
          <CardHeader>
            <CardTitle>Transacoes recentes</CardTitle>
            <CardDescription>Ultimos lancamentos processados</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            {transacoes.slice(0, 4).map((item) => (
              <div
                key={item.id}
                className="flex items-center justify-between rounded-lg border border-border/70 px-3 py-3"
              >
                <div>
                  <p className="text-sm font-medium">{item.descricao}</p>
                  <p className="text-xs text-muted-foreground">
                    {item.categoria} • {formatarData(item.data)}
                  </p>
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
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Metas em andamento</CardTitle>
            <CardDescription>Progresso das prioridades financeiras</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {metas.map((meta) => {
              const progresso = (meta.valorAtual / meta.valorAlvo) * 100
              return (
                <div key={meta.id} className="space-y-2">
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
                </div>
              )
            })}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Orcamentos</CardTitle>
            <CardDescription>Status por categoria</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {orcamentos.map((orcamento) => {
              const percentual = (orcamento.realizado / orcamento.planejado) * 100
              return (
                <div key={orcamento.id} className="space-y-2">
                  <div className="flex items-center justify-between">
                    <p className="text-sm font-medium">{orcamento.categoria}</p>
                    <span className="text-xs text-muted-foreground">
                      {Math.round(percentual)}%
                    </span>
                  </div>
                  <Progress value={percentual} />
                </div>
              )
            })}
          </CardContent>
        </Card>
      </section>
    </div>
  )
}
