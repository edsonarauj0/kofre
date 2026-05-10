import * as React from "react"
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { Controller, useForm } from "react-hook-form"
import { zodResolver } from "@hookform/resolvers/zod"
import { z } from "zod"
import { IconCreditCard, IconPlus } from "@tabler/icons-react"

import { useAuth } from "@/app/auth"
import { usePerfilFinanceiro } from "@/app/perfil-financeiro"
import { criarContaApi, listarContasApi } from "@/features/contas/api/contas-api"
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
import { Progress } from "@/components/ui/progress"
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select"
import { LogoBanco } from "@/shared/components/logo-banco"
import { bancosDisponiveis } from "@/shared/lib/bancos"
import { obterDadosDoPerfilFinanceiro } from "@/shared/lib/dados-por-perfil"
import { formatarData, formatarMoeda, obterSimboloMoeda } from "@/shared/lib/formatadores"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle, SheetTrigger } from "@/components/ui/sheet"

const schemaConta = z.object({
  nome: z.string().min(2, "Informe o nome da conta"),
  tipo: z.enum(["CORRENTE", "POUPANCA", "INVESTIMENTO", "CARTEIRA", "CARTAO_CREDITO", "CRIPTO"]),
  instituicao: z.string().min(2, "Informe a instituicao"),
  saldoAtual: z.string().min(1, "Informe o saldo inicial"),
})

type FormularioConta = z.infer<typeof schemaConta>

