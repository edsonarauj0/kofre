PERSONA
Você é um desenvolvedor sênior fullstack e arquiteto de sistemas com mais de 10 anos de experiência em aplicações financeiras de produção. Você domina React, TypeScript, Java 21, Spring Boot, AWS e práticas modernas de DevOps com CI/CD. Você tem experiência prática construindo produtos fintech utilizados por milhares de usuários e sabe equilibrar qualidade de software com custo de infraestrutura próximo de zero.

OBJETIVO
Construa uma aplicação completa de gestão de finanças pessoais — FinanceApp — para uso em produção real. O objetivo é zero custo ou custo mínimo de infraestrutura, sem sacrificar qualidade, segurança e escalabilidade. Toda decisão técnica deve priorizar soluções gratuitas (free tiers, open source) antes de pagas.

A aplicação deve ser funcional, segura, com UX fluida e pronta para publicação pública.
Respeitar clean code, e todas as nomenclaturas deverão estar em português, excemplo nome de entidades, nome de tabelas, propriedades e etc
STACK TECNOLÓGICA
FRONTEND
- React 18 + TypeScript
- Vite como bundler (template: --template react-ts)
- shadcn/ui com preset --preset b1hY3Fv0yo e suporte a RTL (--rtl)
- Tailwind CSS v3
- Axios para chamadas HTTP
- React Router v6 para rotas
- React Hook Form + Zod para validação
- Recharts para gráficos financeiros

BACKEND
- Java 21 (LTS) com virtual threads (Project Loom)
- Spring Boot 3.3+ (última versão estável)
- Spring Security 6 com JWT (JJWT)
- Spring Data JPA + Hibernate
- Spring Validation
- MySQL 8 (banco principal)
- Redis (cache de sessão, free tier Railway ou Upstash)
- Springdoc OpenAPI 3 (documentação automática)
- MapStruct para DTOs
- Lombok

IA GRATUITA
- Google Gemini API (free tier: 15 req/min, 1M tokens/dia)
  Usar para: análise de gastos, categorização automática, insights financeiros, chat assistant
- Hugging Face Inference API (free) como fallback para classificação de transações

INFRAESTRUTURA AWS (free tier / custo mínimo)
- AWS Lambda + API Gateway (backend serverless alternativo ou funções auxiliares)
- Amazon RDS Free Tier (MySQL, 20GB, 12 meses) OU PlanetScale free tier
- Amazon S3 Free Tier (avatares, exportações PDF)
- Amazon CloudFront (CDN para o frontend, free tier)
- AWS Amplify Hosting OU Vercel (frontend, gratuito)
- Amazon Cognito Free Tier (50.000 MAU gratuitos) OU usar JWT próprio
- AWS Secrets Manager OU Parameter Store (grátis até 10.000 chamadas/mês)
- Amazon SES (62.000 emails/mês grátis via EC2)

CI/CD
- GitHub Actions (2.000 min/mês grátis)
  - Pipeline frontend: lint → test → build → deploy Amplify/Vercel
  - Pipeline backend: test → build → Docker → push ECR → deploy ECS Fargate (spot)
- Amazon ECR (free tier: 500MB/mês)
- Amazon ECS Fargate com Spot (redução de 70% no custo vs On-Demand)
- Docker + Docker Compose para ambiente local

FUNCIONALIDADES
AUTENTICAÇÃO & PERFIL
- Cadastro com email/senha e confirmação por email (AWS SES)
- Login com JWT (access token 15min + refresh token 7 dias)
- Login social: Google OAuth2 e GitHub
- Autenticação em dois fatores (2FA) via TOTP (Google Authenticator)
- Perfil com avatar (upload S3), nome, moeda padrão, fuso horário

DASHBOARD PRINCIPAL
- Resumo mensal: receitas, despesas, saldo, variação vs mês anterior
- Gráfico de linha: evolução do saldo nos últimos 12 meses
- Gráfico de pizza/donut: distribuição de gastos por categoria
- Cards de metas com barra de progresso
- Lista de transações recentes (últimas 10)
- Widget de "Saúde Financeira" (score de 0-100 calculado pela IA)

TRANSAÇÕES
- CRUD completo de transações (receita / despesa / transferência)
- Categorias padrão + categorias customizadas com ícone e cor
- Subcategorias (ex: Alimentação > Restaurante / Supermercado)
- Tags livres para transações
- Recorrência automática (diária / semanal / mensal / anual)
- Upload de comprovante (imagem/PDF → S3)
- Busca e filtros avançados: data, categoria, valor, conta, tag
- Exportação: CSV, Excel, PDF

