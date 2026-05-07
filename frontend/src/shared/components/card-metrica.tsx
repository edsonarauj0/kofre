import type { ReactNode } from "react"

import { Badge } from "@/components/ui/badge"
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card"

export function CardMetrica({
  titulo,
  valor,
  apoio,
  tendencia,
  icone,
  itens,
}: {
  titulo: string
  valor: string
  apoio: string
  tendencia?: string
  icone: ReactNode
  itens?: { rotulo: string; valor: string }[]
}) {
  return (
    <Card className="border-border/70">
      <CardHeader className="flex flex-row items-start justify-between space-y-0">
        <div className="space-y-2">
          <CardDescription className="text-[0.72rem] uppercase tracking-[0.18em]">
            {titulo}
          </CardDescription>
          <CardTitle className="text-3xl tracking-tight">{valor}</CardTitle>
          <p className="max-w-[24ch] text-xs text-muted-foreground">{apoio}</p>
        </div>
        <div className="border border-border/70 bg-muted/30 p-3 text-muted-foreground">
          {icone}
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="flex items-center justify-between gap-3">
          <span className="text-xs text-muted-foreground">
            Atualizado com base nos dados sincronizados
          </span>
          {tendencia ? <Badge variant="secondary">{tendencia}</Badge> : null}
        </div>
        {itens?.length ? (
          <div className="grid gap-2 border-t border-border/60 pt-4">
            {itens.slice(0, 2).map((item) => (
              <div
                key={item.rotulo}
                className="flex items-center justify-between gap-3 text-xs"
              >
                <span className="text-muted-foreground">{item.rotulo}</span>
                <span className="font-medium">{item.valor}</span>
              </div>
            ))}
          </div>
        ) : null}
      </CardContent>
    </Card>
  )
}
