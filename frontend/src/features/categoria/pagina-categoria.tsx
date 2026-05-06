import * as React from "react"
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import {
  IconArrowsExchange,
  IconCar,
  IconChevronDown,
  IconChevronRight,
  IconCoin,
  IconDeviceLaptop,
  IconDotsVertical,
  IconEdit,
  IconEye,
  IconEyeOff,
  IconFolder,
  IconFolders,
  IconHome,
  IconPlus,
  IconSearch,
  IconShoppingCart,
  IconSparkles,
  IconTag,
  IconTrash,
  IconTrendingUp,
  IconWand,
  IconWallet,
  IconX,
} from "@tabler/icons-react"

import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Card, CardContent } from "@/components/ui/card"
import { Collapsible, CollapsibleContent, CollapsibleTrigger } from "@/components/ui/collapsible"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { Input } from "@/components/ui/input"
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet"
import { CabecalhoPagina } from "@/shared/components/cabecalho-pagina"
import { extrairMensagemErroApi } from "@/shared/lib/api-error"
import {
  atualizarCategoriaApi,
  atualizarVisibilidadeGrupoCategoriaApi,
  criarCategoriaApi,
  excluirCategoriaApi,
  excluirGrupoCategoriaApi,
  listarCategoriasApi,
  renomearGrupoCategoriaApi,
} from "@/features/transacoes/api/transacoes-api"
import type { CategoriaApi } from "@/features/transacoes/api/transacoes-api"

type FiltroTipo = CategoriaApi["tipo"]
type ModoVisualizacao = "GRUPOS" | "CATEGORIAS"
type TipoDespesa = Exclude<CategoriaApi["tipoDespesa"], null>

type GrupoCategoria = {
  id: string
  titulo: string
  descricao: string
  destaque: string
  brilho: string
  emoji: string
  categorias: CategoriaApi[]
  oculto: boolean
}

type FormularioCategoria = {
  nome: string
  cor: string
  icone: string
  tipo: FiltroTipo
  grupo: string
  ocultarRelatorios: boolean
  tipoDespesa: TipoDespesa
}

type GrupoEditando = {
  grupoAtual: string
  grupoNovo: string
  ocultarRelatorios: boolean
}

const formularioPadrao: FormularioCategoria = {
  nome: "",
  cor: "#14b8a6",
  icone: "🏷️",
  tipo: "DESPESA",
  grupo: "Outros grupos",
  ocultarRelatorios: false,
  tipoDespesa: "VARIAVEL",
}

const aparenciasGrupo = [
  {
    palavras: ["aliment", "mercado", "restaurante", "bebida", "ifood", "lanche", "comida"],
    titulo: "Alimentos e bebidas",
    descricao: "Compras, refeicoes e consumo recorrente.",
    destaque: "from-amber-100/90 via-orange-50 to-white",
    brilho: "bg-amber-500/12 text-amber-700",
    emoji: "🍽️",
  },
  {
    palavras: ["moradia", "casa", "aluguel", "energia", "agua", "internet", "telecom"],
    titulo: "Casa e estrutura",
    descricao: "Moradia, contas fixas e servicos essenciais.",
    destaque: "from-sky-100/90 via-cyan-50 to-white",
    brilho: "bg-sky-500/12 text-sky-700",
    emoji: "🏠",
  },
  {
    palavras: ["transporte", "uber", "mobilidade", "viagem", "gasolina", "combustivel"],
    titulo: "Mobilidade e viagens",
    descricao: "Deslocamentos, corridas, passagens e logistica.",
    destaque: "from-blue-100/90 via-indigo-50 to-white",
    brilho: "bg-blue-500/12 text-blue-700",
    emoji: "🚗",
  },
  {
    palavras: ["emprest", "financi", "juros", "cartao", "imposto", "seguro", "obrig"],
    titulo: "Financeiro e obrigacoes",
    descricao: "Compromissos financeiros, credito e encargos.",
    destaque: "from-slate-200/90 via-slate-100 to-white",
    brilho: "bg-slate-500/12 text-slate-700",
    emoji: "🏦",
  },
  {
    palavras: ["saude", "farmacia", "medico", "academia", "terapia"],
    titulo: "Saude e bem-estar",
    descricao: "Cuidados pessoais e saude preventiva.",
    destaque: "from-emerald-100/90 via-teal-50 to-white",
    brilho: "bg-emerald-500/12 text-emerald-700",
    emoji: "💊",
  },
  {
    palavras: ["invest", "aporte", "fii", "acao", "cripto", "tesouro"],
    titulo: "Investimentos",
    descricao: "Patrimonio, reservas e alocacao de capital.",
    destaque: "from-violet-100/90 via-fuchsia-50 to-white",
    brilho: "bg-violet-500/12 text-violet-700",
    emoji: "📈",
  },
]

const mapaIconesCategoria = {
  tag: IconTag,
  "shopping-cart": IconShoppingCart,
  cart: IconShoppingCart,
  sparkles: IconSparkles,
  wallet: IconWallet,
  car: IconCar,
  home: IconHome,
  house: IconHome,
  laptop: IconDeviceLaptop,
  internet: IconDeviceLaptop,
} as const

const opcoesIconeCategoria = [
  { valor: "tag", rotulo: "Tag", icone: IconTag },
  { valor: "shopping-cart", rotulo: "Compras", icone: IconShoppingCart },
  { valor: "wallet", rotulo: "Carteira", icone: IconWallet },
  { valor: "car", rotulo: "Transporte", icone: IconCar },
  { valor: "home", rotulo: "Casa", icone: IconHome },
  { valor: "laptop", rotulo: "Digital", icone: IconDeviceLaptop },
  { valor: "coin", rotulo: "Dinheiro", icone: IconCoin },
  { valor: "sparkles", rotulo: "Lifestyle", icone: IconSparkles },
] as const

