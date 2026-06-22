import * as React from "react"
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { Controller, useFieldArray, useForm } from "react-hook-form"
import { zodResolver } from "@hookform/resolvers/zod"
import { useNavigate } from "react-router-dom"
import { z } from "zod"
import {
  IconArrowDown,
  IconArrowRight,
  IconArrowUp,
  IconChevronRight,
  IconCopy,
  IconDotsVertical,
  IconEdit,
  IconTrash,
  IconX,
  IconSearch,
  IconCornerDownLeft,
  IconPlus,
} from "@tabler/icons-react"

import { useAuth } from "@/app/auth"
import { usePerfilFinanceiro } from "@/app/perfil-financeiro"
import { listarContasApi } from "@/features/contas/api/contas-api"
import {
  atualizarTransacaoApi,
  excluirTransacaoApi,
  listarCategoriasApi,
  listarTransacoesApi,
} from "@/features/transacoes/api/transacoes-api"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Checkbox } from "@/components/ui/checkbox"
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectLabel,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select"
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet"
import { Textarea } from "@/components/ui/textarea"
import { cn } from "@/lib/utils"
import { LogoBanco } from "@/shared/components/logo-banco"
import { formatarData, formatarMoeda, obterSimboloMoeda } from "@/shared/lib/formatadores"
import type { TipoConta, Transacao } from "@/shared/types/financeiro"

type OpcaoMeio = { valor: string; rotulo: string }

function obterMeiosPagamentoPorContaTipo(tipoConta?: TipoConta): OpcaoMeio[] {
  switch (tipoConta) {
    case "cartao_credito":
      return [{ valor: "CREDITO", rotulo: "Crédito" }]
    case "corrente":
    case "poupanca":
    case "carteira":
      return [
        { valor: "DEBITO", rotulo: "Débito" },
        { valor: "PIX", rotulo: "Pix" },
        { valor: "BOLETO", rotulo: "Boleto" },
      ]
    case "investimento":
    case "cripto":
      return [{ valor: "DEBITO", rotulo: "Débito" }]
    default:
      return [
        { valor: "DEBITO", rotulo: "Débito" },
        { valor: "CREDITO", rotulo: "Crédito" },
        { valor: "PIX", rotulo: "Pix" },
        { valor: "BOLETO", rotulo: "Boleto" },
      ]
  }
}

const rotulosMeioPagamento: Record<string, string> = {
  DEBITO: "Débito",
  CREDITO: "Crédito",
  BOLETO: "Boleto",
  PIX: "Pix",
}

const schemaEdicao = z.object({
  descricao: z.string().min(3, "Informe uma descricao valida"),
  tipo: z.enum(["RECEITA", "DESPESA", "TRANSFERENCIA"]),
  valor: z
    .string()
    .min(1, "Informe um valor")
    .refine((valor) => Number(valor) > 0, "Informe um valor maior que zero"),
  dataLancamento: z.string().min(1, "Informe a data do lancamento"),
  categoriaId: z.string().min(1, "Selecione uma categoria"),
  contaId: z.string().min(1, "Selecione uma conta"),
  meioPagamento: z.string().optional(),
  observacao: z.string().max(240, "Use no maximo 240 caracteres").optional(),
  parcelada: z.boolean(),
  quantidadeParcelas: z.string(),
  dividirTransacao: z.boolean(),
  divisoes: z.array(
    z.object({
      modo: z.enum(["perfil", "externo"]),
      perfilId: z.string().optional(),
      nome: z.string().optional(),
      valor: z.string().optional(),
    })
  ),
})

type FormularioEdicaoTransacao = z.infer<typeof schemaEdicao>
type DivisaoEdicao = FormularioEdicaoTransacao["divisoes"][number]

type TransacaoExplorerContextValue = {
  abrirTransacao: (transacaoId: string) => void
  transacoes: Transacao[]
}

const TransacaoExplorerContext =
  React.createContext<TransacaoExplorerContextValue | null>(null)

function obterDataLocal(dataIso: string) {
  const [ano, mes, dia] = dataIso.split("-").map(Number)
  return new Date(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)
}

function obterDataPorExtenso(dataIso: string) {
  return new Intl.DateTimeFormat("pt-BR", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
  }).format(obterDataLocal(dataIso))
}

function obterRotuloConta(tipo?: TipoConta) {
  switch (tipo) {
    case "cartao_credito":
      return "Cartao"
    case "corrente":
      return "Conta corrente"
    case "poupanca":
      return "Poupanca"
    case "investimento":
      return "Investimento"
    case "carteira":
      return "Carteira"
    case "cripto":
      return "Cripto"
    default:
      return "Conta"
  }
}

function inferirTipoFormulario(transacao: Transacao) {
  switch (transacao.tipo) {
    case "receita":
      return "RECEITA" as const
    case "transferencia":
      return "TRANSFERENCIA" as const
    default:
      return "DESPESA" as const
  }
}

function corValorTransacao(transacao: Transacao | null) {
  if (!transacao) {
    return "text-foreground"
  }

  if (transacao.tipo === "receita") {
    return "text-emerald-600 dark:text-emerald-400"
  }

  if (transacao.tipo === "despesa") {
    return "text-rose-600 dark:text-rose-400"
  }

  return "text-foreground"
}

function parseNumeroMoeda(valor: string) {
  return Number(valor.replace(",", "."))
}

function arredondarMoeda(valor: number) {
  return Math.round(valor * 100) / 100
}

function criarDivisaoPerfilAtual(perfilId: string, nome: string): DivisaoEdicao {
  return {
    modo: "perfil",
    perfilId,
    nome,
    valor: "",
  }
}

function criarDivisaoExterna(): DivisaoEdicao {
  return {
    modo: "externo",
    perfilId: "",
    nome: "",
    valor: "",
  }
}

