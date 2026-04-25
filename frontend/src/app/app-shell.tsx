import { Outlet, useLocation } from "react-router-dom"
import { IconBell, IconMoon, IconSun } from "@tabler/icons-react"

import { AppSidebar } from "@/components/app-sidebar"
import { useTheme } from "@/components/theme-provider"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import {
  SidebarInset,
  SidebarProvider,
  SidebarTrigger,
} from "@/components/ui/sidebar"

export function AppShell() {
  const { pathname } = useLocation()
  const { theme, setTheme } = useTheme()

  const titulosPorRota = new Map<string, string>([
    ["/", "Dashboard"],
    ["/transacoes", "Transacoes"],
    ["/contas", "Contas e cartoes"],
    ["/orcamentos", "Orcamentos"],
    ["/metas", "Metas"],
    ["/ia", "IA financeira"],
    ["/configuracoes", "Configuracoes"],
    ["/conta", "Conta"],
  ])

  const tituloPagina = titulosPorRota.get(pathname) ?? "FinanceApp"

  return (
    <SidebarProvider>
      <AppSidebar />
      <SidebarInset>
        <header className="sticky top-0 z-20 border-b border-border/70 bg-background/90 backdrop-blur">
          <div className="flex flex-col gap-3 px-4 py-3 md:px-6">
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <SidebarTrigger />
                <div>
                  <h1 className="font-heading text-lg font-semibold">
                    {tituloPagina}
                  </h1>
                  <p className="text-xs text-muted-foreground">
                    Visao consolidada da sua operacao financeira
                  </p>
                </div>
              </div>
              <div className="flex items-center gap-2">
                <div className="hidden min-w-56 md:block">
                  <Input placeholder="Buscar transacoes, contas e tags" />
                </div>
                <Button
                  variant="outline"
                  size="icon-sm"
                  onClick={() =>
                    setTheme(theme === "dark" ? "light" : "dark")
                  }
                  aria-label="Alternar tema"
                >
                  {theme === "dark" ? <IconSun /> : <IconMoon />}
                </Button>
                <Button variant="outline" size="icon-sm" aria-label="Notificacoes">
                  <IconBell />
                </Button>
                <Badge variant="secondary">3 novas</Badge>
              </div>
            </div>
          </div>
        </header>
        <div className="flex-1 px-4 py-6 md:px-6">
          <Outlet />
        </div>
      </SidebarInset>
    </SidebarProvider>
  )
}