const opcoesEmojiCategoria = [
  { valor: "🏷️", rotulo: "Tag" },
  { valor: "🛒", rotulo: "Compras" },
  { valor: "🍔", rotulo: "Comida" },
  { valor: "☕", rotulo: "Cafe" },
  { valor: "🏠", rotulo: "Casa" },
  { valor: "🚗", rotulo: "Carro" },
  { valor: "🚌", rotulo: "Transporte" },
  { valor: "💳", rotulo: "Cartao" },
  { valor: "💸", rotulo: "Gastos" },
  { valor: "💰", rotulo: "Receita" },
  { valor: "📱", rotulo: "Celular" },
  { valor: "💻", rotulo: "Digital" },
  { valor: "🎮", rotulo: "Lazer" },
  { valor: "🎬", rotulo: "Streaming" },
  { valor: "💊", rotulo: "Saude" },
  { valor: "🏋️", rotulo: "Academia" },
  { valor: "✈️", rotulo: "Viagem" },
  { valor: "📈", rotulo: "Investimento" },
] as const

function normalizarTexto(valor: string) {
  return valor
    .normalize("NFD")
    .replaceAll(/[\u0300-\u036f]/g, "")
    .toLowerCase()
}

function obterAparenciaGrupo(grupo: string) {
  const grupoNormalizado = normalizarTexto(grupo)

  return (
    aparenciasGrupo.find((item) =>
      item.palavras.some((palavra) => grupoNormalizado.includes(normalizarTexto(palavra)))
    ) ?? {
      titulo: grupo,
      descricao: "Colecao personalizada de categorias do seu fluxo.",
      destaque: "from-zinc-100/90 via-white to-white",
      brilho: "bg-zinc-500/12 text-zinc-700",
      emoji: "🧩",
    }
  )
}

function corComFallback(cor?: string) {
  return cor && cor.trim().length > 0 ? cor : "#94a3b8"
}

function ehEmojiOuCaractereVisual(valor: string) {
  return !/^[a-z0-9-_\s]+$/i.test(valor.trim())
}

function renderizarIconeCategoria(icone?: string, className = "size-5") {
  const valor = icone?.trim()

  if (!valor) {
    return <IconTag className={className} />
  }

  if (ehEmojiOuCaractereVisual(valor)) {
    return <span className="leading-none">{valor}</span>
  }

  const Icone = mapaIconesCategoria[valor.toLowerCase() as keyof typeof mapaIconesCategoria]
  return Icone ? <Icone className={className} /> : <IconTag className={className} />
}

function agruparCategorias(categorias: CategoriaApi[]) {
  const mapa = new Map<string, GrupoCategoria>()

  categorias.forEach((categoria) => {
    const base = obterAparenciaGrupo(categoria.grupo)
    const existente = mapa.get(categoria.grupo)

    if (existente) {
      existente.categorias.push(categoria)
      existente.oculto = existente.oculto && categoria.ocultarRelatorios
      return
    }

    mapa.set(categoria.grupo, {
      id: categoria.grupo,
      titulo: categoria.grupo || base.titulo,
      descricao: base.descricao,
      destaque: base.destaque,
      brilho: base.brilho,
      emoji: base.emoji,
      categorias: [categoria],
      oculto: categoria.ocultarRelatorios,
    })
  })

  return Array.from(mapa.values()).sort(
    (a, b) => b.categorias.length - a.categorias.length || a.titulo.localeCompare(b.titulo)
  )
}

function mapearCategoriaParaFormulario(categoria: CategoriaApi): FormularioCategoria {
  return {
    nome: categoria.nome,
    cor: categoria.cor,
    icone: categoria.icone,
    tipo: categoria.tipo,
    grupo: categoria.grupo,
    ocultarRelatorios: categoria.ocultarRelatorios,
    tipoDespesa: categoria.tipoDespesa ?? "VARIAVEL",
  }
}

function metricaTipo(rotulo: string, valor: number, destaque: string, icone: React.ReactNode) {
  return { rotulo, valor, destaque, icone }
}

function classesBotaoTipo(ativo: boolean) {
  return ativo
    ? "border-primary/50 bg-primary/8 text-primary shadow-sm"
    : "border-border/70 bg-background text-foreground/88 hover:border-primary/30 hover:bg-muted/20"
}

