"use client"

import * as React from "react"
import { useLocation } from "react-router-dom"
import {
  IconBrain,
  IconBuildingBank,
  IconChartDonut3,
  IconFlag3,
  IconLayoutDashboard,
  IconReceipt2,
  IconSettings,
  IconTargetArrow,
  IconWallet,
} from "@tabler/icons-react"

import { NavMain } from "@/components/nav-main"
import { NavProjects } from "@/components/nav-projects"
import { NavUser } from "@/components/nav-user"
import { TeamSwitcher } from "@/components/team-switcher"
import { BuscaGlobalTransacoes } from "@/features/transacoes/components/transacao-explorer"
import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarHeader,
  SidebarRail,
} from "@/components/ui/sidebar"
import { useAuth } from "@/app/auth"
import { dadosIniciais } from "@/shared/lib/dados-mock"
import { NavPlanejamento } from "./nav-planejamento"

export function AppSidebar({ ...props }: React.ComponentProps<typeof Sidebar>) {
  const { pathname } = useLocation()
  const { email, nome } = useAuth()

  const data = {
    user: {
      name: nome ?? dadosIniciais.usuario.nome,
      email: email ?? dadosIniciais.usuario.email,
      avatar: dadosIniciais.usuario.avatar,
    },
    teams: [
      {
        name: "Kofre",
        logo: <IconWallet />,
        plan: "Pessoal",
      },
      {
        name: "Patrimonio",
        logo: <IconChartDonut3 />,
        plan: "Analise",
      },
      {
        name: "Planejamento",
        logo: <IconTargetArrow />,
        plan: "Metas",
      },
    ],
    navMain: [
      {
        title: "Dashboard",
        url: "/",
        icon: <IconLayoutDashboard />,
        isActive: pathname === "/",
      },
      {
        title: "Transacoes",
        url: "/transacoes",
        icon: <IconReceipt2 />,
        isActive: pathname === "/transacoes",
      },
      {
        title: "Contas e cartoes",
        url: "/contas",
        icon: <IconBuildingBank />,
        isActive: pathname === "/contas",
      },
      {
        title: "Orcamentos",
        url: "/orcamentos",
        icon: <IconFlag3 />,
        isActive: pathname === "/orcamentos",
      },
      {
        title: "Metas",
        url: "/metas",
        icon: <IconTargetArrow />,
        isActive: pathname === "/metas",
      },
      {
        title: "IA financeira",
        url: "/ia",
        icon: <IconBrain />,
        isActive: pathname === "/ia",
      },
      {
        title: "Configuracoes",
        url: "/configuracoes",
        icon: <IconSettings />,
        isActive: pathname === "/configuracoes",
      },
    ],
    projects: [
      {
        name: "Fluxo do mes",
        url: "/",
        icon: <IconChartDonut3 />,
      },
      {
        name: "Planejamento",
        url: "/orcamentos",
        icon: <IconFlag3 />,
      },
      {
        name: "Objetivos",
        url: "/metas",
        icon: <IconTargetArrow />,
      },
    ],
    planejamento: [
      {
        name: "Categorias",
        url: "/categorias",
        icon: <IconFlag3 />,
      }
    ]
  }

  return (
    <Sidebar collapsible="icon" variant="inset" {...props}>
      <SidebarHeader>
        <TeamSwitcher teams={data.teams} />
        <BuscaGlobalTransacoes />
      </SidebarHeader>
      <SidebarContent>
        <NavMain items={data.navMain} />
        <NavPlanejamento planejamento={data.planejamento} />
        <NavProjects projects={data.projects} />
      </SidebarContent>
      <SidebarFooter>
        <NavUser user={data.user} />
      </SidebarFooter>
      <SidebarRail />
    </Sidebar>
  )
}
