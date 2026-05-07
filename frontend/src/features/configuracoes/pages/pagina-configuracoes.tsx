import { useAuth } from "@/app/auth"
import { IconBellRinging, IconPalette, IconWorld } from "@tabler/icons-react"

import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { dadosIniciais } from "@/shared/lib/dados-mock"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"

export function PaginaConfiguracoes() {
  const { nome, email } = useAuth()

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="Configuracoes"
        descricao="Preferencias de moeda, idioma, tema e notificacoes."
      />

      <section className="grid gap-4 xl:grid-cols-3">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <IconWorld className="size-4 text-primary" />
              <CardTitle>Regionalizacao</CardTitle>
            </div>
            <CardDescription>
              Configuracoes basicas de moeda e fuso horario.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <div>
              <Label className="mb-1 text-xs font-medium">Nome</Label>
              <Input defaultValue={nome ?? dadosIniciais.usuario.nome} />
            </div>
            <div>
              <Label className="mb-1 text-xs font-medium">Email</Label>
              <Input defaultValue={email ?? dadosIniciais.usuario.email} />
            </div>
            <div>
              <Label className="mb-1 text-xs font-medium">Moeda</Label>
              <Input defaultValue={dadosIniciais.usuario.moeda} />
            </div>
            <div>
              <Label className="mb-1 text-xs font-medium">Fuso horario</Label>
              <Input defaultValue={dadosIniciais.usuario.fusoHorario} />
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <IconPalette className="size-4 text-primary" />
              <CardTitle>Tema</CardTitle>
            </div>
            <CardDescription>
              O modo claro, escuro e sistema segue a configuracao global.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <Badge variant="secondary">Persistencia ativa</Badge>
            <p className="text-xs text-muted-foreground">
              O atalho de teclado com a tecla D continua habilitado.
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <IconBellRinging className="size-4 text-primary" />
              <CardTitle>Notificacoes</CardTitle>
            </div>
            <CardDescription>
              Resumos, alertas de budget e vencimento de fatura.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <Badge variant="success">Resumo semanal ativo</Badge>
            <Badge variant="warning">Alerta de fatura ativo</Badge>
            <Button variant="outline" className="w-full">
              Configurar notificacoes
            </Button>
          </CardContent>
        </Card>
      </section>
    </div>
  )
}
