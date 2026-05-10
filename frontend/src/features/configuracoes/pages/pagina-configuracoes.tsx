import * as React from "react"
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select"
import { dadosIniciais } from "@/shared/lib/dados-mock"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"

const opcoesMoeda = [
  { valor: "BRL", rotulo: "Real brasileiro (BRL)" },
  { valor: "USD", rotulo: "Dolar americano (USD)" },
  { valor: "EUR", rotulo: "Euro (EUR)" },
  { valor: "GBP", rotulo: "Libra esterlin (GBP)" },
  { valor: "ARS", rotulo: "Peso argentino (ARS)" },
] as const

const opcoesFusoHorario = [
  { valor: "America/Sao_Paulo", rotulo: "America/Sao_Paulo" },
  { valor: "America/New_York", rotulo: "America/New_York" },
  { valor: "Europe/Lisbon", rotulo: "Europe/Lisbon" },
  { valor: "Europe/Madrid", rotulo: "Europe/Madrid" },
  { valor: "Europe/Berlin", rotulo: "Europe/Berlin" },
] as const

export function PaginaConfiguracoes() {
  const { nome, email, moeda, fusoHorario, atualizarPreferencias } = useAuth()
  const [moedaSelecionada, setMoedaSelecionada] = React.useState(moeda)
  const [fusoSelecionado, setFusoSelecionado] = React.useState(fusoHorario)
  const [salvando, setSalvando] = React.useState(false)
  const [mensagemSucesso, setMensagemSucesso] = React.useState("")
  const [mensagemErro, setMensagemErro] = React.useState("")

  React.useEffect(() => {
    setMoedaSelecionada(moeda)
  }, [moeda])

  React.useEffect(() => {
    setFusoSelecionado(fusoHorario)
  }, [fusoHorario])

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
              <Input defaultValue={nome ?? dadosIniciais.usuario.nome} readOnly />
            </div>
            <div>
              <Label className="mb-1 text-xs font-medium">Email</Label>
              <Input defaultValue={email ?? dadosIniciais.usuario.email} readOnly />
            </div>
            <div>
              <Label className="mb-1 text-xs font-medium">Moeda</Label>
              <Select value={moedaSelecionada} onValueChange={setMoedaSelecionada}>
                <SelectTrigger>
                  <SelectValue placeholder="Selecione a moeda" />
                </SelectTrigger>
                <SelectContent>
                  {opcoesMoeda.map((opcao) => (
                    <SelectItem key={opcao.valor} value={opcao.valor}>
                      {opcao.rotulo}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div>
              <Label className="mb-1 text-xs font-medium">Fuso horario</Label>
              <Select value={fusoSelecionado} onValueChange={setFusoSelecionado}>
                <SelectTrigger>
                  <SelectValue placeholder="Selecione o fuso horario" />
                </SelectTrigger>
                <SelectContent>
                  {opcoesFusoHorario.map((opcao) => (
                    <SelectItem key={opcao.valor} value={opcao.valor}>
                      {opcao.rotulo}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="pt-2">
              <Button
                disabled={salvando}
                onClick={async () => {
                  setSalvando(true)
                  setMensagemErro("")
                  setMensagemSucesso("")

                  try {
                    await atualizarPreferencias({
                      moeda: moedaSelecionada,
                      fusoHorario: fusoSelecionado,
                    })
                    setMensagemSucesso("Preferencias atualizadas com sucesso.")
                  } catch {
                    setMensagemErro("Nao foi possivel salvar suas preferencias agora.")
                  } finally {
                    setSalvando(false)
                  }
                }}
              >
                {salvando ? "Salvando..." : "Salvar preferencias"}
              </Button>
            </div>
            {mensagemSucesso ? (
              <p className="text-sm text-emerald-600 dark:text-emerald-400">
                {mensagemSucesso}
              </p>
            ) : null}
            {mensagemErro ? (
              <p className="text-sm text-destructive">{mensagemErro}</p>
            ) : null}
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
