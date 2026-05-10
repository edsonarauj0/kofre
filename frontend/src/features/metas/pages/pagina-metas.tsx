import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts"
import { IconAward, IconTargetArrow } from "@tabler/icons-react"

import { useAuth } from "@/app/auth"
import { usePerfilFinanceiro } from "@/app/perfil-financeiro"
import { Badge } from "@/components/ui/badge"
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card"
import { Progress } from "@/components/ui/progress"
import { LogoBanco } from "@/shared/components/logo-banco"
import { obterDadosDoPerfilFinanceiro } from "@/shared/lib/dados-por-perfil"
import { formatarData, formatarMoeda } from "@/shared/lib/formatadores"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"

export function PaginaMetas() {
  const { nome, email } = useAuth()
  const { perfilAtivo } = usePerfilFinanceiro()
  const dadosPerfil = obterDadosDoPerfilFinanceiro(perfilAtivo, nome, email)
  const contasPorNome = new Map(
    dadosPerfil.contas.map((conta) => [conta.nome, conta])
  )

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="Metas financeiras"
        descricao="Planejamento de objetivos com contribuicao recorrente e projecao."
      />

      <section className="grid gap-4 xl:grid-cols-[1.1fr_1fr]">
        <Card>
          <CardHeader>
            <CardTitle>Projecao de alcance</CardTitle>
            <CardDescription>
              Estimativa mensal baseada na contribuicao atual.
            </CardDescription>
          </CardHeader>
          <CardContent className="h-80">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart
                data={dadosPerfil.metas.map((meta) => ({
                  nome: meta.nome,
                  atual: meta.valorAtual,
                  alvo: meta.valorAlvo,
                }))}
              >
                <CartesianGrid vertical={false} strokeDasharray="3 3" />
                <XAxis dataKey="nome" tickLine={false} axisLine={false} />
                <YAxis tickLine={false} axisLine={false} />
                <Tooltip />
                <Bar dataKey="atual" fill="var(--color-chart-2)" radius={[8, 8, 0, 0]} />
                <Bar dataKey="alvo" fill="var(--color-chart-4)" radius={[8, 8, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Gamificacao</CardTitle>
            <CardDescription>
              Sinais de consistencia das suas contribuicoes.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="rounded-md border border-border/70 p-4">
              <div className="mb-2 flex items-center gap-2">
                <IconAward className="size-4 text-primary" />
                <p className="text-sm font-semibold">Badge de consistencia</p>
              </div>
              <p className="text-xs text-muted-foreground">
                6 meses seguidos contribuindo para metas prioritarias.
              </p>
            </div>
            <div className="rounded-md border border-border/70 p-4">
              <div className="mb-2 flex items-center gap-2">
                <IconTargetArrow className="size-4 text-primary" />
                <p className="text-sm font-semibold">Streak atual</p>
              </div>
              <p className="text-2xl font-semibold">18 semanas</p>
            </div>
          </CardContent>
        </Card>
      </section>

      <Card>
        <CardHeader>
          <CardTitle>Carteira de metas</CardTitle>
          <CardDescription>
            Status individual, conta vinculada e prazo final.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {dadosPerfil.metas.map((meta) => {
            const percentual = (meta.valorAtual / meta.valorAlvo) * 100
            const contaVinculada = contasPorNome.get(meta.conta)
            return (
              <div
                key={meta.id}
                className="rounded-md border border-border/70 p-4"
              >
                <div className="mb-3 flex flex-col gap-2 md:flex-row md:items-center md:justify-between">
                  <div>
                    <p className="text-sm font-semibold">{meta.nome}</p>
                    <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                      <span>Conta vinculada:</span>
                      <div className="flex items-center gap-2">
                        <LogoBanco instituicao={contaVinculada?.instituicao} tamanho="sm" />
                        <span>{meta.conta}</span>
                      </div>
                      <span>• Prazo {formatarData(meta.prazo)}</span>
                    </div>
                  </div>
                  <Badge variant="secondary">{meta.status}</Badge>
                </div>
                <Progress value={percentual} />
                <div className="mt-3 flex items-center justify-between text-xs text-muted-foreground">
                  <span>
                    {formatarMoeda(meta.valorAtual)} de {formatarMoeda(meta.valorAlvo)}
                  </span>
                  <span>Contribuicao mensal {formatarMoeda(meta.contribuicaoMensal)}</span>
                </div>
              </div>
            )
          })}
          {dadosPerfil.metas.length === 0 ? (
            <div className="rounded-md border border-border/70 p-4 text-sm text-muted-foreground">
              Este perfil ainda nao possui metas cadastradas.
            </div>
          ) : null}
        </CardContent>
      </Card>
    </div>
  )
}
