import axios, { AxiosHeaders } from "axios"
import { limparSessao } from "@/shared/lib/auth-storage"
import { obterPerfilFinanceiroAtivoId } from "@/shared/lib/perfil-financeiro-storage"

const http = axios.create({
  baseURL: "/api/v1",
  timeout: 8000,
  withCredentials: true,
  xsrfCookieName: "XSRF-TOKEN",
  xsrfHeaderName: "X-XSRF-TOKEN",
})

let csrfInicializado = false
let promessaCsrf: Promise<void> | null = null

export async function garantirCsrfCookie() {
  if (csrfInicializado) {
    return
  }

  if (!promessaCsrf) {
    promessaCsrf = http.get("/autenticacao/csrf").then(() => {
      csrfInicializado = true
    }).catch((erro) => {
      promessaCsrf = null
      throw erro
    })
  }

  await promessaCsrf
}

http.interceptors.request.use((config) => {
  const perfilId = obterPerfilFinanceiroAtivoId()
  const headers = AxiosHeaders.from(config.headers)

  if (perfilId) {
    headers.set("X-Kofre-Perfil-Id", perfilId)
  } else {
    headers.delete("X-Kofre-Perfil-Id")
  }

  config.headers = headers
  return config
})

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const requisicaoOriginal = error.config as
      | ({ _retry?: boolean } & typeof error.config)
      | undefined

    const url = String(requisicaoOriginal?.url ?? "")
    const ehRotaAuthNaoRecursiva =
      url.includes("/autenticacao/login") ||
      url.includes("/autenticacao/cadastro") ||
      url.includes("/autenticacao/refresh") ||
      url.includes("/autenticacao/logout") ||
      url.includes("/autenticacao/csrf") ||
      url.includes("/autenticacao/sessao")

    if (
      error.response?.status === 401 &&
      requisicaoOriginal &&
      !requisicaoOriginal._retry &&
      !ehRotaAuthNaoRecursiva
    ) {
      requisicaoOriginal._retry = true

      try {
        await garantirCsrfCookie()
        await http.post("/autenticacao/refresh")
        return http(requisicaoOriginal)
      } catch {
        limparSessao()
        window.location.href = "/entrar"
        return Promise.reject(error)
      }
    }

    return Promise.reject(error)
  }
)

export { http }
