import { IconAlertTriangle, IconScale } from "@tabler/icons-react"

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
import { obterDadosDoPerfilFinanceiro } from "@/shared/lib/dados-por-perfil"
import { formatarMoeda } from "@/shared/lib/formatadores"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"

export function PaginaOrcamentos() {
  const { nome, email } = useAuth()
  const { perfilAtivo } = usePerfilFinanceiro()
  const dadosPerfil = obterDadosDoPerfilFinanceiro(perfilAtivo, nome, email)

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="Orcamentos"
        descricao="Planejado vs realizado com alertas graduais de consumo."
      />

      <Card>
        <CardHeader>
          <CardTitle>Metodo 50/30/20</CardTitle>
          <CardDescription>
            Recomendacao assistida para distribuicao da renda mensal.
          </CardDescription>
        </CardHeader>
        <CardContent className="grid gap-4 md:grid-cols-3">
          {[
            { nome: "Essenciais", valor: "50%", descricao: "Moradia, contas e saude" },
            { nome: "Estilo de vida", valor: "30%", descricao: "Lazer, viagens e compras" },
            { nome: "Investimentos", valor: "20%", descricao: "Metas e reserva" },
          ].map((item) => (
            <div
              key={item.nome}
              className="rounded-md border border-border/70 p-4"
            >
              <div className="mb-3 flex items-center justify-between">
                <p className="text-sm font-medium">{item.nome}</p>
                <IconScale className="size-4 text-muted-foreground" />
              </div>
              <p className="text-2xl font-semibold">{item.valor}</p>
              <p className="mt-1 text-xs text-muted-foreground">
                {item.descricao}
              </p>
            </div>
          ))}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Comparativo por categoria</CardTitle>
          <CardDescription>
            Monitoramento do consumo e dos limites configurados.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {dadosPerfil.orcamentos.map((orcamento) => {
            const percentual = (orcamento.realizado / orcamento.planejado) * 100
            const excedeu = percentual >= 100
            return (
              <div
                key={orcamento.id}
                className="rounded-md border border-border/70 p-4"
              >
                <div className="mb-3 flex flex-col gap-2 md:flex-row md:items-center md:justify-between">
                  <div>
                    <p className="text-sm font-semibold">{orcamento.categoria}</p>
                    <p className="text-xs text-muted-foreground">
                      Planejado {formatarMoeda(orcamento.planejado)} • Realizado{" "}
                      {formatarMoeda(orcamento.realizado)}
                    </p>
                  </div>
                  <Badge variant={excedeu ? "destructive" : "secondary"}>
                    Alerta {orcamento.alerta}%
                  </Badge>
                </div>
                <Progress value={percentual} />
                {excedeu ? (
                  <div className="mt-3 flex items-center gap-2 text-xs text-destructive">
                    <IconAlertTriangle className="size-4" />
                    Categoria acima do limite mensal configurado.
                  </div>
                ) : null}
              </div>
            )
          })}
          {dadosPerfil.orcamentos.length === 0 ? (
            <div className="rounded-md border border-border/70 p-4 text-sm text-muted-foreground">
              Este perfil ainda nao possui orcamentos configurados.
            </div>
          ) : null}
        </CardContent>
      </Card>
    </div>
  )
}
