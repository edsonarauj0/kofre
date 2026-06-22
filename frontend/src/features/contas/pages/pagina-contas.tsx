import * as React from "react"
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { Controller, useForm } from "react-hook-form"
import { zodResolver } from "@hookform/resolvers/zod"
import { z } from "zod"
import {
  IconCreditCard,
  IconPencil,
  IconPlus,
  IconTrash,
} from "@tabler/icons-react"

import { useAuth } from "@/app/auth"
import {
  criarContaApi,
  atualizarContaApi,
  excluirContaApi,
  listarContasApi,
  recalcularSaldoContaApi,
} from "@/features/contas/api/contas-api"
import { listarCategoriasApi, listarTransacoesApi } from "@/features/transacoes/api/transacoes-api"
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
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet"
import { Separator } from "@/components/ui/separator"
import { LogoBanco } from "@/shared/components/logo-banco"
import { bancosDisponiveis } from "@/shared/lib/bancos"
import { formatarMoeda, obterSimboloMoeda } from "@/shared/lib/formatadores"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"
import type { Conta } from "@/shared/types/financeiro"

// ─── Schemas ────────────────────────────────────────────────────────────────

const schemaConta = z.object({
  nome: z.string().min(2, "Informe o nome da conta"),
  tipo: z.enum(["CORRENTE", "POUPANCA", "INVESTIMENTO", "CARTEIRA", "CRIPTO"]),
  instituicao: z.string().min(2, "Informe a instituicao"),
  saldoAtual: z.string().min(1, "Informe o saldo inicial"),
})

const schemaCartao = z.object({
  nome: z.string().min(2, "Informe o nome do cartao"),
  instituicao: z.string().min(2, "Informe a bandeira / banco"),
  saldoAtual: z
    .string()
    .min(1, "Informe o limite")
    .refine((v) => Number(v) >= 0, "Limite nao pode ser negativo"),
  diaFechamento: z
    .string()
    .optional()
    .refine((v) => !v || (Number(v) >= 1 && Number(v) <= 31), "Dia deve ser entre 1 e 31"),
  diaVencimento: z
    .string()
    .optional()
    .refine((v) => !v || (Number(v) >= 1 && Number(v) <= 31), "Dia deve ser entre 1 e 31"),
})

type FormularioConta = z.infer<typeof schemaConta>
type FormularioCartao = z.infer<typeof schemaCartao>

// ─── Helpers ─────────────────────────────────────────────────────────────────

const rotuloBadgeTipo: Record<string, string> = {
  corrente: "Corrente",
  poupanca: "Poupança",
  investimento: "Investimento",
  carteira: "Carteira",
  cartao_credito: "Cartão",
  cripto: "Cripto",
}

function obterDataLocal(dataIso: string) {
  const [ano, mes, dia] = dataIso.split("-").map(Number)
  return new Date(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)
}

function corFatura(percentual: number) {
  if (percentual >= 90) return "text-destructive"
  if (percentual >= 70) return "text-amber-500"
  return "text-emerald-600 dark:text-emerald-400"
}

// ─── Componente de Card de Cartão ───────────────────────────────────────────

interface CartaoCardProps {
  conta: Conta
  faturaAtual: number
  percentual: number
  onEditar: (conta: Conta) => void
  onExcluir: (conta: Conta) => void
  isPendingExcluir: boolean
}