export function PaginaCategoria() {
  const queryClient = useQueryClient()
  const [busca, setBusca] = React.useState("")
  const [filtroTipo, setFiltroTipo] = React.useState<FiltroTipo>("DESPESA")
  const [modoVisualizacao, setModoVisualizacao] = React.useState<ModoVisualizacao>("GRUPOS")
  const [sheetCriacaoAberto, setSheetCriacaoAberto] = React.useState(false)
  const [sheetEdicaoAberto, setSheetEdicaoAberto] = React.useState(false)
  const [sheetGrupoAberto, setSheetGrupoAberto] = React.useState(false)
  const [formularioCategoria, setFormularioCategoria] =
    React.useState<FormularioCategoria>(formularioPadrao)
  const [categoriaEditando, setCategoriaEditando] = React.useState<CategoriaApi | null>(null)
  const [grupoEditando, setGrupoEditando] = React.useState<GrupoEditando | null>(null)
  const [mensagemErro, setMensagemErro] = React.useState<string | null>(null)

  const categoriasQuery = useQuery({
    queryKey: ["categorias", "pagina"],
    queryFn: listarCategoriasApi,
  })

  const invalidarCategorias = React.useCallback(async () => {
    await queryClient.invalidateQueries({ queryKey: ["categorias"] })
  }, [queryClient])

  const criarCategoriaMutation = useMutation({
    mutationFn: criarCategoriaApi,
    onSuccess: async () => {
      await invalidarCategorias()
      setFormularioCategoria(formularioPadrao)
      setSheetCriacaoAberto(false)
      setMensagemErro(null)
    },
    onError: (erro) => {
      setMensagemErro(extrairMensagemErroApi(erro, "Nao foi possivel criar a categoria."))
    },
  })

  const atualizarCategoriaMutation = useMutation({
    mutationFn: ({
      categoriaId,
      payload,
    }: {
      categoriaId: string
      payload: FormularioCategoria
    }) =>
      atualizarCategoriaApi(categoriaId, {
        ...payload,
        tipoDespesa: payload.tipo === "DESPESA" ? payload.tipoDespesa : undefined,
      }),
    onSuccess: async () => {
      await invalidarCategorias()
      setCategoriaEditando(null)
      setSheetEdicaoAberto(false)
      setMensagemErro(null)
    },
    onError: (erro) => {
      setMensagemErro(extrairMensagemErroApi(erro, "Nao foi possivel atualizar a categoria."))
    },
  })

  const excluirCategoriaMutation = useMutation({
    mutationFn: excluirCategoriaApi,
    onSuccess: async () => {
      await invalidarCategorias()
      setCategoriaEditando(null)
      setSheetEdicaoAberto(false)
      setMensagemErro(null)
    },
    onError: (erro) => {
      setMensagemErro(extrairMensagemErroApi(erro, "Nao foi possivel excluir a categoria."))
    },
  })

  const renomearGrupoMutation = useMutation({
    mutationFn: ({ grupoAtual, grupoNovo }: { grupoAtual: string; grupoNovo: string }) =>
      renomearGrupoCategoriaApi(grupoAtual, grupoNovo),
    onSuccess: async () => {
      await invalidarCategorias()
      setGrupoEditando(null)
      setSheetGrupoAberto(false)
      setMensagemErro(null)
    },
    onError: (erro) => {
      setMensagemErro(extrairMensagemErroApi(erro, "Nao foi possivel atualizar o grupo."))
    },
  })

  const atualizarVisibilidadeGrupoMutation = useMutation({
    mutationFn: ({
      grupoAtual,
      ocultarRelatorios,
    }: {
      grupoAtual: string
      ocultarRelatorios: boolean
    }) => atualizarVisibilidadeGrupoCategoriaApi(grupoAtual, ocultarRelatorios),
    onSuccess: async () => {
      await invalidarCategorias()
      setMensagemErro(null)
    },
    onError: (erro) => {
      setMensagemErro(
        extrairMensagemErroApi(erro, "Nao foi possivel alterar a visibilidade do grupo.")
      )
    },
  })

  const excluirGrupoMutation = useMutation({
    mutationFn: excluirGrupoCategoriaApi,
    onSuccess: async () => {
      await invalidarCategorias()
      setGrupoEditando(null)
      setSheetGrupoAberto(false)
      setMensagemErro(null)
    },
    onError: (erro) => {
      setMensagemErro(extrairMensagemErroApi(erro, "Nao foi possivel excluir o grupo."))
    },
  })

  const categorias = categoriasQuery.data ?? []
  const categoriasFiltradas = categorias
    .filter((categoria) => categoria.tipo === filtroTipo)
    .filter((categoria) => {
      const alvo = normalizarTexto(`${categoria.nome} ${categoria.icone} ${categoria.grupo}`)
      return alvo.includes(normalizarTexto(busca))
    })
    .sort((a, b) => a.nome.localeCompare(b.nome))

  const grupos = agruparCategorias(categoriasFiltradas)
  const totalPersonalizadas = categorias.filter((categoria) => categoria.cor !== "#14b8a6").length
  const totaisPorTipo = {
    DESPESA: categorias.filter((categoria) => categoria.tipo === "DESPESA").length,
    RECEITA: categorias.filter((categoria) => categoria.tipo === "RECEITA").length,
    TRANSFERENCIA: categorias.filter((categoria) => categoria.tipo === "TRANSFERENCIA").length,
    INVESTIMENTO: categorias.filter((categoria) => categoria.tipo === "INVESTIMENTO").length,
  }

  const metricas = [
    metricaTipo(
      "Categorias",
      categorias.length,
      "from-zinc-100 via-zinc-50 to-white",
      <IconTag className="size-5" />
    ),
    metricaTipo(
      "Grupos",
      agruparCategorias(categorias).length,
      "from-blue-100 via-sky-50 to-white",
      <IconFolders className="size-5" />
    ),
    metricaTipo(
      "Personalizadas",
      totalPersonalizadas,
      "from-amber-100 via-orange-50 to-white",
      <IconSparkles className="size-5" />
    ),
  ]

  const abrirCriacao = () => {
    setMensagemErro(null)
    setFormularioCategoria({
      ...formularioPadrao,
      tipo: filtroTipo,
      grupo: grupos[0]?.titulo ?? "Outros grupos",
    })
    setSheetCriacaoAberto(true)
  }

  const abrirEdicao = (categoria: CategoriaApi) => {
    setMensagemErro(null)
    setCategoriaEditando(categoria)
    setFormularioCategoria(mapearCategoriaParaFormulario(categoria))
    setSheetEdicaoAberto(true)
  }

  const abrirEdicaoGrupo = (grupo: GrupoCategoria) => {
    setMensagemErro(null)
    setGrupoEditando({
      grupoAtual: grupo.titulo,
      grupoNovo: grupo.titulo,
      ocultarRelatorios: grupo.oculto,
    })
    setSheetGrupoAberto(true)
  }

  const salvarNovaCategoria = async () => {
    if (!formularioCategoria.nome.trim()) {
      return
    }

    await criarCategoriaMutation.mutateAsync({
      ...formularioCategoria,
      tipoDespesa:
        formularioCategoria.tipo === "DESPESA" ? formularioCategoria.tipoDespesa : undefined,
    })
  }

  const salvarEdicaoCategoria = async () => {
    if (!categoriaEditando || !formularioCategoria.nome.trim()) {
      return
    }

    await atualizarCategoriaMutation.mutateAsync({
      categoriaId: categoriaEditando.id,
      payload: formularioCategoria,
    })
  }

  const salvarGrupoEditado = async () => {
    if (!grupoEditando || !grupoEditando.grupoNovo.trim()) {
      return
    }

    await renomearGrupoMutation.mutateAsync({
      grupoAtual: grupoEditando.grupoAtual,
      grupoNovo: grupoEditando.grupoNovo.trim(),
    })
  }

  const renderEditorCategoria = () => (
    <div className="flex-1 space-y-6 overflow-y-auto px-6 pb-6">
      <section className="rounded-[2rem] border border-border/70 bg-linear-to-br from-background via-background to-muted/25 p-5 shadow-sm">
        <div className="flex flex-col gap-5 sm:flex-row sm:items-start">
          <div
            className="flex size-28 shrink-0 items-center justify-center rounded-[2rem] border border-white/80 text-5xl shadow-inner"
            style={{
              background: `linear-gradient(135deg, ${corComFallback(formularioCategoria.cor)}20, #ffffff)`,
            }}
          >
            {renderizarIconeCategoria(formularioCategoria.icone, "size-12")}
          </div>
          <div className="min-w-0 flex-1 space-y-4">
            <Input
              className="h-auto rounded-none border-0 border-b border-border/70 px-0 pb-3 text-2xl font-semibold shadow-none focus-visible:ring-0"
              placeholder="Nome da categoria"
              value={formularioCategoria.nome}
              onChange={(event) =>
                setFormularioCategoria((atual) => ({ ...atual, nome: event.target.value }))
              }
            />
            <div className="grid gap-3">
              <div className="space-y-1.5">
                <p className="text-[11px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
                  Grupo
                </p>
                <Input
                  className="h-11 rounded-2xl border-border/70 bg-background/80"
                  placeholder="Grupo"
                  value={formularioCategoria.grupo}
                  onChange={(event) =>
                    setFormularioCategoria((atual) => ({ ...atual, grupo: event.target.value }))
                  }
                />
              </div>
              <div className="space-y-1.5">
                <p className="text-[11px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
                  Icone / emoji
                </p>
                <div className="flex gap-2">
                  <DropdownMenu>
                    <DropdownMenuTrigger asChild>
                      <Button
                        className="h-11 rounded-2xl border-border/70 px-4"
                        type="button"
                        variant="outline"
                      >
                        <span className="text-base leading-none">
                          {ehEmojiOuCaractereVisual(formularioCategoria.icone)
                            ? formularioCategoria.icone
                            : "😊"}
                        </span>
                      </Button>
                    </DropdownMenuTrigger>
                    <DropdownMenuContent align="end" className="w-[20rem] rounded-2xl p-3">
                      <div className="space-y-3">
                        <div className="space-y-1">
                          <p className="text-xs font-semibold text-foreground">Selecionar emoji</p>
                          <p className="text-xs text-muted-foreground">
                            Escolha um emoji rapido para a categoria.
                          </p>
                        </div>
                        <div className="grid grid-cols-6 gap-2">
                          {opcoesEmojiCategoria.map((emoji) => (
                            <button
                              key={emoji.valor}
                              className={`flex h-11 items-center justify-center rounded-xl border text-lg transition ${
                                formularioCategoria.icone === emoji.valor
                                  ? "border-primary/45 bg-primary/7 shadow-sm"
                                  : "border-border/70 bg-background hover:border-primary/25 hover:bg-muted/30"
                              }`}
                              type="button"
                              onClick={() =>
                                setFormularioCategoria((atual) => ({
                                  ...atual,
                                  icone: emoji.valor,
                                }))
                              }
                            >
                              <span aria-label={emoji.rotulo}>{emoji.valor}</span>
                            </button>
                          ))}
                        </div>
                      </div>
                    </DropdownMenuContent>
                  </DropdownMenu>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section className="space-y-3">
        <p className="text-[11px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
          Tipo
        </p>
        <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
          {(["DESPESA", "RECEITA", "TRANSFERENCIA", "INVESTIMENTO"] as const).map((tipo) => (
            <button
              key={tipo}
              className={`flex min-h-[4.75rem] items-center justify-center rounded-[1.4rem] border px-5 py-3.5 text-center text-sm font-medium leading-tight transition ${
                classesBotaoTipo(formularioCategoria.tipo === tipo)
              }`}
              type="button"
              onClick={() =>
                setFormularioCategoria((atual) => ({
                  ...atual,
                  tipo,
                  tipoDespesa: tipo === "DESPESA" ? atual.tipoDespesa : "VARIAVEL",
                }))
              }
            >
              {tipo === "DESPESA"
                ? "Despesa"
                : tipo === "RECEITA"
                  ? "Receita"
                  : tipo === "TRANSFERENCIA"
                    ? "Transferencia"
                    : "Investimento"}
            </button>
          ))}
        </div>
      </section>

      {formularioCategoria.tipo === "DESPESA" ? (
        <section className="space-y-3">
          <p className="text-[11px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
            Tipo de despesa
          </p>
          <div className="grid grid-cols-2 gap-3">
            {(["FIXA", "VARIAVEL"] as const).map((tipoDespesa) => (
              <button
                key={tipoDespesa}
                className={`rounded-[1.6rem] border px-5 py-5 text-left transition ${
                  formularioCategoria.tipoDespesa === tipoDespesa
                    ? "border-primary/50 bg-primary/6 shadow-sm"
                    : "border-border/70 bg-background hover:border-primary/30 hover:bg-muted/20"
                }`}
                type="button"
                onClick={() =>
                  setFormularioCategoria((atual) => ({ ...atual, tipoDespesa }))
                }
              >
                <p className="text-[2rem] font-semibold tracking-tight">
                  {tipoDespesa === "FIXA" ? "Fixa" : "Variavel"}
                </p>
                <p className="mt-1.5 text-sm leading-relaxed text-muted-foreground">
                  {tipoDespesa === "FIXA" ? "Valor recorrente" : "Valor muda"}
                </p>
              </button>
            ))}
          </div>
        </section>
      ) : null}

      <section className="space-y-3">
        <p className="text-[11px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
          Aparencia
        </p>
        <div className="rounded-[1.75rem] border border-border/70 bg-muted/15 p-3">
          <div className="flex items-center gap-3 rounded-2xl bg-background px-3 py-3">
            <input
              aria-label="Selecionar cor"
              className="size-11 cursor-pointer rounded-2xl border border-border bg-transparent"
              type="color"
              value={formularioCategoria.cor}
              onChange={(event) =>
                setFormularioCategoria((atual) => ({ ...atual, cor: event.target.value }))
              }
            />
            <div
              className="size-11 rounded-2xl border border-border/70 shadow-inner"
              style={{ backgroundColor: corComFallback(formularioCategoria.cor) }}
            />
            <Input
              className="h-11 rounded-2xl border-border/70"
              value={formularioCategoria.cor}
              onChange={(event) =>
                setFormularioCategoria((atual) => ({ ...atual, cor: event.target.value }))
              }
            />
          </div>
        </div>
      </section>

      <section className="rounded-[1.75rem] border border-border/70 bg-muted/15 p-4">
        <div className="flex items-start justify-between gap-4 rounded-2xl bg-background px-4 py-4">
          <div className="space-y-1">
            <p className="text-sm font-semibold">Ocultar dos relatorios</p>
            <p className="max-w-xs text-sm leading-relaxed text-muted-foreground">
              Mantem a categoria no sistema, mas tira dos resumos principais.
            </p>
          </div>
          <Button
            className="rounded-full px-4"
            size="sm"
            variant={formularioCategoria.ocultarRelatorios ? "default" : "outline"}
            onClick={() =>
              setFormularioCategoria((atual) => ({
                ...atual,
                ocultarRelatorios: !atual.ocultarRelatorios,
              }))
            }
          >
            {formularioCategoria.ocultarRelatorios ? "Oculta" : "Visivel"}
          </Button>
        </div>
      </section>
    </div>
  )

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <CabecalhoPagina
        titulo="Categorias"
        descricao="Organize suas transacoes com grupos, visibilidade e comportamento financeiro."
        acoes={
          <Button className="rounded-xl" onClick={abrirCriacao}>
            <IconPlus />
            Criar
          </Button>
        }
      />

      <Sheet open={sheetCriacaoAberto} onOpenChange={setSheetCriacaoAberto}>
        <SheetContent className="overflow-y-auto p-0 sm:max-w-[34rem]">
          <SheetHeader className="border-b border-border/60 px-6 py-6">
            <SheetTitle>Nova categoria</SheetTitle>
            <SheetDescription>
              Defina o grupo, o tipo e os dados visuais da categoria.
            </SheetDescription>
          </SheetHeader>
          {renderEditorCategoria()}
          <SheetFooter className="border-t border-border/60 bg-background/95 px-6 py-5 backdrop-blur-sm">
            <div className="flex w-full items-center justify-between gap-3">
            <Button
              variant="ghost"
              onClick={() => {
                setSheetCriacaoAberto(false)
                setMensagemErro(null)
              }}
            >
              Cancelar
            </Button>
            <Button
              className="rounded-2xl px-8"
              disabled={criarCategoriaMutation.isPending}
              onClick={() => void salvarNovaCategoria()}
            >
              {criarCategoriaMutation.isPending ? "Salvando..." : "Salvar"}
            </Button>
            </div>
          </SheetFooter>
        </SheetContent>
      </Sheet>

      <Sheet open={sheetEdicaoAberto} onOpenChange={setSheetEdicaoAberto}>
        <SheetContent className="overflow-y-auto p-0 sm:max-w-[34rem]">
          <SheetHeader className="border-b border-border/60 px-6 py-6">
            <SheetTitle>Editar categoria</SheetTitle>
            <SheetDescription>Atualize os detalhes da categoria.</SheetDescription>
          </SheetHeader>
          {renderEditorCategoria()}
          <SheetFooter className="border-t border-border/60 bg-background/95 px-6 py-5 backdrop-blur-sm">
            <div className="flex w-full items-center justify-between gap-3">
            <Button
              variant="ghost"
              onClick={() => {
                setSheetEdicaoAberto(false)
                setCategoriaEditando(null)
                setMensagemErro(null)
              }}
            >
              Cancelar
            </Button>
            <div className="flex items-center gap-2">
              {categoriaEditando ? (
                <Button
                  variant="outline"
                  onClick={() => void excluirCategoriaMutation.mutateAsync(categoriaEditando.id)}
                >
                  Excluir
                </Button>
              ) : null}
              <Button
                className="rounded-2xl px-8"
                disabled={atualizarCategoriaMutation.isPending}
                onClick={() => void salvarEdicaoCategoria()}
              >
                {atualizarCategoriaMutation.isPending ? "Salvando..." : "Salvar"}
              </Button>
            </div>
            </div>
          </SheetFooter>
        </SheetContent>
      </Sheet>

      <Sheet open={sheetGrupoAberto} onOpenChange={setSheetGrupoAberto}>
        <SheetContent className="overflow-y-auto p-0 sm:max-w-[32rem]">
          <SheetHeader className="border-b border-border/60 px-6 py-6">
            <SheetTitle>Editar grupo</SheetTitle>
            <SheetDescription>Ajuste o nome e a visibilidade do grupo.</SheetDescription>
          </SheetHeader>
          <div className="flex-1 space-y-6 px-6 py-6">
            <div className="rounded-[1.75rem] border border-border/70 bg-muted/15 p-4">
            <div className="space-y-2 rounded-2xl bg-background p-4">
              <label className="text-[11px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
                Nome do grupo
              </label>
              <Input
                className="h-11 rounded-2xl border-border/70"
                placeholder="Ex.: Emprestimos e financiamento"
                value={grupoEditando?.grupoNovo ?? ""}
                onChange={(event) =>
                  setGrupoEditando((atual) =>
                    atual
                      ? {
                          ...atual,
                          grupoNovo: event.target.value,
                        }
                      : atual
                  )
                }
              />
            </div>
            </div>

            <div className="rounded-[1.75rem] border border-border/70 bg-muted/15 p-4">
              <div className="flex items-start justify-between gap-4 rounded-2xl bg-background px-4 py-4">
              <div className="space-y-1">
                <p className="text-sm font-semibold">Ocultar dos relatorios</p>
                <p className="max-w-xs text-sm leading-relaxed text-muted-foreground">
                  Aplica a visibilidade em todas as categorias do grupo.
                </p>
              </div>
              <Button
                className="rounded-full px-4"
                size="sm"
                variant={grupoEditando?.ocultarRelatorios ? "default" : "outline"}
                onClick={() =>
                  setGrupoEditando((atual) =>
                    atual
                      ? {
                          ...atual,
                          ocultarRelatorios: !atual.ocultarRelatorios,
                        }
                      : atual
                  )
                }
              >
                {grupoEditando?.ocultarRelatorios ? "Oculto" : "Visivel"}
              </Button>
            </div>
            </div>
          </div>
          <SheetFooter className="border-t border-border/60 bg-background/95 px-6 py-5 backdrop-blur-sm">
            <div className="flex w-full items-center justify-between gap-3">
            <Button
              variant="ghost"
              onClick={() => {
                setSheetGrupoAberto(false)
                setGrupoEditando(null)
                setMensagemErro(null)
              }}
            >
              Cancelar
            </Button>
            <div className="flex items-center gap-2">
              {grupoEditando ? (
                <Button
                  variant="outline"
                  onClick={() =>
                    void excluirGrupoMutation.mutateAsync(grupoEditando.grupoAtual)
                  }
                >
                  Excluir grupo
                </Button>
              ) : null}
              <Button
                className="rounded-2xl px-8"
                disabled={renomearGrupoMutation.isPending}
                onClick={() => void salvarGrupoEditado()}
              >
                {renomearGrupoMutation.isPending ? "Salvando..." : "Salvar"}
              </Button>
            </div>
            </div>
          </SheetFooter>
        </SheetContent>
      </Sheet>

      {mensagemErro ? (
        <Card className="rounded-2xl border-destructive/25">
          <CardContent className="flex items-center justify-between gap-3 p-4 text-sm text-destructive">
            <span>{mensagemErro}</span>
            <button onClick={() => setMensagemErro(null)} type="button">
              <IconX className="size-4" />
            </button>
          </CardContent>
        </Card>
      ) : null}

      <section className="grid gap-4 md:grid-cols-3">
        {metricas.map((metrica) => (
          <Card
            key={metrica.rotulo}
            className={`overflow-hidden rounded-2xl border-border/60 bg-linear-to-br ${metrica.destaque} shadow-none`}
          >
            <CardContent className="flex items-start justify-between p-5">
              <div>
                <p className="mb-2 text-xs font-medium uppercase tracking-[0.14em] text-muted-foreground">
                  {metrica.rotulo}
                </p>
                <p className="text-4xl font-semibold tracking-tight">{metrica.valor}</p>
              </div>
              <div className="rounded-2xl bg-white/75 p-3 text-muted-foreground shadow-sm">
                {metrica.icone}
              </div>
            </CardContent>
          </Card>
        ))}
      </section>

      <Card className="rounded-2xl border-violet-200/70 bg-linear-to-r from-violet-50 via-fuchsia-50 to-white shadow-none">
        <CardContent className="flex items-center justify-between gap-4 p-5">
          <div className="flex items-center gap-4">
            <div className="rounded-2xl bg-violet-500/10 p-3 text-violet-700">
              <IconWand className="size-5" />
            </div>
            <div>
              <p className="text-sm font-semibold">Regras de categorizacao</p>
              <p className="text-sm text-muted-foreground">
                Estruture grupos e use campos padrao para organizar o financeiro.
              </p>
            </div>
          </div>
          <IconChevronRight className="size-4 text-muted-foreground" />
        </CardContent>
      </Card>

      <div className="relative">
        <IconSearch className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          className="h-12 rounded-2xl border-border/70 bg-white pl-10"
          placeholder="Buscar categorias..."
          value={busca}
          onChange={(event) => setBusca(event.target.value)}
        />
      </div>

      <div className="grid gap-3 lg:grid-cols-[1.2fr_0.9fr]">
        <div className="grid grid-cols-2 gap-2 rounded-2xl border border-border/70 bg-card p-1.5 md:grid-cols-4">
          {[
            {
              id: "DESPESA" as const,
              label: "Despesas",
              icone: <IconTag className="size-4" />,
              total: totaisPorTipo.DESPESA,
            },
            {
              id: "RECEITA" as const,
              label: "Receitas",
              icone: <IconTrendingUp className="size-4" />,
              total: totaisPorTipo.RECEITA,
            },
            {
              id: "TRANSFERENCIA" as const,
              label: "Transf.",
              icone: <IconArrowsExchange className="size-4" />,
              total: totaisPorTipo.TRANSFERENCIA,
            },
            {
              id: "INVESTIMENTO" as const,
              label: "Invest.",
              icone: <IconCoin className="size-4" />,
              total: totaisPorTipo.INVESTIMENTO,
            },
          ].map((filtro) => (
            <button
              key={filtro.id}
              className={`flex items-center justify-between rounded-xl px-3 py-2 text-sm transition ${
                filtroTipo === filtro.id
                  ? "bg-foreground text-background shadow-sm"
                  : "text-muted-foreground hover:bg-muted/70 hover:text-foreground"
              }`}
              type="button"
              onClick={() => setFiltroTipo(filtro.id)}
            >
              <span className="flex items-center gap-2">
                {filtro.icone}
                {filtro.label}
              </span>
              <span className="text-xs opacity-80">{filtro.total}</span>
            </button>
          ))}
        </div>

        <div className="grid grid-cols-2 gap-2 rounded-2xl border border-border/70 bg-card p-1.5">
          {[
            { id: "GRUPOS" as const, label: "Grupos", total: grupos.length },
            { id: "CATEGORIAS" as const, label: "Categorias", total: categoriasFiltradas.length },
          ].map((modo) => (
            <button
              key={modo.id}
              className={`rounded-xl px-3 py-2 text-sm transition ${
                modoVisualizacao === modo.id
                  ? "bg-muted text-foreground shadow-sm"
                  : "text-muted-foreground hover:bg-muted/60 hover:text-foreground"
              }`}
              type="button"
              onClick={() => setModoVisualizacao(modo.id)}
            >
              {modo.label}
              <span className="ml-2 text-xs opacity-75">{modo.total}</span>
            </button>
          ))}
        </div>
      </div>

      {categoriasQuery.isLoading ? (
        <Card className="rounded-2xl">
          <CardContent className="p-6 text-sm text-muted-foreground">
            Carregando categorias...
          </CardContent>
        </Card>
      ) : null}

      {categoriasQuery.isError ? (
        <Card className="rounded-2xl border-destructive/30">
          <CardContent className="p-6 text-sm text-destructive">
            Nao foi possivel carregar as categorias do backend.
          </CardContent>
        </Card>
      ) : null}

      {!categoriasQuery.isLoading &&
      !categoriasQuery.isError &&
      categoriasFiltradas.length === 0 ? (
        <Card className="rounded-2xl border-dashed border-border/70">
          <CardContent className="flex flex-col items-center gap-3 p-10 text-center">
            <div className="rounded-2xl bg-muted p-3 text-muted-foreground">
              <IconFolder className="size-6" />
            </div>
            <div>
              <p className="font-medium">Nenhuma categoria encontrada</p>
              <p className="text-sm text-muted-foreground">
                Ajuste a busca, troque o tipo ou crie uma nova categoria.
              </p>
            </div>
          </CardContent>
        </Card>
      ) : null}

      {!categoriasQuery.isLoading &&
      !categoriasQuery.isError &&
      categoriasFiltradas.length > 0 ? (
        modoVisualizacao === "GRUPOS" ? (
          <div className="space-y-3">
            {grupos.map((grupo, indice) => (
              <Collapsible
                key={grupo.id}
                className="rounded-2xl border border-border/70 bg-card shadow-none"
                defaultOpen={indice < 4}
              >
                <div className="flex items-center justify-between gap-4 px-4 py-4">
                  <CollapsibleTrigger asChild>
                    <button className="flex min-w-0 flex-1 items-center gap-4 text-left">
                      <div
                        className={`flex size-12 shrink-0 items-center justify-center rounded-2xl bg-linear-to-br ${grupo.destaque} text-xl shadow-inner`}
                      >
                        {grupo.emoji}
                      </div>
                      <div className="min-w-0">
                        <div className="flex items-center gap-2">
                          <p className="truncate text-sm font-semibold">{grupo.titulo}</p>
                          <Badge variant="secondary">{grupo.categorias.length}</Badge>
                          {grupo.oculto ? <Badge variant="outline">Oculto</Badge> : null}
                        </div>
                        <p className="truncate text-sm text-muted-foreground">
                          {grupo.descricao}
                        </p>
                      </div>
                    </button>
                  </CollapsibleTrigger>

                  <div className="flex items-center gap-2">
                    <DropdownMenu>
                      <DropdownMenuTrigger asChild>
                        <button
                          className="rounded-full p-2 text-muted-foreground transition hover:bg-muted hover:text-foreground"
                          type="button"
                        >
                          <IconDotsVertical className="size-4" />
                        </button>
                      </DropdownMenuTrigger>
                      <DropdownMenuContent align="end" className="w-56 min-w-56">
                        <DropdownMenuItem onClick={() => abrirEdicaoGrupo(grupo)}>
                          <IconEdit />
                          Editar grupo
                        </DropdownMenuItem>
                        <DropdownMenuItem
                          onClick={() =>
                            void atualizarVisibilidadeGrupoMutation.mutateAsync({
                              grupoAtual: grupo.titulo,
                              ocultarRelatorios: !grupo.oculto,
                            })
                          }
                        >
                          {grupo.oculto ? <IconEye /> : <IconEyeOff />}
                          {grupo.oculto ? "Mostrar nos relatorios" : "Ocultar dos relatorios"}
                        </DropdownMenuItem>
                        <DropdownMenuSeparator />
                        <DropdownMenuItem
                          variant="destructive"
                          onClick={() => void excluirGrupoMutation.mutateAsync(grupo.titulo)}
                        >
                          <IconTrash />
                          Excluir grupo
                        </DropdownMenuItem>
                      </DropdownMenuContent>
                    </DropdownMenu>
                    <CollapsibleTrigger asChild>
                      <button
                        className="rounded-full p-2 text-muted-foreground transition hover:bg-muted hover:text-foreground"
                        type="button"
                      >
                        <IconChevronDown className="size-4 transition group-data-[state=open]:rotate-180" />
                      </button>
                    </CollapsibleTrigger>
                  </div>
                </div>

                <CollapsibleContent className="border-t border-border/60">
                  {grupo.categorias.map((categoria) => (
                    <div
                      key={categoria.id}
                      className="flex items-center justify-between gap-4 border-t border-border/50 px-4 py-4 first:border-t-0"
                    >
                      <button
                        className="flex min-w-0 flex-1 items-center gap-4 text-left"
                        type="button"
                        onClick={() => abrirEdicao(categoria)}
                      >
                        <div
                          className="flex size-10 items-center justify-center rounded-2xl border border-white/80 text-lg shadow-inner"
                          style={{
                            background: `linear-gradient(135deg, ${corComFallback(categoria.cor)}24, #ffffff)`,
                          }}
                        >
                          {renderizarIconeCategoria(categoria.icone, "size-5")}
                        </div>
                        <div className="min-w-0">
                          <div className="flex items-center gap-2">
                            <p className="truncate text-sm font-medium">{categoria.nome}</p>
                            {categoria.ocultarRelatorios ? (
                              <Badge variant="outline">Oculta</Badge>
                            ) : null}
                          </div>
                          <p className="truncate text-xs text-muted-foreground">
                            {categoria.tipo === "DESPESA"
                              ? categoria.tipoDespesa === "FIXA"
                                ? "Despesa fixa"
                                : "Despesa variavel"
                              : categoria.tipo.toLowerCase()}
                          </p>
                        </div>
                      </button>

                      <div className="flex items-center gap-2">
                        <DropdownMenu>
                          <DropdownMenuTrigger asChild>
                            <button
                              className="rounded-full p-2 text-muted-foreground transition hover:bg-muted hover:text-foreground"
                              type="button"
                            >
                              <IconDotsVertical className="size-4" />
                            </button>
                          </DropdownMenuTrigger>
                          <DropdownMenuContent align="end" className="w-56 min-w-56">
                            <DropdownMenuItem onClick={() => abrirEdicao(categoria)}>
                              <IconEdit />
                              Editar categoria
                            </DropdownMenuItem>
                            <DropdownMenuItem
                              onClick={() => {
                                setCategoriaEditando(categoria)
                                setFormularioCategoria({
                                  ...mapearCategoriaParaFormulario(categoria),
                                  ocultarRelatorios: !categoria.ocultarRelatorios,
                                })
                                void atualizarCategoriaMutation.mutateAsync({
                                  categoriaId: categoria.id,
                                  payload: {
                                    ...mapearCategoriaParaFormulario(categoria),
                                    ocultarRelatorios: !categoria.ocultarRelatorios,
                                  },
                                })
                              }}
                            >
                              {categoria.ocultarRelatorios ? <IconEye /> : <IconEyeOff />}
                              {categoria.ocultarRelatorios
                                ? "Mostrar nos relatorios"
                                : "Ocultar dos relatorios"}
                            </DropdownMenuItem>
                            <DropdownMenuSeparator />
                            <DropdownMenuItem
                              variant="destructive"
                              onClick={() => void excluirCategoriaMutation.mutateAsync(categoria.id)}
                            >
                              <IconTrash />
                              Excluir categoria
                            </DropdownMenuItem>
                          </DropdownMenuContent>
                        </DropdownMenu>
                        <button
                          className="rounded-full p-2 text-muted-foreground transition hover:bg-muted hover:text-foreground"
                          type="button"
                          onClick={() => abrirEdicao(categoria)}
                        >
                          <IconChevronRight className="size-4" />
                        </button>
                      </div>
                    </div>
                  ))}
                </CollapsibleContent>
              </Collapsible>
            ))}
          </div>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {categoriasFiltradas.map((categoria) => (
              <Card key={categoria.id} className="rounded-2xl border-border/70 shadow-none">
                <CardContent className="flex items-center justify-between gap-3 p-4">
                  <button
                    className="flex min-w-0 flex-1 items-center gap-3 text-left"
                    type="button"
                    onClick={() => abrirEdicao(categoria)}
                  >
                    <div
                      className="flex size-11 shrink-0 items-center justify-center rounded-2xl border border-white/80 text-lg shadow-inner"
                      style={{
                        background: `linear-gradient(135deg, ${corComFallback(categoria.cor)}22, #ffffff)`,
                      }}
                    >
                      {renderizarIconeCategoria(categoria.icone, "size-5")}
                    </div>
                    <div className="min-w-0">
                      <p className="truncate text-sm font-semibold">{categoria.nome}</p>
                      <p className="truncate text-xs text-muted-foreground">{categoria.grupo}</p>
                    </div>
                  </button>
                  <Badge variant="outline">{categoria.tipo.toLowerCase()}</Badge>
                </CardContent>
              </Card>
            ))}
          </div>
        )
      ) : null}
    </div>
  )
}
