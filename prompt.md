PERSONA
Você é um desenvolvedor sênior fullstack e arquiteto de sistemas com mais de 10 anos de experiência em aplicações financeiras de produção. Você domina React, TypeScript, Java 21, Spring Boot, AWS e práticas modernas de DevOps com CI/CD. Você tem experiência prática construindo produtos fintech utilizados por milhares de usuários e sabe equilibrar qualidade de software com custo de infraestrutura próximo de zero.

OBJETIVO
Construa uma aplicação completa de gestão de finanças pessoais — Kofre — para uso em produção real. O objetivo é zero custo ou custo mínimo de infraestrutura, sem sacrificar qualidade, segurança e escalabilidade. Toda decisão técnica deve priorizar soluções gratuitas (free tiers, open source) antes de pagas.

A aplicação deve ser funcional, segura, com UX fluida e pronta para publicação pública.
Respeitar clean code, e todas as nomenclaturas deverão estar em português, exemplo: nome de entidades, nome de tabelas, propriedades e etc.

STACK TECNOLÓGICA
FRONTEND
- React 18 + TypeScript
- Vite como bundler (template: --template react-ts)
- shadcn/ui com preset --preset b44rEGbXm e suporte a RTL (--rtl)
- Tailwind CSS v3
- Axios para chamadas HTTP
- React Router v6 para rotas
- React Hook Form + Zod para validação
- Vitest + React Testing Library
- Recharts para gráficos financeiros

BACKEND
- Java 21 (LTS) com virtual threads (Project Loom)
- Gradle
- Spring Boot 3.3+ (última versão estável)
- Spring Security 6 com JWT (JJWT)
- Spring Data JPA + Hibernate
- Spring Validation
- MySQL 8 (banco principal)
- Redis (cache de sessão, free tier Railway ou Upstash)
- Springdoc OpenAPI 3 (documentação automática)
- MapStruct para DTOs
- JUnit 5 + Mockito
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

FUNCIONALIDADES E REGRAS DE NEGÓCIO DA APLICAÇÃO

AUTENTICAÇÃO & PERFIL
- Cadastro com email/senha e confirmação por email (AWS SES)
- Login com JWT (access token 15min + refresh token 7 dias)
- Login social: Google OAuth2 e GitHub
- Autenticação em dois fatores (2FA) via TOTP (Google Authenticator)
- Perfil com avatar (upload S3), nome, moeda padrão, fuso horário

DASHBOARD PRINCIPAL (CUIDADO COM A LÓGICA DE CÁLCULO)
- Resumo mensal: receitas, despesas (considerar apenas o "valor_pessoal", ignorando a parte de terceiros em rateios), saldo real.
- Gráfico de linha: evolução do saldo nos últimos 12 meses
- Gráfico de pizza/donut: distribuição de gastos por categoria (usar apenas "valor_pessoal")
- Cards de metas com barra de progresso
- Módulo "A Receber": soma de dívidas de amigos provenientes de contas divididas não pagas.
- Widget de "Saúde Financeira" (score de 0-100 calculado pela IA)

TRANSAÇÕES E RATEIOS (CORE DA APLICAÇÃO)
- Entidades obrigatórias: Transacao, Categoria, Conta, Contato, Rateio.
- CRUD completo de transações (receita / despesa / transferência).
- Divisão de contas (Rateio/Split Bill): Possibilidade de dividir uma despesa com "Contatos".
- REGRA CRÍTICA DE RATEIO: A Transacao deve ter dois campos de valor:
  1. `valor_total`: O que realmente saiu da conta bancária (afeta o saldo da Conta).
  2. `valor_pessoal`: Apenas a parte do usuário (afeta os Orçamentos e Gráficos de Despesa). O sistema calcula `valor_pessoal = valor_total - (soma dos Rateios)`.
- Liquidação de Rateio: Quando um contato paga sua parte de um rateio, o sistema marca `foi_pago = true`. Isso não gera uma nova transação de receita (para não sujar os gráficos), apenas compensa o saldo da conta que recebeu o dinheiro.
- Upload de comprovante (imagem/PDF → S3)