function CartaoCard({
  conta,
  faturaAtual,
  percentual,
  onEditar,
  onExcluir,
  isPendingExcluir,
}: CartaoCardProps) {
  return (
    <div className="flex flex-col gap-3 rounded-lg border border-border/70 bg-card p-4">
      {/* Topo */}
      <div className="flex items-start justify-between">
        <div className="flex items-center gap-3">
          <LogoBanco instituicao={conta.instituicao} />
          <div>
            <p className="text-sm font-semibold leading-tight">{conta.nome}</p>
            <p className="text-xs text-muted-foreground">{conta.instituicao}</p>
          </div>
        </div>
        <div className="flex gap-1">
          <Button
            size="icon"
            variant="ghost"
            className="size-7 text-muted-foreground hover:text-foreground"
            onClick={() => onEditar(conta)}
          >
            <IconPencil className="size-3.5" />
          </Button>
          <Button
            size="icon"
            variant="ghost"
            className="size-7 text-muted-foreground hover:text-destructive"
            disabled={isPendingExcluir}
            onClick={() => onExcluir(conta)}
          >
            <IconTrash className="size-3.5" />
          </Button>
        </div>
      </div>

      <Separator />

      {/* Fatura */}
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <span className="text-xs text-muted-foreground">Fatura do mês</span>
          <span className={`text-base font-semibold ${corFatura(percentual)}`}>
            {formatarMoeda(faturaAtual)}
          </span>
        </div>

        {conta.saldoAtual > 0 ? (
          <>
            <Progress value={Math.min(percentual, 100)} />
            <div className="flex items-center justify-between text-xs text-muted-foreground">
              <span>Limite {formatarMoeda(conta.saldoAtual)}</span>
              <span className={corFatura(percentual)}>
                {percentual.toFixed(0)}% utilizado
              </span>
            </div>
          </>
        ) : (
          <p className="text-xs text-muted-foreground italic">
            Sem limite configurado
          </p>
        )}
      </div>

      {/* Fechamento e Vencimento */}
      {(conta.diaFechamento ?? conta.diaVencimento) ? (
        <div className="flex items-center gap-3 text-xs text-muted-foreground">
          {conta.diaFechamento ? (
            <span>Fecha dia <span className="font-semibold text-foreground">{conta.diaFechamento}</span></span>
          ) : null}
          {conta.diaVencimento ? (
            <span>Vence dia <span className="font-semibold text-foreground">{conta.diaVencimento}</span></span>
          ) : null}
        </div>
      ) : null}
    </div>
  )
}

// ─── Página Principal ────────────────────────────────────────────────────────

