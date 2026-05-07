import * as React from "react"
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { Controller, useForm } from "react-hook-form"
import { zodResolver } from "@hookform/resolvers/zod"
import { z } from "zod"
import { IconPlus, IconSearch } from "@tabler/icons-react"

import {
  criarCategoriaApi,
  criarTransacaoApi,
  listarCategoriasApi,
  listarTransacoesApi,
} from "@/features/transacoes/api/transacoes-api"
import { listarContasApi } from "@/features/contas/api/contas-api"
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
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet"
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select"
import { formatarData, formatarMoeda } from "@/shared/lib/formatadores"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"

const schema = z.object({
  descricao: z.string().min(3, "Informe uma descricao valida"),
  categoriaId: z.string().min(1, "Selecione uma categoria"),
  valor: z
    .string()
    .min(1, "Informe um valor")
    .refine((valor) => Number(valor) > 0, "Informe um valor maior que zero"),
  contaId: z.string().min(1, "Selecione uma conta"),
  tipo: z.enum(["RECEITA", "DESPESA", "TRANSFERENCIA"]),
})

type FormularioTransacao = z.infer<typeof schema>

const categoriasPadrao = [
  { nome: "Alimentacao", cor: "#14b8a6", icone: "shopping-cart" },
  { nome: "Transporte", cor: "#0891b2", icone: "car" },
  { nome: "Lazer", cor: "#f59e0b", icone: "sparkles" },
  { nome: "Renda", cor: "#22c55e", icone: "wallet" },
] as const