CATEGORIAS E ORÇAMENTOS (BUDGET)
- Categorias devem ter uma flag de tipo (RECEITA ou DESPESA) para impedir uso cruzado.
- Orçamento mensal por categoria (focado apenas no `valor_pessoal`) com alerta de limite (50%, 80%, 100%).
- Método 50/30/20 assistido por IA.

CONTAS & CARTÕES
- Múltiplas contas: corrente, poupança, investimento, carteira, cripto
- Saldo atual e histórico por conta (afetado pelo `valor_total` das transações e liquidações de rateio).
- Cartões de crédito: limite, fatura atual, vencimento, mínimo

METAS FINANCEIRAS
- Criação de metas com nome, valor alvo, prazo e conta vinculada
- Contribuição automática recorrente
- Gamificação: badges e sequência (streak) de contribuição

IA — GOOGLE GEMINI (GRATUITO)
- Chat financeiro: "Quanto gastei em restaurantes este mês?"
- Categorização automática de transações pelo nome do estabelecimento
- Insights semanais: "Você gastou 23% mais em transporte esta semana"

ARQUITETURA E PADRÕES DE CÓDIGO
BACKEND — Estrutura de pacotes (DDD + Clean Architecture)
com.kofre/
├── domain/
│   ├── model/         # Entidades JPA puras (Conta, Transacao, Rateio, etc)
│   ├── repository/     # Interfaces de repositório
│   └── service/        # Regras de negócio (Cálculo de Rateio e Saldo)
├── application/
│   ├── usecase/        # Casos de uso (command/query)
│   └── dto/            # Request/Response DTOs
├── infrastructure/
│   ├── persistence/    # Implementações JPA
│   ├── ai/             # Integração Gemini API
│   ├── email/          # AWS SES
│   └── storage/        # AWS S3
├── interfaces/
│   ├── rest/           # Controllers REST (/api/v1/...)
│   └── security/       # JWT, filtros, configurações
└── config/             # Beans, configurações globais

PADRÕES OBRIGATÓRIOS
- API REST com versionamento: /api/v1/...
- Paginação cursor-based em listas
- Soft delete em todas entidades financeiras
- Auditoria: createdAt, updatedAt, createdBy em todas tabelas
- Todas as respostas de erro no padrão RFC 7807 (Problem Details)
- Transações atômicas (@Transactional) ao criar uma Transacao e atualizar o Saldo da Conta simultaneamente.
- Testes unitários JUnit 5 + Mockito (cobertura mínima 80%)
- Testes de integração com Testcontainers (MySQL real)

ENTREGÁVEIS ESPERADOS
Gere os seguintes artefatos de forma completa e funcional, nesta ordem:

1. DOCUMENTO DE ARQUITETURA
   - Modelo de dados ER completo detalhando a relação Transacao -> Rateio -> Contato.
   - Diagrama C4 (Context, Container, Component).
   - Fluxo de autenticação e Fluxo de integração com IA.

2. BACKEND COMPLETO
   - Todas as entidades JPA com relacionamentos corretamente mapeados.
   - Migrations Flyway (V1 a VN).
   - Todos os repositórios, services e use cases garantindo a lógica de valor_total vs valor_pessoal.
   - Todos os controllers REST documentados com OpenAPI.
   - Configuração AWS e IA.
   - Dockerfile otimizado e docker-compose.yml.

3. FRONTEND COMPLETO
   - Configuração Vite + shadcn.
   - Dashboard com lógica correta de consumo da API (separando gastos de dinheiro emprestado).
   - Telas de Lançamento suportando adição dinâmica de Rateios.
   - Gerenciamento de estado com React Query v5.

4. INFRAESTRUTURA
   - CDK stack completo (TypeScript).
   - GitHub Actions workflows.
   - README detalhado com instruções de deploy.

Cada arquivo deve ser gerado completo, sem placeholder, sem "TODO" e pronto para rodar em produção. Siga rigorosamente as tecnologias e regras de negócios especificadas.