export function PaginaContas() {
  const { moeda } = useAuth()
  const queryClient = useQueryClient()

  // Sheet de conta comum
  const [abertoContaSheet, setAbertoContaSheet] = React.useState(false)
  // Sheet de cartão — novo ou editar
  const [abertoCartaoSheet, setAbertoCartaoSheet] = React.useState(false)
  const [cartaoEmEdicao, setCartaoEmEdicao] = React.useState<Conta | null>(null)

  const [mensagemSuccessoConta, setMensagemSuccessoConta] = React.useState("")
  const [mensagemErroConta, setMensagemErroConta] = React.useState("")
  const [mensagemSuccessoCartao, setMensagemSuccessoCartao] = React.useState("")
  const [mensagemErroCartao, setMensagemErroCartao] = React.useState("")

  // ── Queries ──
  const contasQuery = useQuery({ queryKey: ["contas"], queryFn: listarContasApi })
  const categoriasQuery = useQuery({ queryKey: ["categorias"], queryFn: listarCategoriasApi })
  const transacoesQuery = useQuery({
    queryKey: ["transacoes", contasQuery.data, categoriasQuery.data],
    queryFn: () => listarTransacoesApi(categoriasQuery.data ?? [], contasQuery.data ?? []),
    enabled: Boolean(contasQuery.data && categoriasQuery.data),
  })

  const contas = contasQuery.data ?? []
  const transacoes = transacoesQuery.data ?? []

  const agora = new Date()
  const mesAtual = agora.getMonth()
  const anoAtual = agora.getFullYear()

  const transacoesDoMes = React.useMemo(
    () =>
      transacoes.filter((item) => {
        const data = obterDataLocal(item.data)
        return data.getMonth() === mesAtual && data.getFullYear() === anoAtual
      }),
    [transacoes, mesAtual, anoAtual]
  )

  const contasComuns = contas.filter((c) => c.tipo !== "cartao_credito")
  const cartoes = contas.filter((c) => c.tipo === "cartao_credito")

  function calcularFatura(contaId: string) {
    return transacoesDoMes
      .filter((t) => t.contaId === contaId && t.tipo === "despesa")
      .reduce((sum, t) => sum + t.valor, 0)
  }

  // ── Mutations ──
  const criarContaMutation = useMutation({
    mutationFn: criarContaApi,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      resetConta()
      setMensagemErroConta("")
      setMensagemSuccessoConta("Conta criada com sucesso.")
      setTimeout(() => setAbertoContaSheet(false), 800)
    },
    onError: () => {
      setMensagemSuccessoConta("")
      setMensagemErroConta("Nao foi possivel criar a conta.")
    },
  })

  const criarCartaoMutation = useMutation({
    mutationFn: criarContaApi,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      resetCartao()
      setMensagemErroCartao("")
      setMensagemSuccessoCartao("Cartao criado com sucesso.")
      setTimeout(() => fecharCartaoSheet(), 800)
    },
    onError: () => {
      setMensagemSuccessoCartao("")
      setMensagemErroCartao("Nao foi possivel criar o cartao.")
    },
  })

  const editarCartaoMutation = useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: { nome: string; instituicao: string; saldoAtual: number } }) =>
      atualizarContaApi(id, payload),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      resetCartao()
      setMensagemErroCartao("")
      setMensagemSuccessoCartao("Cartao atualizado com sucesso.")
      setTimeout(() => fecharCartaoSheet(), 800)
    },
    onError: () => {
      setMensagemSuccessoCartao("")
      setMensagemErroCartao("Nao foi possivel atualizar o cartao.")
    },
  })

  const excluirContaMutation = useMutation({
    mutationFn: excluirContaApi,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      await queryClient.invalidateQueries({ queryKey: ["transacoes"] })
    },
  })

  // ── Formulário de conta comum ──
  const {
    control: controlConta,
    register: registerConta,
    handleSubmit: handleSubmitConta,
    reset: resetConta,
    formState: { errors: errorsConta, isSubmitting: isSubmittingConta },
  } = useForm<FormularioConta>({
    resolver: zodResolver(schemaConta),
    defaultValues: {
      tipo: "CORRENTE",
      instituicao: bancosDisponiveis[0]?.nome ?? "Nubank",
      saldoAtual: "0",
    },
  })

  // ── Formulário de cartão ──
  const {
    control: controlCartao,
    register: registerCartao,
    handleSubmit: handleSubmitCartao,
    reset: resetCartao,
    setValue: setValueCartao,
    formState: { errors: errorsCartao, isSubmitting: isSubmittingCartao },
  } = useForm<FormularioCartao>({
    resolver: zodResolver(schemaCartao),
    defaultValues: {
      instituicao: "",
      saldoAtual: "0",
    },
  })

  // ── Handlers ──
  function abrirNovoCartao() {
    setCartaoEmEdicao(null)
    resetCartao({
      nome: "",
      instituicao: contasComuns[0]?.instituicao ?? "",
      saldoAtual: "0",
    })
    setMensagemSuccessoCartao("")
    setMensagemErroCartao("")
    setAbertoCartaoSheet(true)
  }

  function abrirEditarCartao(conta: Conta) {
    setCartaoEmEdicao(conta)
    setValueCartao("nome", conta.nome)
    setValueCartao("instituicao", conta.instituicao)
    setValueCartao("saldoAtual", String(conta.saldoAtual))
    setValueCartao("diaFechamento", conta.diaFechamento ? String(conta.diaFechamento) : "")
    setValueCartao("diaVencimento", conta.diaVencimento ? String(conta.diaVencimento) : "")
    setMensagemSuccessoCartao("")
    setMensagemErroCartao("")
    setAbertoCartaoSheet(true)
  }

  function fecharCartaoSheet() {
    setAbertoCartaoSheet(false)
    setCartaoEmEdicao(null)
    resetCartao()
    setMensagemSuccessoCartao("")
    setMensagemErroCartao("")
  }

  function confirmarExcluir(conta: Conta) {
    if (
      window.confirm(
        `Excluir "${conta.nome}"? Todas as transacoes vinculadas perderao a referencia a esta conta.`
      )
    ) {
      excluirContaMutation.mutate(conta.id)
    }
  }

  const onSubmitConta = async (valores: FormularioConta) => {
    setMensagemErroConta("")
    setMensagemSuccessoConta("")
    await criarContaMutation.mutateAsync({
      nome: valores.nome,
      tipo: valores.tipo,
      instituicao: valores.instituicao,
      saldoAtual: Number(valores.saldoAtual),
    })
  }

  const onSubmitCartao = async (valores: FormularioCartao) => {
    setMensagemErroCartao("")
    setMensagemSuccessoCartao("")
    const payload = {
      nome: valores.nome,
      instituicao: valores.instituicao,
      saldoAtual: Number(valores.saldoAtual),
      diaFechamento: valores.diaFechamento ? Number(valores.diaFechamento) : null,
      diaVencimento: valores.diaVencimento ? Number(valores.diaVencimento) : null,
    }
    if (cartaoEmEdicao) {
      await editarCartaoMutation.mutateAsync({ id: cartaoEmEdicao.id, payload })
    } else {
      await criarCartaoMutation.mutateAsync({
        tipo: "CARTAO_CREDITO",
        ...payload,
      })
    }
  }

  return (
    <div className="space-y-8">
      <CabecalhoPagina
        titulo="Contas e cartoes"
        descricao="Gerencie suas contas bancarias e cartoes de credito."
        acoes={
          /* Sheet — Nova conta comum */
          <Sheet
            open={abertoContaSheet}
            onOpenChange={(open) => {
              setAbertoContaSheet(open)
              if (!open) {
                resetConta()
                setMensagemSuccessoConta("")
                setMensagemErroConta("")
              }
            }}
          >
            <SheetTrigger asChild>
              <Button size="lg">
                <IconPlus />
                Nova conta
              </Button>
            </SheetTrigger>
            <SheetContent className="flex h-full w-full flex-col overflow-hidden sm:max-w-md">
              <SheetHeader className="shrink-0">
                <SheetTitle>Nova conta</SheetTitle>
                <SheetDescription>
                  Cadastre uma conta corrente, poupança, investimento ou carteira.
                </SheetDescription>
              </SheetHeader>
              <form
                className="flex-1 space-y-5 overflow-y-auto p-6"
                onSubmit={handleSubmitConta(onSubmitConta)}
              >
                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Nome</Label>
                  <Input placeholder="Ex: Conta Principal" {...registerConta("nome")} />
                  {errorsConta.nome ? (
                    <p className="text-xs text-destructive">{errorsConta.nome.message}</p>
                  ) : null}
                </div>

                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Tipo</Label>
                  <Controller
                    control={controlConta}
                    name="tipo"
                    render={({ field }) => (
                      <Select value={field.value} onValueChange={field.onChange}>
                        <SelectTrigger>
                          <SelectValue placeholder="Selecione o tipo" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="CORRENTE">Corrente</SelectItem>
                          <SelectItem value="POUPANCA">Poupança</SelectItem>
                          <SelectItem value="INVESTIMENTO">Investimento</SelectItem>
                          <SelectItem value="CARTEIRA">Carteira</SelectItem>
                          <SelectItem value="CRIPTO">Cripto</SelectItem>
                        </SelectContent>
                      </Select>
                    )}
                  />
                  {errorsConta.tipo ? (
                    <p className="text-xs text-destructive">{errorsConta.tipo.message}</p>
                  ) : null}
                </div>

                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Instituição</Label>
                  <Controller
                    control={controlConta}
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
                  {errorsConta.instituicao ? (
                    <p className="text-xs text-destructive">{errorsConta.instituicao.message}</p>
                  ) : null}
                </div>

                <Separator />

                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Saldo inicial em {moeda}</Label>
                  <Input
                    type="number"
                    step="0.01"
                    placeholder={`${obterSimboloMoeda(moeda)} 0,00`}
                    {...registerConta("saldoAtual")}
                  />
                  {errorsConta.saldoAtual ? (
                    <p className="text-xs text-destructive">{errorsConta.saldoAtual.message}</p>
                  ) : null}
                </div>

                {mensagemSuccessoConta ? (
                  <p className="text-sm text-emerald-600 dark:text-emerald-400">{mensagemSuccessoConta}</p>
                ) : null}
                {mensagemErroConta ? (
                  <p className="text-sm text-destructive">{mensagemErroConta}</p>
                ) : null}

                <Button className="w-full" disabled={isSubmittingConta}>
                  {isSubmittingConta ? "Salvando..." : "Criar conta"}
                </Button>
              </form>
            </SheetContent>
          </Sheet>
        }
      />

      {/* ─── Contas bancárias ─────────────────────────────────────────── */}
      <section>
        <h2 className="mb-3 text-sm font-semibold uppercase tracking-wide text-muted-foreground">
          Contas ({contasComuns.length})
        </h2>
        {contasQuery.isLoading ? (
          <p className="text-sm text-muted-foreground">Carregando contas...</p>
        ) : contasQuery.isError ? (
          <p className="text-sm text-destructive">
            Nao foi possivel carregar as contas do backend.
          </p>
        ) : contasComuns.length === 0 ? (
          <div className="rounded-md border border-dashed border-border/70 p-6 text-center text-sm text-muted-foreground">
            Nenhuma conta cadastrada. Clique em &ldquo;Nova conta&rdquo; para começar.
          </div>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {contasComuns.map((conta) => (
              <div
                key={conta.id}
                className="flex items-center justify-between rounded-lg border border-border/70 bg-card px-4 py-3"
              >
                <div className="flex items-center gap-3">
                  <LogoBanco instituicao={conta.instituicao} />
                  <div>
                    <p className="text-sm font-medium leading-tight">{conta.nome}</p>
                    <div className="mt-0.5 flex items-center gap-2">
                      <Badge variant="secondary" className="px-1.5 py-0 text-xs">
                        {rotuloBadgeTipo[conta.tipo] ?? conta.tipo}
                      </Badge>
                      <span
                        className={`text-sm font-semibold ${
                          conta.saldoAtual < 0
                            ? "text-destructive"
                            : "text-emerald-600 dark:text-emerald-400"
                        }`}
                      >
                        {formatarMoeda(conta.saldoAtual)}
                      </span>
                    </div>
                  </div>
                </div>
                <Button
                  size="icon"
                  variant="ghost"
                  className="size-7 shrink-0 text-muted-foreground hover:text-destructive"
                  disabled={excluirContaMutation.isPending}
                  onClick={() => confirmarExcluir(conta)}
                >
                  <IconTrash className="size-3.5" />
                </Button>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* ─── Cartões de crédito ───────────────────────────────────────── */}
      <section>
        <div className="mb-3 flex items-center justify-between">
          <h2 className="text-sm font-semibold uppercase tracking-wide text-muted-foreground">
            Cartoes de credito ({cartoes.length})
          </h2>
          <Button size="sm" variant="outline" onClick={abrirNovoCartao}>
            <IconPlus className="size-3.5" />
            Novo cartao
          </Button>
        </div>

        {cartoes.length === 0 ? (
          <div className="rounded-md border border-dashed border-border/70 p-6 text-center text-sm text-muted-foreground">
            Nenhum cartao de credito cadastrado. Clique em &ldquo;Novo cartao&rdquo; para adicionar.
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {cartoes.map((conta) => {
              const faturaAtual = calcularFatura(conta.id)
              const percentual =
                conta.saldoAtual > 0 ? (faturaAtual / conta.saldoAtual) * 100 : 0
              return (
                <CartaoCard
                  key={conta.id}
                  conta={conta}
                  faturaAtual={faturaAtual}
                  percentual={percentual}
                  onEditar={abrirEditarCartao}
                  onExcluir={confirmarExcluir}
                  isPendingExcluir={excluirContaMutation.isPending}
                />
              )
            })}
          </div>
        )}
      </section>

      {/* ─── Sheet de cartão (criar / editar) ─────────────────────────── */}
      <Sheet open={abertoCartaoSheet} onOpenChange={(open) => { if (!open) fecharCartaoSheet() }}>
        <SheetContent className="flex h-full w-full flex-col overflow-hidden sm:max-w-md">
          <SheetHeader className="shrink-0">
            <SheetTitle>
              {cartaoEmEdicao ? "Editar cartao" : "Novo cartao de credito"}
            </SheetTitle>
            <SheetDescription>
              {cartaoEmEdicao
                ? `Atualizando "${cartaoEmEdicao.nome}".`
                : "Adicione um cartao de credito para acompanhar fatura e limite."}
            </SheetDescription>
          </SheetHeader>

          <form
            className="flex-1 space-y-5 overflow-y-auto p-6"
            onSubmit={handleSubmitCartao(onSubmitCartao)}
          >
            {/* Nome do cartão */}
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Nome do cartao</Label>
              <Input
                placeholder="Ex: Nubank Ultravioleta, Cartao Black..."
                {...registerCartao("nome")}
              />
              {errorsCartao.nome ? (
                <p className="text-xs text-destructive">{errorsCartao.nome.message}</p>
              ) : null}
            </div>

            {/* Bandeira / Banco */}
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Bandeira / Banco</Label>
              <Controller
                control={controlCartao}
                name="instituicao"
                render={({ field }) => (
                  <Select value={field.value} onValueChange={field.onChange}>
                    <SelectTrigger>
                      <SelectValue placeholder="Selecione uma conta cadastrada" />
                    </SelectTrigger>
                    <SelectContent>
                      {contasComuns.length === 0 ? (
                        <div className="px-2 py-3 text-xs text-muted-foreground text-center">
                          Nenhuma conta cadastrada ainda.
                        </div>
                      ) : (
                        contasComuns.map((conta) => (
                          <SelectItem key={conta.id} value={conta.instituicao}>
                            <div className="flex items-center gap-2">
                              <LogoBanco instituicao={conta.instituicao} tamanho="sm" />
                              <div className="flex flex-col">
                                <span>{conta.nome}</span>
                                <span className="text-xs text-muted-foreground">{conta.instituicao}</span>
                              </div>
                            </div>
                          </SelectItem>
                        ))
                      )}
                    </SelectContent>
                  </Select>
                )}
              />
              {errorsCartao.instituicao ? (
                <p className="text-xs text-destructive">{errorsCartao.instituicao.message}</p>
              ) : null}
            </div>

            <Separator />

            {/* Limite */}
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">
                Limite do cartao em {moeda}
              </Label>
              <Input
                type="number"
                step="0.01"
                placeholder={`${obterSimboloMoeda(moeda)} 0,00`}
                {...registerCartao("saldoAtual")}
              />
              {errorsCartao.saldoAtual ? (
                <p className="text-xs text-destructive">{errorsCartao.saldoAtual.message}</p>
              ) : null}
              <p className="text-xs text-muted-foreground">
                O limite e usado para calcular o percentual da fatura utilizado.
                Deixe 0 para nao exibir barra de progresso.
              </p>
            </div>

            <Separator />

            {/* Configurações de fatura */}
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Configurações da fatura</Label>
              <p className="text-xs text-muted-foreground">
                Defina os dias de fechamento e vencimento para calcular automaticamente em qual fatura uma compra vai entrar.
              </p>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label className="text-xs font-medium">Dia de fechamento</Label>
                <Input
                  type="number"
                  min="1"
                  max="31"
                  placeholder="Ex: 25"
                  {...registerCartao("diaFechamento")}
                />
                {errorsCartao.diaFechamento ? (
                  <p className="text-xs text-destructive">{errorsCartao.diaFechamento.message}</p>
                ) : null}
              </div>

              <div className="space-y-1.5">
                <Label className="text-xs font-medium">Dia de vencimento</Label>
                <Input
                  type="number"
                  min="1"
                  max="31"
                  placeholder="Ex: 5"
                  {...registerCartao("diaVencimento")}
                />
                {errorsCartao.diaVencimento ? (
                  <p className="text-xs text-destructive">{errorsCartao.diaVencimento.message}</p>
                ) : null}
              </div>
            </div>

            {mensagemSuccessoCartao ? (
              <p className="text-sm text-emerald-600 dark:text-emerald-400">{mensagemSuccessoCartao}</p>
            ) : null}
            {mensagemErroCartao ? (
              <p className="text-sm text-destructive">{mensagemErroCartao}</p>
            ) : null}

            <Button className="w-full" disabled={isSubmittingCartao}>
              {isSubmittingCartao
                ? "Salvando..."
                : cartaoEmEdicao
                ? "Salvar alteracoes"
                : "Criar cartao"}
            </Button>
          </form>
        </SheetContent>
      </Sheet>
    </div>
  )
}