export function PaginaTransacoes() {
  const queryClient = useQueryClient()
  const bootstrapCategoriasExecutado = React.useRef(false)
  const [busca, setBusca] = React.useState("")
  const [aberto, setAberto] = React.useState(false)
  const contasQuery = useQuery({
    queryKey: ["contas"],
    queryFn: listarContasApi,
  })
  const categoriasQuery = useQuery({
    queryKey: ["categorias"],
    queryFn: listarCategoriasApi,
  })
  const transacoesQuery = useQuery({
    queryKey: ["transacoes", contasQuery.data, categoriasQuery.data],
    queryFn: () =>
      listarTransacoesApi(categoriasQuery.data ?? [], contasQuery.data ?? []),
    enabled: Boolean(contasQuery.data && categoriasQuery.data),
  })
  const criarCategoriaMutation = useMutation({
    mutationFn: criarCategoriaApi,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["categorias"] })
    },
  })
  const criarTransacaoMutation = useMutation({
    mutationFn: criarTransacaoApi,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["transacoes"] })
      await queryClient.invalidateQueries({ queryKey: ["contas"] })
      reset()
      setAberto(false)
    },
  })

  const {
    control,
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<FormularioTransacao>({
    resolver: zodResolver(schema),
    defaultValues: {
      tipo: "DESPESA",
    },
  })

  React.useEffect(() => {
    if (
      categoriasQuery.isSuccess &&
      categoriasQuery.data.length === 0 &&
      !bootstrapCategoriasExecutado.current
    ) {
      bootstrapCategoriasExecutado.current = true
      void Promise.all(
        categoriasPadrao.map((categoria) =>
          criarCategoriaMutation.mutateAsync({
            nome: categoria.nome,
            cor: categoria.cor,
            icone: categoria.icone,
          })
        )
      )
    }
  }, [
    categoriasQuery.data,
    categoriasQuery.isSuccess,
    criarCategoriaMutation,
  ])

  const transacoes = transacoesQuery.data ?? []
  const transacoesFiltradas = transacoes.filter((item) => {
    const alvo = `${item.descricao} ${item.categoria} ${item.tag}`.toLowerCase()
    return alvo.includes(busca.toLowerCase())
  })

  const onSubmit = async (valores: FormularioTransacao) => {
    await criarTransacaoMutation.mutateAsync({
      descricao: valores.descricao,
      tipo: valores.tipo,
      valor: Number(valores.valor),
      dataLancamento: new Date().toISOString().slice(0, 10),
      contaId: valores.contaId,
      categoriaId: valores.categoriaId,
    })
  }

  return (
    <div className="space-y-6">
      <CabecalhoPagina
        titulo="Transacoes"
        descricao="CRUD inicial de receitas, despesas e transferencias com busca local."
        acoes={
          <Sheet open={aberto} onOpenChange={setAberto}>
            <SheetTrigger asChild>
              <Button>
                <IconPlus />
                Nova transacao
              </Button>
            </SheetTrigger>
            <SheetContent>
              <SheetHeader>
                <SheetTitle>Registrar transacao</SheetTitle>
                <SheetDescription>
                  Adicione um novo lancamento financeiro rapidamente.
                </SheetDescription>
              </SheetHeader>
              <form
                className="space-y-4 p-6"
                onSubmit={handleSubmit(onSubmit)}
              >
                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Descricao</Label>
                  <Input {...register("descricao")} />
                  {errors.descricao ? (
                    <p className="text-xs text-destructive">
                      {errors.descricao.message}
                    </p>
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
                          <SelectItem value="DESPESA">Despesa</SelectItem>
                          <SelectItem value="RECEITA">Receita</SelectItem>
                          <SelectItem value="TRANSFERENCIA">
                            Transferencia
                          </SelectItem>
                        </SelectContent>
                      </Select>
                    )}
                  />
                  {errors.tipo ? (
                    <p className="text-xs text-destructive">
                      {errors.tipo.message}
                    </p>
                  ) : null}
                </div>
                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Categoria</Label>
                  <Controller
                    control={control}
                    name="categoriaId"
                    render={({ field }) => (
                      <Select
                        value={field.value}
                        onValueChange={field.onChange}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="Selecione" />
                        </SelectTrigger>
                        <SelectContent>
                          {(categoriasQuery.data ?? []).map((categoria) => (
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
                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Valor</Label>
                  <Input type="number" step="0.01" {...register("valor")} />
                  {errors.valor ? (
                    <p className="text-xs text-destructive">
                      {errors.valor.message}
                    </p>
                  ) : null}
                </div>
                <div className="space-y-1.5">
                  <Label className="text-xs font-medium">Conta</Label>
                  <Controller
                    control={control}
                    name="contaId"
                    render={({ field }) => (
                      <Select
                        value={field.value}
                        onValueChange={field.onChange}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="Selecione" />
                        </SelectTrigger>
                        <SelectContent>
                          {(contasQuery.data ?? []).map((conta) => (
                            <SelectItem key={conta.id} value={conta.id}>
                              {conta.nome}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                  {errors.contaId ? (
                    <p className="text-xs text-destructive">
                      {errors.contaId.message}
                    </p>
                  ) : null}
                </div>
                {contasQuery.data?.length === 0 ? (
                  <p className="text-xs text-muted-foreground">
                    Crie uma conta primeiro na tela de contas para registrar
                    transacoes.
                  </p>
                ) : null}
                <Button className="w-full" size="lg" disabled={isSubmitting}>
                  {isSubmitting ? "Salvando..." : "Salvar transacao"}
                </Button>
              </form>
            </SheetContent>
          </Sheet>
        }
      />

      <Card>
        <CardHeader>
          <CardTitle>Busca e listagem</CardTitle>
          <CardDescription>
            Filtro rapido por descricao, categoria ou tag.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="relative mb-4 max-w-md">
            <IconSearch className="pointer-events-none absolute top-1/2 left-2 size-4 -translate-y-1/2 text-muted-foreground" />
            <Input
              className="pl-8"
              placeholder="Buscar transacao"
              value={busca}
              onChange={(event) => setBusca(event.target.value)}
            />
          </div>
          {transacoesQuery.isLoading ? (
            <p className="mb-4 text-sm text-muted-foreground">
              Carregando transacoes...
            </p>
          ) : null}
          {transacoesQuery.isError ? (
            <p className="mb-4 text-sm text-destructive">
              Nao foi possivel carregar as transacoes do backend.
            </p>
          ) : null}
          <div className="space-y-3">
            {transacoesFiltradas.map((item) => (
              <div
                key={item.id}
                className="grid gap-3 rounded-md border border-border/70 px-4 py-3 md:grid-cols-[1.4fr_0.8fr_0.7fr_0.6fr]"
              >
                <div>
                  <p className="text-sm font-medium">{item.descricao}</p>
                  <p className="text-xs text-muted-foreground">
                    {item.categoria} • {item.subcategoria}
                  </p>
                </div>
                <div className="text-sm text-muted-foreground">{item.conta}</div>
                <div className="flex items-center gap-2">
                  <Badge variant="outline">{item.tag}</Badge>
                  <span className="text-xs text-muted-foreground">
                    {formatarData(item.data)}
                  </span>
                </div>
                <div className="text-right text-sm font-semibold">
                  {item.tipo === "receita" ? "+" : "-"}
                  {formatarMoeda(item.valor)}
                </div>
              </div>
            ))}
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