export function TransacaoExplorerProvider({
  children,
}: {
  children: React.ReactNode
}) {
  const { moeda } = useAuth()
  const { perfilAtivo, perfis } = usePerfilFinanceiro()
  const queryClient = useQueryClient()
  const [transacaoAbertaId, setTransacaoAbertaId] = React.useState<string | null>(null)
  const [editorAberto, setEditorAberto] = React.useState(false)
  const [confirmacaoExclusaoAberta, setConfirmacaoExclusaoAberta] = React.useState(false)
  const [erroFormularioAvancado, setErroFormularioAvancado] = React.useState<string | null>(
    null
  )

  const contasQuery = useQuery({
    queryKey: ["contas"],
    queryFn: listarContasApi,
  })
  const categoriasQuery = useQuery({
    queryKey: ["categorias"],
    queryFn: listarCategoriasApi,
  })
  const transacoesQuery = useQuery({
    queryKey: ["transacoes", "explorer", contasQuery.data, categoriasQuery.data],
    queryFn: () =>
      listarTransacoesApi(categoriasQuery.data ?? [], contasQuery.data ?? []),
    enabled: Boolean(contasQuery.data && categoriasQuery.data),
  })

  const contas = contasQuery.data ?? []
  const categorias = categoriasQuery.data ?? []
  const transacoes = transacoesQuery.data ?? []

  const transacaoSelecionada = React.useMemo(
    () => transacoes.find((item) => item.id === transacaoAbertaId) ?? null,
    [transacaoAbertaId, transacoes]
  )

  const transacoesRelacionadasEdicao = React.useMemo(() => {
    if (!transacaoSelecionada) {
      return []
    }

    if (transacaoSelecionada.grupoParcelamentoId) {
      return transacoes
        .filter((item) => item.grupoParcelamentoId === transacaoSelecionada.grupoParcelamentoId)
        .sort((a, b) => obterDataLocal(a.data).getTime() - obterDataLocal(b.data).getTime())
    }

    if (transacaoSelecionada.grupoCompartilhamentoId) {
      return transacoes.filter(
        (item) => item.grupoCompartilhamentoId === transacaoSelecionada.grupoCompartilhamentoId
      )
    }

    return [transacaoSelecionada]
  }, [transacaoSelecionada, transacoes])

  const {
    control,
    register,
    handleSubmit,
    reset,
    setValue,
    getValues,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<FormularioEdicaoTransacao>({
    resolver: zodResolver(schemaEdicao),
    defaultValues: {
      descricao: "",
      tipo: "DESPESA",
      valor: "",
      dataLancamento: "",
      categoriaId: "",
      contaId: "",
      observacao: "",
      parcelada: false,
      quantidadeParcelas: "1",
      dividirTransacao: false,
      divisoes: [],
    },
  })

  const { fields: divisaoFields, append, remove, replace } = useFieldArray({
    control,
    name: "divisoes",
  })

  React.useEffect(() => {
    if (!editorAberto || !transacaoSelecionada) {
      return
    }

    const primeiraData =
      transacoesRelacionadasEdicao[0]?.data ?? transacaoSelecionada.data
    const quantidadeParcelas =
      transacaoSelecionada.parcelaTotal ??
      (transacaoSelecionada.parcelada
        ? Math.max(transacoesRelacionadasEdicao.length, 1)
        : 1)

    const mapaDivisoes = new Map<
      string,
      {
        modo: "perfil" | "externo"
        perfilId?: string
        nome: string
        valor: number
      }
    >()

    transacoesRelacionadasEdicao.forEach((item) => {
      if (!item.divisoes?.length) {
        return
      }

      item.divisoes.forEach((divisao) => {
        const chave = divisao.perfilId ? `perfil:${divisao.perfilId}` : `externo:${divisao.nome}`
        const acumulado = mapaDivisoes.get(chave)
        mapaDivisoes.set(chave, {
          modo: divisao.perfilId ? "perfil" : "externo",
          perfilId: divisao.perfilId ?? undefined,
          nome: divisao.perfilNome ?? divisao.nome,
          valor: arredondarMoeda((acumulado?.valor ?? 0) + divisao.valor),
        })
      })
    })

    const divisoes = mapaDivisoes.size
      ? Array.from(mapaDivisoes.values()).map((divisao) => ({
          modo: divisao.modo,
          perfilId: divisao.perfilId,
          nome: divisao.nome,
          valor: String(divisao.valor),
        }))
      : []

    reset({
      descricao: transacaoSelecionada.descricao,
      tipo: inferirTipoFormulario(transacaoSelecionada),
      valor: String(transacaoSelecionada.valorOriginal ?? transacaoSelecionada.valor),
      dataLancamento: primeiraData,
      categoriaId: transacaoSelecionada.categoriaId ?? "",
      contaId: transacaoSelecionada.contaId ?? "",
      meioPagamento: transacaoSelecionada.meioPagamento ?? "",
      observacao: transacaoSelecionada.observacao ?? "",
      parcelada: Boolean(transacaoSelecionada.parcelada),
      quantidadeParcelas: String(quantidadeParcelas),
      dividirTransacao: Boolean(transacaoSelecionada.compartilhada),
      divisoes,
    })
    setErroFormularioAvancado(null)
  }, [editorAberto, transacaoSelecionada, transacoesRelacionadasEdicao, reset])

  const tipoEditado = watch("tipo")
  const parcelada = watch("parcelada")
  const dividirTransacao = watch("dividirTransacao")
  const valorEditado = watch("valor")
  const divisoesFormulario = watch("divisoes")
  const contaIdEditado = watch("contaId")
  const meioPagamentoEditado = watch("meioPagamento")

  const contaEditadaObj = React.useMemo(
    () => contas.find((c) => c.id === contaIdEditado),
    [contas, contaIdEditado]
  )

  const meiosPagamentoEdicao = React.useMemo(
    () => obterMeiosPagamentoPorContaTipo(contaEditadaObj?.tipo),
    [contaEditadaObj]
  )

  const categoriasFiltradas = React.useMemo(() => {
    return categorias.filter((categoria) => {
      if (tipoEditado === "TRANSFERENCIA") {
        return categoria.tipo === "TRANSFERENCIA"
      }

      return categoria.tipo === tipoEditado
    })
  }, [categorias, tipoEditado])

  const perfisRelacionados = React.useMemo(
    () => perfis.filter((perfil) => perfil.id !== perfilAtivo?.id),
    [perfilAtivo?.id, perfis]
  )

  const totalEditado = React.useMemo(() => {
    const valor = parseNumeroMoeda(valorEditado ?? "")
    return Number.isFinite(valor) ? valor : 0
  }, [valorEditado])

  const totalDividido = React.useMemo(
    () =>
      divisoesFormulario.reduce((total, divisao) => {
        const valor = parseNumeroMoeda(divisao.valor ?? "")
        return Number.isFinite(valor) ? total + valor : total
      }, 0),
    [divisoesFormulario]
  )

  React.useEffect(() => {
    const categoriaAtual = getValues("categoriaId")
    if (!categoriaAtual) {
      return
    }

    const categoriaSelecionada = categorias.find((categoria) => categoria.id === categoriaAtual)
    if (!categoriaSelecionada || categoriaSelecionada.tipo !== tipoEditado) {
      setValue("categoriaId", "")
    }
  }, [categorias, getValues, setValue, tipoEditado])

  React.useEffect(() => {
    if (tipoEditado !== "DESPESA" && parcelada) {
      setValue("parcelada", false)
      setValue("quantidadeParcelas", "1")
    }

    if (tipoEditado === "TRANSFERENCIA" && dividirTransacao) {
      setValue("dividirTransacao", false)
    }
  }, [dividirTransacao, parcelada, setValue, tipoEditado])

  React.useEffect(() => {
    if (!dividirTransacao || !perfilAtivo) {
      if (!dividirTransacao && getValues("divisoes").length > 0) {
        replace([])
      }
      return
    }

    const atuais = getValues("divisoes")
    if (atuais.length === 0) {
      replace([
        criarDivisaoPerfilAtual(perfilAtivo.id, perfilAtivo.nome),
        criarDivisaoExterna(),
      ])
      return
    }

    const primeira = atuais[0]
    if (primeira?.perfilId !== perfilAtivo.id || primeira?.modo !== "perfil") {
      replace([
        {
          ...primeira,
          modo: "perfil",
          perfilId: perfilAtivo.id,
          nome: perfilAtivo.nome,
        },
        ...atuais.slice(1),
      ])
    }
  }, [dividirTransacao, getValues, perfilAtivo, replace])

  const atualizarMutation = useMutation({
    mutationFn: async (valores: FormularioEdicaoTransacao) => {
      if (!transacaoSelecionada) {
        throw new Error("Transacao nao encontrada")
      }

      const valorTotal = arredondarMoeda(parseNumeroMoeda(valores.valor))
      const quantidadeParcelas = valores.parcelada
        ? Math.max(1, Number(valores.quantidadeParcelas || "1"))
        : 1

      let divisoesPayload:
        | Array<{
            nome?: string
            valor: number
            perfilId?: string
          }>
        | null = null

      if (valores.dividirTransacao) {
        if (!perfilAtivo) {
          throw new Error("Nenhum perfil ativo encontrado para dividir a transacao.")
        }

        const divisoesNormalizadas = valores.divisoes
          .map((divisao, indice) => {
            const valor = arredondarMoeda(parseNumeroMoeda(divisao.valor ?? ""))
            const perfilId =
              indice === 0 ? perfilAtivo.id : divisao.modo === "perfil" ? divisao.perfilId : undefined
            const nome =
              indice === 0
                ? perfilAtivo.nome
                : divisao.modo === "externo"
                  ? divisao.nome?.trim()
                  : undefined

            return {
              perfilId,
              nome,
              valor,
              modo: indice === 0 ? "perfil" : divisao.modo,
            }
          })
          .filter((divisao) => divisao.valor > 0 || divisao.perfilId || divisao.nome)

        if (divisoesNormalizadas.length < 2) {
          throw new Error("Adicione ao menos a sua parte e mais um participante.")
        }

        const perfisUsados = new Set<string>()
        for (const divisao of divisoesNormalizadas) {
          if (divisao.valor <= 0) {
            throw new Error("Cada participante da divisao precisa ter um valor maior que zero.")
          }
          if (divisao.modo === "perfil" && !divisao.perfilId) {
            throw new Error("Selecione o perfil para cada participante interno.")
          }
          if (divisao.perfilId) {
            if (perfisUsados.has(divisao.perfilId)) {
              throw new Error("Nao repita o mesmo perfil na divisao da transacao.")
            }
            perfisUsados.add(divisao.perfilId)
          }
          if (divisao.modo === "externo" && !divisao.nome) {
            throw new Error("Informe o nome de cada participante externo.")
          }
        }

        const totalDividido = arredondarMoeda(
          divisoesNormalizadas.reduce((total, divisao) => total + divisao.valor, 0)
        )

        if (Math.abs(totalDividido - valorTotal) > 0.009) {
          throw new Error("A soma das divisoes precisa ser igual ao valor total da transacao.")
        }

        divisoesPayload = divisoesNormalizadas.map((divisao) => ({
          perfilId: divisao.perfilId,
          nome: divisao.nome,
          valor: divisao.valor,
        }))
      }

      return atualizarTransacaoApi(transacaoSelecionada.id, {
        descricao: valores.descricao,
        tipo: valores.tipo,
        valor: valorTotal,
        dataLancamento: valores.dataLancamento,
        observacao: valores.observacao,
        meioPagamento: valores.meioPagamento ?? null,
        contaId: valores.contaId,
        categoriaId: valores.categoriaId,
        quantidadeParcelas:
          valores.parcelada && quantidadeParcelas > 1 ? quantidadeParcelas : null,
        divisoes: divisoesPayload,
      })
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["transacoes"] })
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      setErroFormularioAvancado(null)
      setEditorAberto(false)
    },
    onError: (error) => {
      setErroFormularioAvancado(error instanceof Error ? error.message : "Nao foi possivel salvar a transacao.")
    },
  })

  const excluirMutation = useMutation({
    mutationFn: async () => {
      if (!transacaoSelecionada) {
        throw new Error("Transacao nao encontrada")
      }

      await excluirTransacaoApi(transacaoSelecionada.id)
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["transacoes"] })
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      setConfirmacaoExclusaoAberta(false)
      fecharPainel()
    },
  })

  const abrirTransacao = React.useCallback((transacaoId: string) => {
    setEditorAberto(false)
    setConfirmacaoExclusaoAberta(false)
    setTransacaoAbertaId(transacaoId)
  }, [])

  const fecharPainel = React.useCallback(() => {
    setConfirmacaoExclusaoAberta(false)
    setEditorAberto(false)
    setTransacaoAbertaId(null)
  }, [])

  const contaSelecionada = transacaoSelecionada?.contaId
    ? contas.find((item) => item.id === transacaoSelecionada.contaId)
    : undefined
  const categoriaSelecionada = transacaoSelecionada?.categoriaId
    ? categorias.find((item) => item.id === transacaoSelecionada.categoriaId)
    : undefined

  const copiarIdTransacao = React.useCallback(async () => {
    if (!transacaoSelecionada || !navigator.clipboard) {
      return
    }

    await navigator.clipboard.writeText(transacaoSelecionada.id)
  }, [transacaoSelecionada])

  const abrirModoEdicao = React.useCallback(() => {
    if (!transacaoSelecionada) {
      return
    }

    setErroFormularioAvancado(null)
    setEditorAberto(true)
  }, [transacaoSelecionada])

  const cancelarModoEdicao = React.useCallback(() => {
    setErroFormularioAvancado(null)
    setEditorAberto(false)
  }, [])

  return (
    <TransacaoExplorerContext.Provider value={{ abrirTransacao, transacoes }}>
      {children}

      <Sheet
        open={Boolean(transacaoSelecionada)}
        onOpenChange={(aberto) => {
          if (!aberto) {
            fecharPainel()
          }
        }}
      >
        <SheetContent className="w-full sm:max-w-lg" showCloseButton={false}>
          {transacaoSelecionada ? (
            <>
              <SheetHeader className="sr-only">
                <SheetTitle>Transacao</SheetTitle>
                <SheetDescription>{obterDataPorExtenso(transacaoSelecionada.data)}</SheetDescription>
              </SheetHeader>
              <div className="grid grid-cols-[2.5rem_1fr_2.5rem] items-start border-b border-border/70 px-4 py-4">
                <Button
                  variant="ghost"
                  className="justify-self-start hover:cursor-pointer"
                  size="icon-sm"
                  onClick={fecharPainel}
                >
                  <IconX className="size-4 text-muted-foreground" />
                  <span className="sr-only">Fechar transacao</span>
                </Button>
                <div className="space-y-1 px-3 text-center">
                  <p className="text-[11px] font-semibold uppercase tracking-[0.18em] text-muted-foreground">
                    {editorAberto ? "Editando transação" : "Transação"}
                  </p>
                  <p className="text-sm text-muted-foreground capitalize">
                    {obterDataPorExtenso(transacaoSelecionada.data)}
                  </p>
                </div>
                <DropdownMenu>
                  <DropdownMenuTrigger asChild>
                    <Button
                      variant="ghost"
                      className="justify-self-end hover:cursor-pointer"
                      size="icon-sm"
                    >
                      <IconDotsVertical className="size-4 text-muted-foreground" />
                      <span className="sr-only">Mais acoes da transacao</span>
                    </Button>
                  </DropdownMenuTrigger>
                  <DropdownMenuContent align="end" className="w-56 min-w-56">
                    <DropdownMenuItem onClick={editorAberto ? cancelarModoEdicao : abrirModoEdicao}>
                      <IconEdit />
                      {editorAberto ? "Sair do modo edicao" : "Modo edicao"}
                    </DropdownMenuItem>
                    <DropdownMenuItem onClick={() => void copiarIdTransacao()}>
                      <IconCopy />
                      Copiar ID
                    </DropdownMenuItem>
                    <DropdownMenuSeparator />
                    <DropdownMenuItem
                      variant="destructive"
                      onClick={() => setConfirmacaoExclusaoAberta(true)}
                    >
                      <IconTrash />
                      Excluir transação
                    </DropdownMenuItem>
                  </DropdownMenuContent>
                </DropdownMenu>
              </div>

              {editorAberto ? (
                <form
                  className="flex min-h-0 flex-1 flex-col"
                  onSubmit={handleSubmit(async (valores) => {
                    await atualizarMutation.mutateAsync(valores)
                  })}
                >
                  <div className="flex-1 space-y-4 overflow-y-auto p-6">
                    <div className="grid gap-4 md:grid-cols-[1fr_auto] md:items-start">
                      <div className="space-y-1.5">
                        <Label className="text-xs font-medium">Descricao</Label>
                        <Input {...register("descricao")} />
                        {errors.descricao ? (
                          <p className="text-xs text-destructive">{errors.descricao.message}</p>
                        ) : null}
                      </div>
                      <div className="space-y-1.5">
                        <Label className="text-xs font-medium">Valor em {moeda}</Label>
                        <Input
                          className="min-w-32"
                          type="number"
                          step="0.01"
                          placeholder={`${obterSimboloMoeda(moeda)} 0,00`}
                          {...register("valor")}
                        />
                        {errors.valor ? (
                          <p className="text-xs text-destructive">{errors.valor.message}</p>
                        ) : null}
                      </div>
                    </div>

                    <div className="grid gap-4 md:grid-cols-2">
                      <div className="space-y-1.5">
                        <Label className="text-xs font-medium">Tipo</Label>
                        <Controller
                          control={control}
                          name="tipo"
                          render={({ field }) => (
                            <Select value={field.value} onValueChange={field.onChange}>
                              <SelectTrigger>
                                <SelectValue />
                              </SelectTrigger>
                              <SelectContent>
                                <SelectItem value="DESPESA">Despesa</SelectItem>
                                <SelectItem value="RECEITA">Receita</SelectItem>
                                <SelectItem value="TRANSFERENCIA">Transferencia</SelectItem>
                              </SelectContent>
                            </Select>
                          )}
                        />
                      </div>

                      <div className="space-y-1.5">
                        <Label className="text-xs font-medium">Data</Label>
                        <Input type="date" {...register("dataLancamento")} />
                        {errors.dataLancamento ? (
                          <p className="text-xs text-destructive">
                            {errors.dataLancamento.message}
                          </p>
                        ) : null}
                      </div>
                    </div>

                    {/* ── Conta / Cartão ──────────────────────────────────── */}
                    <div className="space-y-1.5">
                      <Label className="text-xs font-medium">
                        Conta ou cartão <span className="text-destructive">*</span>
                      </Label>
                      <Controller
                        control={control}
                        name="contaId"
                        render={({ field }) => {
                          const contasNormais = contas.filter(
                            (c) => c.tipo !== "cartao_credito"
                          )
                          const cartoes = contas.filter(
                            (c) => c.tipo === "cartao_credito"
                          )
                          const rotulos: Record<string, string> = {
                            corrente: "Corrente",
                            poupanca: "Poupança",
                            investimento: "Investimento",
                            carteira: "Carteira",
                            cripto: "Cripto",
                          }
                          const contaSel = contas.find((c) => c.id === field.value)

                          return (
                            <Select value={field.value} onValueChange={field.onChange}>
                              <SelectTrigger className="h-auto min-h-10 w-full">
                                {contaSel ? (
                                  <div className="flex items-center gap-2.5 py-1">
                                    <LogoBanco
                                      instituicao={contaSel.instituicao}
                                      tamanho="sm"
                                    />
                                    <div className="min-w-0 text-left">
                                      <p className="text-sm font-medium leading-none">
                                        {contaSel.nome}
                                      </p>
                                      <p className="mt-0.5 text-xs text-muted-foreground">
                                        {contaSel.tipo === "cartao_credito"
                                          ? `Limite ${formatarMoeda(contaSel.saldoAtual)}`
                                          : `Saldo ${formatarMoeda(contaSel.saldoAtual)}`}
                                        {contaSel.diaFechamento
                                          ? ` · Fecha dia ${contaSel.diaFechamento}`
                                          : ""}
                                      </p>
                                    </div>
                                  </div>
                                ) : (
                                  <SelectValue placeholder="Selecione uma conta ou cartão" />
                                )}
                              </SelectTrigger>
                              <SelectContent>
                                {contasNormais.length > 0 && (
                                  <SelectGroup>
                                    <SelectLabel className="px-2 py-1.5 text-xs font-semibold text-muted-foreground">
                                      Contas
                                    </SelectLabel>
                                    {contasNormais.map((conta) => (
                                      <SelectItem
                                        key={conta.id}
                                        value={conta.id}
                                        className="py-2"
                                      >
                                        <div className="flex items-center gap-2.5">
                                          <LogoBanco
                                            instituicao={conta.instituicao}
                                            tamanho="sm"
                                          />
                                          <div className="min-w-0">
                                            <p className="text-sm font-medium leading-none">
                                              {conta.nome}
                                            </p>
                                            <p className="mt-0.5 text-xs text-muted-foreground">
                                              {rotulos[conta.tipo] ?? conta.tipo} ·{" "}
                                              {formatarMoeda(conta.saldoAtual)}
                                            </p>
                                          </div>
                                        </div>
                                      </SelectItem>
                                    ))}
                                  </SelectGroup>
                                )}
                                {cartoes.length > 0 && (
                                  <SelectGroup>
                                    <SelectLabel className="px-2 py-1.5 text-xs font-semibold text-muted-foreground">
                                      Cartões de crédito
                                    </SelectLabel>
                                    {cartoes.map((conta) => (
                                      <SelectItem
                                        key={conta.id}
                                        value={conta.id}
                                        className="py-2"
                                      >
                                        <div className="flex items-center gap-2.5">
                                          <LogoBanco
                                            instituicao={conta.instituicao}
                                            tamanho="sm"
                                          />
                                          <div className="min-w-0">
                                            <p className="text-sm font-medium leading-none">
                                              {conta.nome}
                                            </p>
                                            <p className="mt-0.5 text-xs text-muted-foreground">
                                              Limite {formatarMoeda(conta.saldoAtual)}
                                              {conta.diaFechamento
                                                ? ` · Fecha dia ${conta.diaFechamento}`
                                                : ""}
                                            </p>
                                          </div>
                                        </div>
                                      </SelectItem>
                                    ))}
                                  </SelectGroup>
                                )}
                                {contas.length === 0 && (
                                  <div className="px-2 py-4 text-center text-xs text-muted-foreground">
                                    Nenhuma conta cadastrada.
                                  </div>
                                )}
                              </SelectContent>
                            </Select>
                          )
                        }}
                      />
                      {errors.contaId ? (
                        <p className="text-xs text-destructive">{errors.contaId.message}</p>
                      ) : null}
                    </div>

                    <div className="space-y-1.5">
                      <Label className="text-xs font-medium">Categoria</Label>
                      <Controller
                        control={control}
                        name="categoriaId"
                        render={({ field }) => (
                          <Select value={field.value} onValueChange={field.onChange}>
                            <SelectTrigger>
                              <SelectValue placeholder="Selecione a categoria" />
                            </SelectTrigger>
                            <SelectContent>
                              {categoriasFiltradas.map((categoria) => (
                                <SelectItem key={categoria.id} value={categoria.id}>
                                  {categoria.nome}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        )}
                      />
                      {errors.categoriaId ? (
                        <p className="text-xs text-destructive">
                          {errors.categoriaId.message}
                        </p>
                      ) : null}
                    </div>

                    {/* Meio de pagamento na edição */}
                    {contaIdEditado ? (
                      <div className="space-y-1.5">
                        <Label className="text-xs font-medium">Meio de pagamento</Label>
                        <Controller
                          control={control}
                          name="meioPagamento"
                          render={({ field }) => (
                            <div className="flex flex-wrap gap-2">
                              {meiosPagamentoEdicao.map((opcao) => (
                                <button
                                  key={opcao.valor}
                                  type="button"
                                  onClick={() => field.onChange(opcao.valor)}
                                  className={cn(
                                    "rounded-md border px-3 py-1.5 text-xs font-medium transition-colors",
                                    field.value === opcao.valor
                                      ? "border-primary bg-primary text-primary-foreground"
                                      : "border-border/70 bg-muted/20 text-foreground hover:bg-muted/50"
                                  )}
                                >
                                  {opcao.rotulo}
                                </button>
                              ))}
                            </div>
                          )}
                        />
                      </div>
                    ) : null}

                    <div className="space-y-1.5">
                      <Label className="text-xs font-medium">Nota</Label>
                      <Textarea
                        className="min-h-24"
                        placeholder="Adicione um contexto util para esta transacao"
                        {...register("observacao")}
                      />
                      {errors.observacao ? (
                        <p className="text-xs text-destructive">{errors.observacao.message}</p>
                      ) : null}
                    </div>

                    <div className="grid gap-4">
                      <div className="min-w-0 space-y-3 border border-border/70 bg-muted/10 p-4">
                        <div className="flex items-start justify-between gap-3">
                          <div className="min-w-0">
                            <Label className="text-xs font-medium">Parcelar transacao</Label>
                            <p className="mt-1 text-xs text-muted-foreground">
                              Atualize a quantidade de parcelas futuras desta transacao.
                            </p>
                          </div>
                          <Controller
                            control={control}
                            name="parcelada"
                            render={({ field }) => (
                              <Checkbox
                                checked={field.value}
                                disabled={tipoEditado !== "DESPESA"}
                                onCheckedChange={(checked: boolean | "indeterminate") =>
                                  field.onChange(Boolean(checked))
                                }
                              />
                            )}
                          />
                        </div>

                        {parcelada ? (
                          <div className="space-y-1.5">
                            <Label className="text-xs font-medium">Quantidade de parcelas</Label>
                            <Input
                              type="number"
                              min="2"
                              max="360"
                              step="1"
                              placeholder="Ex.: 60"
                              {...register("quantidadeParcelas")}
                            />
                          </div>
                        ) : null}
                      </div>

                      <div className="min-w-0 space-y-3 border border-border/70 bg-muted/10 p-4">
                        <div className="flex items-start justify-between gap-3">
                          <div className="min-w-0">
                            <Label className="text-xs font-medium">Dividir com alguem</Label>
                            <p className="mt-1 text-xs text-muted-foreground">
                              Rateie com perfis do Kofre ou participantes externos.
                            </p>
                          </div>
                          <Controller
                            control={control}
                            name="dividirTransacao"
                            render={({ field }) => (
                              <Checkbox
                                checked={field.value}
                                disabled={tipoEditado === "TRANSFERENCIA"}
                                onCheckedChange={(checked: boolean | "indeterminate") =>
                                  field.onChange(Boolean(checked))
                                }
                              />
                            )}
                          />
                        </div>

                        {dividirTransacao ? (
                          <div className="space-y-3">
                            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                              <span className="text-muted-foreground">
                                Rateado: {formatarMoeda(totalDividido)} de {formatarMoeda(totalEditado)}
                              </span>
                              <span
                                className={
                                  Math.abs(totalDividido - totalEditado) <= 0.009
                                    ? "text-emerald-600 dark:text-emerald-400"
                                    : "text-destructive"
                                }
                              >
                                Restante: {formatarMoeda(arredondarMoeda(totalEditado - totalDividido))}
                              </span>
                            </div>

                            <div className="space-y-3 min-w-0">
                              {divisaoFields.map((field, indice) => {
                                const modoAtual =
                                  divisoesFormulario[indice]?.modo ?? field.modo ?? "externo"
                                const ehPerfilAtual = indice === 0

                                return (
                                  <div
                                    key={field.id}
                                    className="min-w-0 space-y-3 border border-border/70 bg-background p-3"
                                  >
                                    <div className="flex items-center justify-between gap-2">
                                      <p className="text-xs font-medium">
                                        {ehPerfilAtual ? "Sua parte" : `Participante ${indice + 1}`}
                                      </p>
                                      {ehPerfilAtual ? (
                                        <Badge variant="secondary">Perfil atual</Badge>
                                      ) : (
                                        <Button
                                          type="button"
                                          variant="ghost"
                                          size="icon-sm"
                                          onClick={() => remove(indice)}
                                        >
                                          <IconTrash className="size-3.5" />
                                        </Button>
                                      )}
                                    </div>

                                    {!ehPerfilAtual ? (
                                      <Controller
                                        control={control}
                                        name={`divisoes.${indice}.modo`}
                                        render={({ field: modoField }) => (
                                          <Select
                                            value={modoField.value}
                                            onValueChange={(valor) =>
                                              modoField.onChange(valor as "perfil" | "externo")
                                            }
                                          >
                                            <SelectTrigger>
                                              <SelectValue />
                                            </SelectTrigger>
                                            <SelectContent>
                                              <SelectItem value="perfil">Perfil do Kofre</SelectItem>
                                              <SelectItem value="externo">Participante externo</SelectItem>
                                            </SelectContent>
                                          </Select>
                                        )}
                                      />
                                    ) : null}

                                    <div className="grid min-w-0 gap-3 sm:grid-cols-[minmax(0,1fr)_132px]">
                                      {ehPerfilAtual || modoAtual === "perfil" ? (
                                        <Controller
                                          control={control}
                                          name={`divisoes.${indice}.perfilId`}
                                          render={({ field: perfilField }) => (
                                            <Select
                                              value={
                                                ehPerfilAtual
                                                  ? perfilAtivo?.id ?? perfilField.value ?? ""
                                                  : perfilField.value ?? ""
                                              }
                                              onValueChange={perfilField.onChange}
                                              disabled={ehPerfilAtual}
                                            >
                                              <SelectTrigger className="min-w-0">
                                                <SelectValue placeholder="Selecione o perfil" />
                                              </SelectTrigger>
                                              <SelectContent>
                                                {(ehPerfilAtual
                                                  ? perfilAtivo
                                                    ? [perfilAtivo]
                                                    : []
                                                  : perfisRelacionados
                                                ).map((perfil) => (
                                                  <SelectItem key={perfil.id} value={perfil.id}>
                                                    {perfil.nome}
                                                  </SelectItem>
                                                ))}
                                              </SelectContent>
                                            </Select>
                                          )}
                                        />
                                      ) : (
                                        <Input
                                          className="min-w-0"
                                          placeholder="Nome do participante"
                                          {...register(`divisoes.${indice}.nome`)}
                                        />
                                      )}

                                      <Input
                                        className="min-w-0"
                                        type="number"
                                        step="0.01"
                                        placeholder={`${obterSimboloMoeda(moeda)} 0,00`}
                                        {...register(`divisoes.${indice}.valor`)}
                                      />
                                    </div>
                                  </div>
                                )
                              })}
                            </div>

                            <div className="flex flex-col gap-2 sm:flex-row sm:flex-wrap">
                              <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                className="w-full sm:w-auto"
                                onClick={() => append(criarDivisaoExterna())}
                              >
                                <IconPlus className="size-3.5" />
                                Participante externo
                              </Button>
                              <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                className="w-full sm:w-auto"
                                disabled={perfisRelacionados.length === 0}
                                onClick={() =>
                                  append({
                                    modo: "perfil",
                                    perfilId: perfisRelacionados[0]?.id ?? "",
                                    nome: "",
                                    valor: "",
                                  })
                                }
                              >
                                <IconPlus className="size-3.5" />
                                Perfil do Kofre
                              </Button>
                            </div>
                          </div>
                        ) : null}
                      </div>
                    </div>

                    {erroFormularioAvancado ? (
                      <div className="border border-destructive/40 bg-destructive/5 p-3 text-sm text-destructive">
                        {erroFormularioAvancado}
                      </div>
                    ) : null}
                  </div>

                  <SheetFooter className="border-t border-border/70 bg-background/95 px-6 py-4 backdrop-blur-sm">
                    <div className="flex w-full items-center justify-end gap-2">
                      <Button type="button" variant="outline" onClick={cancelarModoEdicao}>
                        Cancelar
                      </Button>
                      <Button disabled={isSubmitting || atualizarMutation.isPending} type="submit">
                        {isSubmitting || atualizarMutation.isPending ? "Salvando..." : "Salvar"}
                      </Button>
                    </div>
                  </SheetFooter>
                </form>
              ) : (
                <div className="flex-1 space-y-6 overflow-y-auto p-6">
                  <div className="space-y-3 text-center">
                    <p className="text-3xl font-semibold leading-tight">
                      {transacaoSelecionada.descricao}
                    </p>
                    <p
                      className={cn("text-4xl font-semibold", corValorTransacao(transacaoSelecionada))}
                    >
                      {formatarMoeda(transacaoSelecionada.valor)}
                    </p>
                    <div className="flex flex-wrap items-center justify-center gap-2">
                      {transacaoSelecionada.parcelada &&
                      transacaoSelecionada.parcelaNumero &&
                      transacaoSelecionada.parcelaTotal ? (
                        <Badge variant="outline">
                          Parcela {transacaoSelecionada.parcelaNumero}/
                          {transacaoSelecionada.parcelaTotal}
                        </Badge>
                      ) : null}
                      {transacaoSelecionada.compartilhada ? (
                        <Badge variant="outline">Dividida</Badge>
                      ) : null}
                    </div>
                  </div>

                  <div className="space-y-3 rounded-md border border-border/70 p-4">
                    <p className="text-muted-foreground">
                      Categoria
                    </p>
                    <div className="flex items-center justify-between gap-3">
                      <div className="flex items-center gap-3">
                        <Badge variant="secondary">{transacaoSelecionada.categoria}</Badge>
                        <span className="text-sm text-muted-foreground">
                          {transacaoSelecionada.subcategoria}
                        </span>
                      </div>
                    </div>
                  </div>

                  <div className="grid gap-3">
                    <div className="rounded-md border border-border/70 p-4">
                      <p className="text-muted-foreground">
                        Conta
                      </p>
                      <div className="mt-3 flex items-center gap-3">
                        <LogoBanco
                          instituicao={contaSelecionada?.instituicao ?? transacaoSelecionada.contaInstituicao}
                        />
                        <div>
                          <p className="text-sm font-medium">{transacaoSelecionada.conta}</p>
                          <p className="text-xs text-muted-foreground">
                            {obterRotuloConta(contaSelecionada?.tipo ?? transacaoSelecionada.contaTipo)}
                          </p>
                        </div>
                      </div>
                    </div>

                    <div className="grid gap-3 md:grid-cols-2">
                      <div className="rounded-md border border-border/70 p-4">
                        <p className="text-muted-foreground">
                          Data
                        </p>
                        <p className="mt-2 font-medium">
                          {formatarData(transacaoSelecionada.data)}
                        </p>
                      </div>
                      <div className="rounded-md border border-border/70 p-4">
                        <p className="text-muted-foreground">
                          Tipo
                        </p>
                        <p className="mt-2 font-medium capitalize">
                          {transacaoSelecionada.tipo}
                        </p>
                      </div>
                    </div>

                    {transacaoSelecionada.meioPagamento ? (
                      <div className="rounded-md border border-border/70 p-4">
                        <p className="text-muted-foreground">Meio de pagamento</p>
                        <p className="mt-2 font-medium">
                          {rotulosMeioPagamento[transacaoSelecionada.meioPagamento] ?? transacaoSelecionada.meioPagamento}
                        </p>
                      </div>
                    ) : null}

                    {(transacaoSelecionada.valorOriginal &&
                      transacaoSelecionada.valorOriginal !== transacaoSelecionada.valor) ||
                    transacaoSelecionada.grupoParcelamentoId ? (
                      <div className="grid gap-3 md:grid-cols-2">
                        <div className="rounded-md border border-border/70 p-4">
                          <p className="text-muted-foreground">Valor original</p>
                          <p className="mt-2 font-medium">
                            {formatarMoeda(
                              transacaoSelecionada.valorOriginal ?? transacaoSelecionada.valor
                            )}
                          </p>
                        </div>
                        <div className="rounded-md border border-border/70 p-4">
                          <p className="text-muted-foreground">Parcelamento</p>
                          <p className="mt-2 font-medium">
                            {transacaoSelecionada.parcelada &&
                            transacaoSelecionada.parcelaNumero &&
                            transacaoSelecionada.parcelaTotal
                              ? `${transacaoSelecionada.parcelaNumero}/${transacaoSelecionada.parcelaTotal}`
                              : "Lancamento unico"}
                          </p>
                        </div>
                      </div>
                    ) : null}

                    {transacaoSelecionada.compartilhada && transacaoSelecionada.divisoes?.length ? (
                      <div className="rounded-md border border-border/70 p-4">
                        <p className="text-muted-foreground">Divisao da transacao</p>
                        <div className="mt-3 space-y-2">
                          {transacaoSelecionada.divisoes.map((divisao) => (
                            <div
                              key={divisao.id}
                              className="flex items-center justify-between gap-3 border border-border/60 px-3 py-2"
                            >
                              <div>
                                <p className="text-sm font-medium">
                                  {divisao.perfilNome ?? divisao.nome}
                                </p>
                                <p className="text-xs text-muted-foreground">
                                  {divisao.perfilId ? "Perfil do Kofre" : "Participante externo"}
                                </p>
                              </div>
                              <span className="text-sm font-semibold">
                                {formatarMoeda(divisao.valor)}
                              </span>
                            </div>
                          ))}
                        </div>
                      </div>
                    ) : null}

                    <div className="rounded-md border border-border/70 p-4">
                      <p className="text-muted-foreground">
                        Nota
                      </p>
                      <p className="mt-2 text-sm text-muted-foreground">
                        {transacaoSelecionada.observacao?.trim()
                          ? transacaoSelecionada.observacao
                          : "Nenhuma nota adicionada para esta transacao."}
                      </p>
                    </div>

                    {categoriaSelecionada?.grupo ? (
                      <div className="rounded-md border border-border/70 p-4">
                        <p className="text-muted-foreground">
                          Grupo da categoria
                        </p>
                        <p className="mt-2 font-medium">
                          {categoriaSelecionada.grupo}
                        </p>
                      </div>
                    ) : null}
                  </div>
                </div>
              )}
            </>
          ) : null}
        </SheetContent>
      </Sheet>

      <Dialog open={confirmacaoExclusaoAberta} onOpenChange={setConfirmacaoExclusaoAberta}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Excluir transacao</DialogTitle>
            <DialogDescription>
              Essa acao remove a transacao selecionada e atualiza o saldo da conta.
            </DialogDescription>
          </DialogHeader>
          <div className="rounded-md border border-border/70 bg-muted/20 p-4">
            <p className="font-medium">{transacaoSelecionada?.descricao}</p>
            <p className="mt-1 text-sm text-muted-foreground">
              {transacaoSelecionada ? formatarMoeda(transacaoSelecionada.valor) : ""}
            </p>
          </div>
          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              onClick={() => setConfirmacaoExclusaoAberta(false)}
            >
              Cancelar
            </Button>
            <Button
              type="button"
              variant="destructive"
              disabled={excluirMutation.isPending}
              onClick={() => void excluirMutation.mutateAsync()}
            >
              {excluirMutation.isPending ? "Excluindo..." : "Excluir transacao"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </TransacaoExplorerContext.Provider>
  )
}

export function useTransacaoExplorer() {
  const context = React.useContext(TransacaoExplorerContext)

  if (!context) {
    throw new Error("useTransacaoExplorer precisa ser usado dentro do provider")
  }

  return context
}

export function BuscaGlobalTransacoes() {
  const navigate = useNavigate()
  const { abrirTransacao, transacoes } = useTransacaoExplorer()
  const [termo, setTermo] = React.useState("")
  const [aberta, setAberta] = React.useState(false)
  const [indiceAtivo, setIndiceAtivo] = React.useState(0)
  const inputRef = React.useRef<HTMLInputElement | null>(null)

  React.useEffect(() => {
    function lidarAtalho(event: KeyboardEvent) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
        event.preventDefault()
        setAberta(true)
      }
    }

    window.addEventListener("keydown", lidarAtalho)
    return () => window.removeEventListener("keydown", lidarAtalho)
  }, [])

  const resultados = React.useMemo(() => {
    const consulta = termo.trim().toLowerCase()
    if (consulta.length < 2) {
      return []
    }

    return transacoes
      .filter((item) =>
        [
          item.descricao,
          item.categoria,
          item.subcategoria,
          item.conta,
          item.observacao ?? "",
        ]
          .join(" ")
          .toLowerCase()
          .includes(consulta)
      )
      .slice(0, 8)
  }, [termo, transacoes])

  React.useEffect(() => {
    if (!aberta) {
      return
    }

    const frame = window.requestAnimationFrame(() => {
      inputRef.current?.focus()
    })

    return () => window.cancelAnimationFrame(frame)
  }, [aberta])

  React.useEffect(() => {
    setIndiceAtivo(0)
  }, [termo])

  const abrirResultado = (transacaoId: string) => {
    abrirTransacao(transacaoId)
    setTermo("")
    setAberta(false)
    setIndiceAtivo(0)
  }

  return (
    <>
      <Button
        type="button"
        variant="ghost"
        className="w-full justify-start gap-3 border border-sidebar-border/80 bg-sidebar-accent/30 px-3 py-2 text-left font-normal hover:cursor-pointer hover:bg-sidebar-accent/60 group-data-[collapsible=icon]:justify-center group-data-[collapsible=icon]:px-2"
        onClick={() => setAberta(true)}
      >
        <IconSearch className="size-3 shrink-0 text-sidebar-foreground/70" />
        <span className="min-w-0 flex-1 truncate text-sm text-sidebar-foreground/70 group-data-[collapsible=icon]:hidden">
          Buscar...
        </span>
        <span className="border border-sidebar-border/80 bg-sidebar px-2 py-0.5 text-[0.565rem] text-sidebar-foreground/70 group-data-[collapsible=icon]:hidden rounded-md">
          Ctrl+K
        </span>
      </Button>

      <Dialog
        open={aberta}
        onOpenChange={(open) => {
          setAberta(open)
          if (!open) {
            setTermo("")
            setIndiceAtivo(0)
          }
        }}
      >
        <DialogContent className="max-w-2xl gap-0 overflow-hidden p-0" showCloseButton={false}>
          <DialogHeader className="sr-only">
            <DialogTitle>Buscar transacoes</DialogTitle>
            <DialogDescription>
              Busque transacoes por descricao, categoria, conta ou nota.
            </DialogDescription>
          </DialogHeader>

          <div className="border-b border-border/70 px-4 py-4">
            <div className="flex items-center gap-3">
              <div className="border border-border/70 bg-muted/30 p-2 text-muted-foreground rounded-md">
                <IconSearch className="size-5" />
              </div>
              <Input
                ref={inputRef}
                className="h-auto border-0 bg-transparent px-0 text-lg shadow-none focus-visible:ring-0"
                placeholder="Buscar transações..."
                value={termo}
                onChange={(event) => setTermo(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "ArrowDown") {
                    event.preventDefault()
                    setIndiceAtivo((atual) =>
                      Math.min(resultados.length - 1, atual + 1)
                    )
                  }

                  if (event.key === "ArrowUp") {
                    event.preventDefault()
                    setIndiceAtivo((atual) => Math.max(0, atual - 1))
                  }

                  if (event.key === "Enter" && resultados[indiceAtivo]) {
                    event.preventDefault()
                    abrirResultado(resultados[indiceAtivo].id)
                  }
                }}
              />
              <Button
                type="button"
                size="xs"
                variant="outline"
                className="px-2 text-muted-foreground"
                onClick={() => setAberta(false)}
              >
                esc
              </Button>
            </div>
          </div>

          <div className="min-h-80 max-h-[50vh] overflow-y-auto">
            {termo.trim().length < 2 ? (
              <div className="flex min-h-80 flex-col items-center justify-center px-6 text-center">
                <div className="border border-border/70 bg-muted/20 p-4 text-muted-foreground">
                  <IconSearch className="size-7" />
                </div>
                <p className="mt-6 text-2xl font-medium">Busque por transacoes</p>
                <p className="mt-2 max-w-sm text-sm text-muted-foreground">
                  Digite para encontrar por descricao, categoria, conta ou nota.
                </p>
              </div>
            ) : resultados.length === 0 ? (
              <div className="flex min-h-80 flex-col items-center justify-center px-6 text-center">
                <div className="border border-border/70 bg-muted/20 p-4 text-muted-foreground">
                  <IconSearch className="size-7" />
                </div>
                <p className="mt-6 text-xl font-medium">Nenhuma transacao encontrada</p>
                <p className="mt-2 max-w-sm text-sm text-muted-foreground">
                  Tente outro termo ou abra a tela completa de transacoes para refinar.
                </p>
              </div>
            ) : (
              <div className="divide-y divide-border/60">
                {resultados.map((transacao, indice) => (
                  <Button
                    key={transacao.id}
                    type="button"
                    variant="ghost"
                    className={cn(
                      "h-auto w-full justify-between gap-4 px-4 py-3 text-left font-normal transition-colors hover:bg-muted/50 hover:cursor-pointer",
                      indice === indiceAtivo && "bg-muted/30"
                    )}
                    onMouseEnter={() => setIndiceAtivo(indice)}
                    onClick={() => abrirResultado(transacao.id)}
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <LogoBanco instituicao={transacao.contaInstituicao} tamanho="sm" />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-medium">{transacao.descricao}</p>
                        <p className="mt-1 truncate text-xs text-muted-foreground">
                          {transacao.categoria} • {transacao.conta} • {formatarData(transacao.data)}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-3">
                      <span className="text-sm font-semibold">
                        {formatarMoeda(transacao.valor)}
                      </span>
                      <IconChevronRight className="size-4 text-muted-foreground" />
                    </div>
                  </Button>
                ))}
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border/70 px-4 py-3 text-xs text-muted-foreground">
            <div className="flex flex-wrap items-center gap-3">
              <span className="inline-flex items-center gap-1">
                <span className="border border-border/70 bg-muted/20 px-1.5 py-0.5 rounded-md">
                  <IconArrowUp className="size-3" />
                </span>
                <span className="border border-border/70 bg-muted/20 px-1.5 py-0.5 rounded-md">
                  <IconArrowDown className="size-3" />
                </span>
                navegar
              </span>
              <span className="inline-flex items-center gap-1">
                <span className="border border-border/70 bg-muted/20 px-1.5 py-0.5 rounded-md">
                  <IconCornerDownLeft className="size-3" />
                </span>
                selecionar
              </span>
            </div>
            <Button
              type="button"
              variant="ghost"
              className="h-auto px-0 text-muted-foreground/70 hover:text-primary hover:bg-transparent hover:cursor-pointer"
              onClick={() => {
                setAberta(false)
                navigate("/transacoes")
              }}
            >
              Ver todas as transacoes
              <IconArrowRight className="size-3.5" />
            </Button>
          </div>
        </DialogContent>
      </Dialog>
    </>
  )
}
