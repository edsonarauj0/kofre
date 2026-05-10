import { garantirCsrfCookie, http } from "@/shared/lib/http"

interface LoginRequest {
  email: string
  senha: string
}

interface CadastroRequest {
  nome: string
  email: string
  senha: string
}

interface LoginResponse {
  tipo: string
  expiresIn: number
}

interface CadastroResponse {
  id: string
  nome: string
  email: string
  moedaPadrao: string
  fusoHorario: string
}

interface PreferenciasRequest {
  moedaPadrao: string
  fusoHorario: string
}

export async function cadastroApi(payload: CadastroRequest) {
  await garantirCsrfCookie()
  const { data } = await http.post<CadastroResponse>(
    "/autenticacao/cadastro",
    payload
  )
  return data
}

export async function loginApi(payload: LoginRequest) {
  await garantirCsrfCookie()
  const { data } = await http.post<LoginResponse>("/autenticacao/login", payload)
  return data
}

export async function logoutApi() {
  await garantirCsrfCookie()
  await http.post("/autenticacao/logout")
}

export async function refreshApi() {
  await garantirCsrfCookie()
  const { data } = await http.post<LoginResponse>("/autenticacao/refresh")
  return data
}

export async function sessaoApi() {
  const { data } = await http.get<CadastroResponse>("/autenticacao/sessao")
  return data
}

export async function atualizarPreferenciasApi(payload: PreferenciasRequest) {
  const { data } = await http.put<CadastroResponse>("/autenticacao/preferencias", payload)
  return data
}
