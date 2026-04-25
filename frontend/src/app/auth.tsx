/* eslint-disable react-refresh/only-export-components */
import * as React from "react"
import {
  logoutApi,
  sessaoApi,
} from "@/features/autenticacao/api/autenticacao-api"
import { garantirCsrfCookie } from "@/shared/lib/http"
import { limparSessao } from "@/shared/lib/auth-storage"

type EstadoAutenticacao = {
  carregando: boolean
  autenticado: boolean
  nome: string | null
  email: string | null
  entrar: () => Promise<void>
  sair: () => Promise<void>
}

const AuthContext = React.createContext<EstadoAutenticacao | undefined>(
  undefined
)

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [carregando, setCarregando] = React.useState(true)
  const [nome, setNome] = React.useState<string | null>(null)
  const [email, setEmail] = React.useState<string | null>(null)

  const carregarSessao = React.useCallback(async () => {
    try {
      await garantirCsrfCookie()
      const sessao = await sessaoApi()
      setEmail(sessao.email)
      setNome(sessao.nome)
    } catch {
      limparSessao()
      setEmail(null)
      setNome(null)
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
    setEmail(null)
    setNome(null)
  }, [])

  const valor = React.useMemo<EstadoAutenticacao>(
    () => ({
      carregando,
      autenticado: Boolean(email),
      nome,
      email,
      entrar,
      sair,
    }),
    [carregando, email, entrar, nome, sair]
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