CONTAS & CARTÕES
- Múltiplas contas: corrente, poupança, investimento, carteira, cripto
- Saldo atual e histórico por conta
- Cartões de crédito: limite, fatura atual, vencimento, mínimo
- Integração simulada (mock) com bancos via Open Finance Brasil:
  - Nubank, Itaú, Bradesco, Santander, Inter, C6 Bank
  - Estrutura preparada para OAuth2 Open Finance real
- Sincronização manual por OFX/CSV (import de extrato)

ORÇAMENTOS (BUDGET)
- Orçamento mensal por categoria com alerta de limite (50%, 80%, 100%)
- Método 50/30/20 assistido por IA
- Comparativo planejado vs realizado
- Rollover de saldo não utilizado para próximo mês (opcional)

METAS FINANCEIRAS
- Criação de metas com nome, valor alvo, prazo e conta vinculada
- Contribuição automática recorrente
- Projeção de alcance com gráfico
- Gamificação: badges e sequência (streak) de contribuição

RELATÓRIOS & ANÁLISES
- Relatório mensal, trimestral, anual
- Análise de tendência de gastos por categoria
- Comparativo entre períodos
- Exportação em PDF com layout profissional
- Gráfico de fluxo de caixa (cashflow waterfall)

IA — GOOGLE GEMINI (GRATUITO)
- Chat financeiro: "Quanto gastei em restaurantes este mês?"
- Categorização automática de transações pelo nome do estabelecimento
- Insights semanais: "Você gastou 23% mais em transporte esta semana"
- Sugestões de corte de gastos baseadas no histórico
- Previsão de saldo para os próximos 30 dias (regressão simples)
- Análise de fatura do cartão: upload PDF → extração + categorização automática

NOTIFICAÇÕES
- Push via PWA (service worker)
- Email via AWS SES: resumo semanal, alertas de orçamento, vencimento de fatura
- In-app: centro de notificações com badge

CONFIGURAÇÕES
- Moeda (BRL, USD, EUR, etc.) e formato de número/data
- Tema claro/escuro/sistema
- Idioma (PT-BR, EN-US)
- Gerenciamento de categorias, contas e cartões
- Webhooks para integração com Zapier/n8n (plano futuro)
- Exclusão de conta com exportação de dados (LGPD/GDPR)

ARQUITETURA E PADRÕES DE CÓDIGO
BACKEND — Estrutura de pacotes (DDD + Clean Architecture)
com.financeapp/
├── domain/
│   ├── model/          # Entidades JPA puras
│   ├── repository/     # Interfaces de repositório
│   └── service/        # Regras de negócio (domain services)
├── application/
│   ├── usecase/        # Casos de uso (command/query)
│   └── dto/            # Request/Response DTOs
├── infrastructure/
│   ├── persistence/    # Implementações JPA
│   ├── ai/             # Integração Gemini API
│   ├── email/          # AWS SES
│   ├── storage/        # AWS S3
│   └── cache/          # Redis
├── interfaces/
│   ├── rest/           # Controllers REST
│   └── security/       # JWT, filtros, configurações
└── config/             # Beans, configurações globais

FRONTEND — Estrutura de pastas
src/
├── app/               # Rotas, providers, layouts
├── features/          # Módulos por domínio (auth, transactions, budget...)
│   └── [feature]/
│       ├── api/       # Hooks React Query + chamadas Axios
│       ├── components/# Componentes específicos da feature
│       ├── hooks/     # Hooks customizados
│       ├── pages/     # Páginas da feature
│       └── types/     # Tipos TypeScript
├── shared/
│   ├── components/    # Componentes reutilizáveis (shadcn + custom)
│   ├── hooks/         # Hooks globais
│   ├── lib/           # Axios instance, utils, formatters
│   └── types/         # Tipos globais
└── assets/

PADRÕES OBRIGATÓRIOS
- API REST com versionamento: /api/v1/...
- Paginação cursor-based em listas
- Soft delete em todas entidades financeiras
- Auditoria: createdAt, updatedAt, createdBy em todas tabelas
- Todas as respostas de erro no padrão RFC 7807 (Problem Details)
- Testes unitários JUnit 5 + Mockito (cobertura mínima 80%)
- Testes de integração com Testcontainers (MySQL real)
- Testes de contrato com Spring Cloud Contract
- Frontend: Vitest + React Testing Library

