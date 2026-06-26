# SeuPix - Sistema Bancário Mobile para Idosos

[![CI/CD Pipeline](https://github.com/oTarakna/projeto_pratico_es_MANUS/actions/workflows/ci.yml/badge.svg)](https://github.com/oTarakna/projeto_pratico_es_MANUS/actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

## Visão Geral

O **SeuPix** é um aplicativo bancário mobile focado em proporcionar uma experiência segura, acessível e intuitiva para **usuários idosos**, prevenindo golpes e fraudes financeiras. O sistema oferece funcionalidades de Pix, conta assistida com tutores, motor antifraude e suporte especializado.

---

## Mapa Tecnológico

| Tecnologia | Camada | Finalidade |
|---|---|---|
| Spring Boot (Java 17) | Back-End | Microsserviços do sistema |
| Python 3.11 | Back-End / Antifraude | Automações e detecção de fraudes |
| React Native 0.73 | Front-End Mobile | Aplicativo para Android e iOS |
| CodePush | Front-End Mobile | Atualizações OTA da interface |
| Kong | API Gateway | Centralização e roteamento de requisições |
| Keycloak | Segurança | Autenticação e autorização (MFA) |
| AWS | Cloud | Hospedagem e escalabilidade |
| RabbitMQ | Mensageria | Comunicação assíncrona entre microsserviços |
| PostgreSQL 15 | Banco de Dados | Armazenamento de dados |
| GitHub Actions | CI/CD | Automação de testes e deploys |
| Flyway | Migrações | Versionamento do banco de dados |

---

## Arquitetura de Microsserviços

```
┌─────────────────────────────────────────────────────────┐
│                    React Native App                      │
└─────────────────────────┬───────────────────────────────┘
                          │ HTTPS
┌─────────────────────────▼───────────────────────────────┐
│                    Kong API Gateway                      │
│              (Roteamento + Rate Limiting)                │
└──┬──────────┬──────────┬──────────┬──────────┬──────────┘
   │          │          │          │          │
┌──▼──┐  ┌───▼──┐  ┌────▼──┐  ┌───▼──┐  ┌────▼──────┐
│Auth │  │User  │  │ Pix   │  │Acct  │  │Notif      │
│Svc  │  │Svc   │  │ Svc   │  │Svc   │  │Svc        │
└──┬──┘  └───┬──┘  └────┬──┘  └───┬──┘  └────┬──────┘
   │         │           │         │           │
   └─────────┴───────────┴─────────┴───────────┘
                         │ RabbitMQ
              ┌──────────┴──────────┐
         ┌────▼────┐          ┌─────▼──────┐
         │Support  │          │Assisted    │
         │Service  │          │Account Svc │
         └────┬────┘          └─────┬──────┘
              │                     │
         ┌────▼─────────────────────▼──┐
         │      PostgreSQL Database     │
         └─────────────────────────────┘
              │
         ┌────▼────────────┐
         │ Antifraude (Py) │
         │ Motor de Risco  │
         └─────────────────┘
```

---

## Estrutura do Projeto

```
projeto_pratico_es_MANUS/
├── backend/
│   ├── auth-service/          # US02, US09, US27, US32, US33
│   ├── user-service/          # US01, US03, US10, US11, US12
│   ├── pix-service/           # US05, US06, US07, US13, US15, US16, US17
│   ├── account-service/       # US01, US03, US16
│   ├── notification-service/  # US14, US18, US20, US26
│   ├── support-service/       # US08, US09, US34
│   └── assisted-account-service/ # US21–US31
├── antifraude/                # US14 - Motor Python de detecção de fraudes
├── mobile/                    # React Native - todas as telas
├── infrastructure/
│   ├── docker/                # docker-compose.yml
│   ├── kong/                  # Configuração do API Gateway
│   ├── keycloak/              # Realm e configurações de autenticação
│   ├── rabbitmq/              # Configuração de filas e exchanges
│   ├── postgres/              # Scripts de inicialização
│   └── aws/                   # Terraform para infraestrutura AWS
├── .github/workflows/         # CI/CD com GitHub Actions
├── docs/
│   ├── api/                   # Swagger/OpenAPI
│   ├── architecture/          # Diagramas de arquitetura
│   └── user-manual/           # Manual do usuário (versão idoso)
└── scripts/                   # Scripts utilitários
```

---

## Personas

| Persona | Descrição | Histórias |
|---|---|---|
| **Usuário Idoso** | Cliente principal do app | US01–US03, US05–US07, US11–US18, US28–US33 |
| **Contato de Apoio (Tutor)** | Pessoa de confiança que monitora a conta | US10, US19–US27 |
| **Especialista de Suporte** | Atendente técnico e operacional | US08, US09, US34 |

---

## Histórias de Usuário Implementadas

### Grupo 1 – Autenticação e Segurança
- **US01** – Ocultação de saldo por padrão
- **US02** – Autenticação biométrica (digital e facial)
- **US03** – Limite diário transacional com janela BACEN

### Grupo 2 – Transferências e Pagamentos
- **US05** – Confirmação de dados do destinatário (DICT)
- **US06** – Leitura de QR Code Pix
- **US07** – Teclado numérico acessível para valores

### Grupo 3 – Suporte
- **US08** – Canais de suporte com compartilhamento de tela
- **US09** – Autenticação MFA e auditoria para suporte
- **US34** – Exportação de extratos em lote com filtros

### Grupo 4 – Contato de Apoio (Tutor)
- **US10** – Interface acessível para tutores
- **US19** – Cadastro do tutor
- **US20** – Configuração de notificações por valor mínimo
- **US21** – Modo conta assistida (somente leitura)
- **US22** – Validação de acesso via link/código/QR Code
- **US23** – Visualização de dados do destinatário (LGPD)
- **US24** – Navegação pelo histórico de movimentações
- **US25** – Dashboards de gastos
- **US26** – Envio de aviso de transação suspeita
- **US27** – Login do tutor

### Grupo 5 – Conta Assistida
- **US28** – Ativação do modo assistido
- **US29** – Adição de responsável
- **US30** – Remoção de responsável
- **US31** – Configuração de níveis de acesso

### Grupo 6 – Cadastro e Login do Idoso
- **US32** – Cadastro do idoso
- **US33** – Login do idoso

### Grupo 7 – Extrato e Comprovantes
- **US11** – Salvar contato após transferência
- **US12** – Pesquisa de contatos por nome
- **US13** – Comprovante ampliado (fonte mínima 20px)
- **US15** – Compartilhamento de comprovante
- **US16** – Extrato com nomes amigáveis
- **US17** – Geração de QR Code para recebimento

### Grupo 8 – Segurança e Prevenção a Golpes
- **US14** – Alerta de risco antifraude
- **US18** – Botão de ajuda em todas as telas

---

## Como Executar

### Pré-requisitos
- Docker e Docker Compose
- Java 17+
- Node.js 18+
- Python 3.11+

### Subir toda a infraestrutura

```bash
cd infrastructure/docker
docker-compose up -d
```

### Executar microsserviços individualmente

```bash
# Auth Service
cd backend/auth-service
./mvnw spring-boot:run

# Pix Service
cd backend/pix-service
./mvnw spring-boot:run

# Antifraude (Python)
cd antifraude
pip install -r requirements.txt
uvicorn app.main:app --reload
```

### Executar o app mobile

```bash
cd mobile
npm install
npx react-native run-android
# ou
npx react-native run-ios
```

---

## Conformidade

- **LGPD** – Mascaramento de CPF/RG, consentimento explícito, criptografia de dados sensíveis
- **BACEN** – Janela de segurança de 24h–48h para aumento de limites, integração com DICT
- **WCAG AA** – Alto contraste, fontes mínimas de 20pt, compatibilidade com leitores de tela
- **PCI DSS** – Dados de pagamento criptografados em trânsito e em repouso

---

## Licença

MIT License — consulte o arquivo [LICENSE](LICENSE) para detalhes.
