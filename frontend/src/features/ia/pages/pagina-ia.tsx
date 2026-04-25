import { IconBulb, IconMessageCircle2, IconRobot } from "@tabler/icons-react"

import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card"
import { Textarea } from "@/components/ui/textarea"
import { dadosIniciais } from "@/shared/lib/dados-mock"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"

export function PaginaIa() {
  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="IA financeira"
        descricao="Espaco para chat, insights e automacoes baseadas em historico."
      />

      <section className="grid gap-4 xl:grid-cols-[1.15fr_0.85fr]">
        <Card>
          <CardHeader>
            <CardTitle>Assistente financeiro</CardTitle>
            <CardDescription>
              Interface inicial para perguntas do tipo "quanto gastei este mes?".
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="rounded-xl border border-border/70 bg-muted/20 p-4">
              <div className="mb-2 flex items-center gap-2">
                <IconRobot className="size-4 text-primary" />
                <p className="text-sm font-medium">Resumo automatico</p>
              </div>
              <p className="text-sm text-muted-foreground">
                Neste mes, seu maior aumento foi em transporte e lazer. O saldo
                projetado segue positivo.
              </p>
            </div>
            <Textarea placeholder="Pergunte algo como: quanto gastei em restaurantes este mes?" />
            <div className="flex items-center justify-between">
              <span className="text-xs text-muted-foreground">
                Integracao preparada para Gemini com fallback posterior.
              </span>
              <Button>
                <IconMessageCircle2 />
                Consultar IA
              </Button>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Insights da semana</CardTitle>
            <CardDescription>
              Alertas e oportunidades detectados pelos dados atuais.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            {dadosIniciais.insights.map((insight) => (
              <div
                key={insight.titulo}
                className="rounded-xl border border-border/70 p-4"
              >
                <div className="mb-2 flex items-center justify-between gap-3">
                  <div className="flex items-center gap-2">
                    <IconBulb className="size-4 text-primary" />
                    <p className="text-sm font-medium">{insight.titulo}</p>
                  </div>
                  <Badge variant="secondary">{insight.impacto}</Badge>
                </div>
                <p className="text-xs text-muted-foreground">
                  {insight.descricao}
                </p>
              </div>
            ))}
          </CardContent>
        </Card>
      </section>
    </div>
  )
}
