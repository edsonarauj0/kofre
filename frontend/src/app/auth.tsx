/* eslint-disable react-refresh/only-export-components */
import * as React from "react"
import {
  atualizarPreferenciasApi,
  logoutApi,
  sessaoApi,
} from "@/features/autenticacao/api/autenticacao-api"
import { garantirCsrfCookie } from "@/shared/lib/http"
import { limparSessao } from "@/shared/lib/auth-storage"
import {
  limparPreferenciasUsuario,
  salvarPreferenciasUsuario,
} from "@/shared/lib/preferencias-usuario"
import { limparPerfilFinanceiroAtivoId } from "@/shared/lib/perfil-financeiro-storage"

type EstadoAutenticacao = {
  carregando: boolean
  autenticado: boolean
  nome: string | null
  email: string | null
  moeda: string
  fusoHorario: string
  entrar: () => Promise<void>
  sair: () => Promise<void>
  atualizarPreferencias: (preferencias: {
    moeda: string
    fusoHorario: string
  }) => Promise<void>
}

const AuthContext = React.createContext<EstadoAutenticacao | undefined>(
  undefined
)

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [carregando, setCarregando] = React.useState(true)
  const [nome, setNome] = React.useState<string | null>(null)
  const [email, setEmail] = React.useState<string | null>(null)
  const [moeda, setMoeda] = React.useState("BRL")
  const [fusoHorario, setFusoHorario] = React.useState("America/Sao_Paulo")

  const carregarSessao = React.useCallback(async () => {
    try {
      await garantirCsrfCookie()
      const sessao = await sessaoApi()
      setEmail(sessao.email)
      setNome(sessao.nome)
      setMoeda(sessao.moedaPadrao)
      setFusoHorario(sessao.fusoHorario)
      salvarPreferenciasUsuario({
        moeda: sessao.moedaPadrao,
        fusoHorario: sessao.fusoHorario,
      })
    } catch {
      limparSessao()
      limparPreferenciasUsuario()
      limparPerfilFinanceiroAtivoId()
      setEmail(null)
      setNome(null)
      setMoeda("BRL")
      setFusoHorario("America/Sao_Paulo")
    } finally {
      setCarregando(false)
    }
  }, [])

  React.useEffect(() => {
    void carregarSessao()
  }, [carregarSessao])

  const entrar = React.useCallback(async () => {
    setCarregando(true)
    await carregarSessao()
  }, [carregarSessao])

  const sair = React.useCallback(async () => {
    try {
      await garantirCsrfCookie()
      await logoutApi()
    } catch {
      // O logout local ainda deve acontecer mesmo se a API falhar.
    }

    limparSessao()
    limparPreferenciasUsuario()
    limparPerfilFinanceiroAtivoId()
    setEmail(null)
    setNome(null)
    setMoeda("BRL")
    setFusoHorario("America/Sao_Paulo")
  }, [])

  const atualizarPreferencias = React.useCallback(
    async (preferencias: { moeda: string; fusoHorario: string }) => {
      const resposta = await atualizarPreferenciasApi({
        moedaPadrao: preferencias.moeda,
        fusoHorario: preferencias.fusoHorario,
      })

      setMoeda(resposta.moedaPadrao)
      setFusoHorario(resposta.fusoHorario)
      salvarPreferenciasUsuario({
        moeda: resposta.moedaPadrao,
        fusoHorario: resposta.fusoHorario,
      })
    },
    []
  )

  const valor = React.useMemo<EstadoAutenticacao>(
    () => ({
      carregando,
      autenticado: Boolean(email),
      nome,
      email,
      moeda,
      fusoHorario,
      entrar,
      sair,
      atualizarPreferencias,
    }),
    [atualizarPreferencias, carregando, email, entrar, fusoHorario, moeda, nome, sair]
  )

  return <AuthContext.Provider value={valor}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const contexto = React.useContext(AuthContext)

  if (!contexto) {
    throw new Error("useAuth deve ser usado dentro de AuthProvider")
  }

  return contexto
}