export function PaginaContas() {
  const { moeda, nome, email } = useAuth()
  const { perfilAtivo } = usePerfilFinanceiro()
  const [aberto, setAberto] = React.useState(false)
  const queryClient = useQueryClient()
  const [mensagemSucesso, setMensagemSucesso] = React.useState("")
  const [mensagemErro, setMensagemErro] = React.useState("")
  const { cartoes } = obterDadosDoPerfilFinanceiro(perfilAtivo, nome, email)
  const contasQuery = useQuery({
    queryKey: ["contas"],
    queryFn: listarContasApi,
  })
  const criarContaMutation = useMutation({
    mutationFn: criarContaApi,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      reset()
      setMensagemErro("")
      setMensagemSucesso("Conta cadastrada com sucesso e sincronizada com o backend.")
    },
    onError: () => {
      setMensagemSucesso("")
      setMensagemErro("Nao foi possivel cadastrar a conta no backend.")
    },
  })
  const {
    control,
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<FormularioConta>({
    resolver: zodResolver(schemaConta),
    defaultValues: {
      tipo: "CORRENTE",
      instituicao: bancosDisponiveis[0]?.nome ?? "Nubank",
    },
  })

  const contas = contasQuery.data ?? []

  const onSubmit = async (valores: FormularioConta) => {
    setMensagemErro("")
    setMensagemSucesso("")
    await criarContaMutation.mutateAsync({
      nome: valores.nome,
      tipo: valores.tipo,
      instituicao: valores.instituicao,
      saldoAtual: Number(valores.saldoAtual),
    })
  }

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="Contas e cartoes"
        descricao="Saldo por instituicao, historico resumido e visao da fatura."
        acoes={
          <Sheet open={aberto} onOpenChange={setAberto}>
            <SheetTrigger asChild>
              <Button>
                <IconPlus />
                Nova conta
              </Button>
            </SheetTrigger>
            <SheetContent>
              <SheetHeader>
                <SheetTitle>Registrar transacao</SheetTitle>
                <SheetDescription>
                  Adicione um novo lancamento financeiro rapidamente.
                </SheetDescription>
              </SheetHeader>
             
            </SheetContent>
          </Sheet>
        }
      />

      <Card>
        <CardHeader>
          <CardTitle>Nova conta</CardTitle>
          <CardDescription>
            Cadastro conectado ao backend para liberar movimentacoes reais.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form
            className="grid gap-3 md:grid-cols-4"
            onSubmit={handleSubmit(onSubmit)}
          >
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Nome</Label>
              <Input {...register("nome")} />
              {errors.nome ? (
                <p className="text-xs text-destructive">{errors.nome.message}</p>
              ) : null}
            </div>
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Tipo</Label>
              <Controller
                control={control}
                name="tipo"
                render={({ field }) => (
                  <Select value={field.value} onValueChange={field.onChange}>
                    <SelectTrigger>
                      <SelectValue placeholder="Selecione o tipo" />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="CORRENTE">Corrente</SelectItem>
                      <SelectItem value="POUPANCA">Poupanca</SelectItem>
                      <SelectItem value="INVESTIMENTO">Investimento</SelectItem>
                      <SelectItem value="CARTEIRA">Carteira</SelectItem>
                      <SelectItem value="CARTAO_CREDITO">Cartao de credito</SelectItem>
                      <SelectItem value="CRIPTO">Cripto</SelectItem>
                    </SelectContent>
                  </Select>
                )}
              />
              {errors.tipo ? (
                <p className="text-xs text-destructive">{errors.tipo.message}</p>
              ) : null}
            </div>
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Instituição</Label>
              <Controller
                control={control}
                name="instituicao"
                render={({ field }) => (
                  <Select value={field.value} onValueChange={field.onChange}>
                    <SelectTrigger>
                      <SelectValue placeholder="Selecione a instituição" />
                    </SelectTrigger>
                    <SelectContent>
                      {bancosDisponiveis.map((banco) => (
                        <SelectItem key={banco.id} value={banco.nome}>
                          <div className="flex items-center gap-2">
                            <LogoBanco instituicao={banco.nome} tamanho="sm" />
                            <span>{banco.nome}</span>
                          </div>
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                )}
              />
              {errors.instituicao ? (
                <p className="text-xs text-destructive">
                  {errors.instituicao.message}
                </p>
              ) : null}
            </div>
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Saldo inicial em {moeda}</Label>
              <Input
                type="number"
                step="0.01"
                placeholder={`${obterSimboloMoeda(moeda)} 0,00`}
                {...register("saldoAtual")}
              />
              {errors.saldoAtual ? (
                <p className="text-xs text-destructive">
                  {errors.saldoAtual.message}
                </p>
              ) : null}
              <p className="text-xs text-muted-foreground">
                Os valores desta conta serao exibidos em {moeda}.
              </p>
            </div>
            <div className="md:col-span-4">
              <Button disabled={isSubmitting}>
                {isSubmitting ? "Salvando..." : "Criar conta"}
              </Button>
            </div>
            {mensagemSucesso ? (
              <p className="md:col-span-4 text-sm text-emerald-600 dark:text-emerald-400">
                {mensagemSucesso}
              </p>
            ) : null}
            {mensagemErro ? (
              <p className="md:col-span-4 text-sm text-destructive">
                {mensagemErro}
              </p>
            ) : null}
          </form>
        </CardContent>
      </Card>

      <section className="grid gap-4 xl:grid-cols-3">
        {contasQuery.isLoading ? (
          <Card>
            <CardContent className="p-5 text-sm text-muted-foreground">
              Carregando contas...
            </CardContent>
          </Card>
        ) : null}
        {contasQuery.isError ? (
          <Card>
            <CardContent className="p-5 text-sm text-destructive">
              Nao foi possivel carregar as contas do backend.
            </CardContent>
          </Card>
        ) : null}
        {contas.map((conta) => (
          <Card key={conta.id}>
            <CardHeader>
              <div className="flex items-center justify-between">
                <LogoBanco instituicao={conta.instituicao} />
                <Badge variant="secondary">{conta.tipo}</Badge>
              </div>
              <CardTitle>{conta.nome}</CardTitle>
              <CardDescription>{conta.instituicao}</CardDescription>
            </CardHeader>
            <CardContent className="space-y-2">
              <p className="text-2xl font-semibold">
                {formatarMoeda(conta.saldoAtual)}
              </p>
              <p className="text-xs text-muted-foreground">
                Conta sincronizada com a API financeira
              </p>
            </CardContent>
          </Card>
        ))}
      </section>

      <Card>
        <CardHeader>
          <CardTitle>Cartoes de credito</CardTitle>
          <CardDescription>
            Acompanhamento de limite, consumo e vencimento.
          </CardDescription>
        </CardHeader>
        <CardContent className="grid gap-4 xl:grid-cols-2">
          {cartoes.map((cartao) => {
            const percentual = (cartao.faturaAtual / cartao.limite) * 100

            return (
              <div
                key={cartao.id}
                className="rounded-md border border-border/70 p-4"
              >
                <div className="flex items-start justify-between">
                  <div>
                    <p className="text-sm font-semibold">{cartao.nome}</p>
                    <p className="text-xs text-muted-foreground">
                      {cartao.bandeira}
                    </p>
                  </div>
                  <IconCreditCard className="size-4 text-muted-foreground" />
                </div>
                <div className="mt-4 space-y-2">
                  <div className="flex items-center justify-between text-sm">
                    <span>Fatura atual</span>
                    <span className="font-medium">
                      {formatarMoeda(cartao.faturaAtual)}
                    </span>
                  </div>
                  <Progress value={percentual} />
                  <div className="flex items-center justify-between text-xs text-muted-foreground">
                    <span>Limite {formatarMoeda(cartao.limite)}</span>
                    <span>Vence em {formatarData(cartao.vencimento)}</span>
                  </div>
                </div>
              </div>
            )
          })}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Open Finance preparado</CardTitle>
          <CardDescription>
            Estrutura visual para sincronizacao com bancos e importacao manual.
          </CardDescription>
        </CardHeader>
        <CardContent className="grid gap-3 md:grid-cols-3">
          {["Nubank", "Itau", "Santander", "Inter", "Bradesco", "C6"].map(
            (banco) => (
              <div
                key={banco}
                className="flex items-center gap-3 rounded-md border border-border/70 px-4 py-3"
              >
                <LogoBanco instituicao={banco} tamanho="sm" />
                <div>
                  <p className="text-sm font-medium">{banco}</p>
                  <p className="text-xs text-muted-foreground">
                    Integracao mock habilitada
                  </p>
                </div>
              </div>
            )
          )}
        </CardContent>
      </Card>
    </div>
  )
}
