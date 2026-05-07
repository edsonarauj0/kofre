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
}: {
  titulo: string
  valor: string
  apoio: string
  tendencia?: string
  icone: ReactNode
}) {
  return (
    <Card>
      <CardHeader className="flex flex-row items-start justify-between space-y-0">
        <div>
          <CardDescription>{titulo}</CardDescription>
          <CardTitle className="mt-2 text-2xl">{valor}</CardTitle>
        </div>
        <div className="rounded-md border border-border/70 p-2 text-muted-foreground">
          {icone}
        </div>
      </CardHeader>
      <CardContent className="flex items-center justify-between gap-3">
        <span className="text-xs text-muted-foreground">{apoio}</span>
        {tendencia ? <Badge variant="secondary">{tendencia}</Badge> : null}
      </CardContent>
    </Card>
  )
}