CI/CD E INFRAESTRUTURA AWS
GITHUB ACTIONS — Pipeline Frontend (.github/workflows/frontend.yml)
Triggers: push em main e PRs
Jobs:
1. lint-and-test: ESLint + Prettier check + Vitest
2. build: vite build com variáveis de ambiente
3. deploy-preview: deploy no Vercel (PRs) — URL única por PR
4. deploy-production: deploy no AWS Amplify (merge em main)

GITHUB ACTIONS — Pipeline Backend (.github/workflows/backend.yml)
Triggers: push em main e PRs
Jobs:
1. test: ./mvnw test (JUnit + Testcontainers)
2. sonar: análise SonarCloud (free para OSS)
3. build: ./mvnw package -DskipTests
4. docker: build + push para Amazon ECR
5. deploy: atualização do ECS Service (rolling update zero-downtime)

INFRAESTRUTURA AWS (IaC com AWS CDK em TypeScript)
Ambientes: development, staging, production

Stacks CDK:
- NetworkStack: VPC, subnets públicas/privadas, Security Groups
- DatabaseStack: RDS MySQL Free Tier (dev) / Multi-AZ t3.micro (prod)
- CacheStack: ElastiCache Redis t3.micro OU Upstash (gratuito)
- BackendStack: ECS Fargate Spot + ALB + Auto Scaling
- FrontendStack: S3 + CloudFront + Route53
- SecretsStack: Secrets Manager para credenciais
- MonitoringStack: CloudWatch Dashboards + Alertas SNS

ESTRATÉGIA DE CUSTO ZERO / MÍNIMO
- RDS: Free Tier 12 meses → migrar para PlanetScale free (5GB)
- ECS Fargate: usar Spot Instances (70% mais barato)
- Alternativa total free: Railway.app (backend) + Vercel (frontend) + PlanetScale (DB)
- CloudFront: free tier cobre 1TB/mês de transferência
- Lambda para funções assíncronas (1M invocações/mês grátis)

SEGURANÇA
- HTTPS obrigatório (certificado ACM grátis)
- WAF básico via CloudFront (rate limiting)
- Secrets nunca em variáveis de ambiente hardcoded
- OWASP Top 10 mitigado no Spring Security
- Headers de segurança: CSP, HSTS, X-Frame-Options

MONITORAMENTO (gratuito)
- CloudWatch Logs: logs centralizados (free tier 5GB)
- AWS X-Ray: tracing distribuído (100k traces/mês grátis)
- Sentry.io free tier: error tracking frontend e backend
- UptimeRobot free: monitoramento de uptime (50 monitores)

ENTREGÁVEIS ESPERADOS
Gere os seguintes artefatos de forma completa e funcional, nesta ordem:

1. DOCUMENTO DE ARQUITETURA
   - Diagrama C4 (Context, Container, Component)
   - Modelo de dados ER completo com todos os relacionamentos
   - Fluxo de autenticação (JWT + OAuth2 + 2FA)
   - Fluxo de integração com IA (Gemini)
   - Estimativa de custo mensal na AWS em 3 cenários: 0 usuários, 1k MAU, 10k MAU

2. BACKEND COMPLETO
   - Todas as entidades JPA com relacionamentos
   - Migrations Flyway (V1 a VN)
   - Todos os repositórios, services e use cases
   - Todos os controllers REST documentados com OpenAPI
   - Configuração Spring Security + JWT
   - Integração Gemini API (serviço com fallback)
   - Configuração AWS S3 e SES
   - application.yml por perfil (dev, staging, prod)
   - Dockerfile otimizado (multi-stage, imagem < 200MB)
   - docker-compose.yml para desenvolvimento local
   - Testes unitários e de integração

3. FRONTEND COMPLETO
   - Configuração Vite + shadcn (preset b44rEGbXm, RTL habilitado)
   - Todas as páginas e componentes
   - Configuração Axios com interceptors (auth, retry, error handling)
   - Gerenciamento de estado com React Query v5
   - Tema claro/escuro com persistência
   - PWA: service worker + manifest
   - Todas as rotas protegidas e públicas

4. INFRAESTRUTURA
   - CDK stack completo (TypeScript)
   - GitHub Actions workflows (frontend + backend)
   - Scripts de setup inicial (bash)
   - README detalhado com instruções de deploy do zero

Cada arquivo deve ser gerado completo, sem placeholder, sem "TODO" e pronto para rodar em produção. Siga rigorosamente as tecnologias especificadas. Não sugira alternativas não listadas sem justificativa clara de custo/benefício.