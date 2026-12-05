# Voz Segura — Canal Anônimo de Denúncias Escolares Multi-Instituição

O **Voz Segura** é um aplicativo Android em Jetpack Compose projetado para permitir que estudantes enviem denúncias anônimas de bullying para sua própria instituição de ensino e acompanhem o caso por código de protocolo, enquanto a equipe escolar gerencia os atendimentos em um painel isolado por escola. A arquitetura multi-tenant garante que várias escolas operem no mesmo aplicativo com total separação de dados e proteção de privacidade.

---

## Revisão do Usuário e Decisões Críticas

> [!IMPORTANT]
> As decisões abaixo foram confirmadas na etapa de alinhamento e orientam toda a arquitetura do aplicativo.

- **Escopo Unificado (Confirmado)**: O mesmo aplicativo atenderá tanto o **Fluxo do Aluno** quanto o **Painel da Escola**, permitindo alternância clara entre os perfis após a autenticação, mantendo o acesso ao painel protegido por vínculo administrativo e código exclusivo da instituição.
- **Vínculo Multi-Escola por Código de Acesso (Confirmado)**: Alunos não verão uma lista pública de instituições; eles se conectam à escola correta digitando um **código de acesso exclusivo** fornecido pela coordenação (ex.: `ESC-8492`).
- **Acompanhamento Bidirecional por Protocolo (Confirmado)**: Cada denúncia gera um **código de protocolo** único (ex.: `PRT-7K9M-2041`) para que o aluno consulte atualizações de status e troque mensagens anônimas com a escola.
- **Identidade Visual Minimalista (Confirmado)**: Interface limpa, com paleta simples e acolhedora em tons pastéis suaves combinados com cores primárias acessíveis (fundo claro neutro, superfícies brancas com bordas sutis e contraste WCAG AA garantido).

> [!NOTE]
> **Requisito Técnico de Segurança (Autenticação Google + Anonimato)**: Na nuvem, o acesso ao banco de dados exige sessão autenticada via Google Sign-In (Credential Manager) para bloquear acessos não autorizados e ataques automatizados. Para preservar o **anonimato real** do estudante, nenhum dado pessoal (nome, e-mail ou foto) é gravado na denúncia ou exibido no painel da escola — apenas um UID interno opaco protege o controle de acesso nas regras de segurança.

---

## 1. Recursos Necessários e Conceito Multi-Escola

Para que um único aplicativo funcione em **várias escolas** com segurança jurídica, escalabilidade e privacidade, ele exige quatro pilares integrados:

1. **Arquitetura Multi-Tenant (Isolamento por Escola)**: Cada escola possui um identificador único (`schoolId`), um código de convite para alunos (`accessCode`), um código secreto de entrada no painel (`panelCode`), uma subcoleção de administradores autorizados (`/admins/{uid}`) e uma subcoleção própria de denúncias (`/reports/{reportId}`). Uma escola nunca consegue consultar ou listar denúncias de outra instituição.
2. **Camada de Acesso Anônimo por Protocolo**: Separação total entre a conta usada para autenticar o canal seguro no dispositivo e o conteúdo da denúncia enviada à escola.
3. **Painel de Gestão Escolar**: Ambiente dedicado para a coordenação/psicologia escolar cadastrar sua escola ou ingressar via código do painel, gerar, copiar e rotacionar o código de acesso dos alunos, filtrar ocorrências por gravidade/status e responder de forma acolhedora pelo canal anônimo.
4. **Conformidade e Segurança de Dados**: Regras de segurança *Zero-Trust* no banco em nuvem (validação de tipos, limites de tamanho de texto, imutabilidade de mensagens e bloqueio de leitura/sobrescrita cruzada) e ausência de permissões invasivas no Android (sem acesso a arquivos, localização em segundo plano ou contatos).

- **Público-Alvo**: Estudantes (ensino fundamental II, médio e técnico) que precisam denunciar situações de bullying sem medo de exposição, e gestores/orientadores educacionais responsáveis pelo acolhimento e tratativa dos casos.
- **Valor Principal**: Reduz a barreira do medo na denúncia escolar e entrega às instituições um fluxo organizado, auditável e replicável em escala nacional sem precisar desenvolver um aplicativo por escola.

---

## 2. Experiência do Usuário e Design Visual

### Fluxos Principais do Usuário

1. **Entrada e Garantia de Privacidade**:
   - Na abertura, uma tela minimalista explica de forma direta que **nome e e-mail nunca são enviados à escola**.
   - O usuário entra com um toque via **Google Sign-In** (Credential Manager) e escolhe seu perfil de uso na tela inicial: **Sou Aluno** ou **Painel da Escola** (com opção de retornar à seleção de perfil a qualquer momento).

2. **Fluxo do Aluno**:
   - **Vincular Escola**: O aluno insere o código de acesso recebido na escola (`ESC-XXXX`). O app valida o código instantaneamente e exibe o nome da instituição conectada (permitindo trocar de escola mediante confirmação visual clara antes de um novo envio).
   - **Enviar Denúncia Anônima**: Exibe um banner discreto com o nome da escola atualmente vinculada e um formulário objetivo com seleção de categoria (*Físico, Verbal, Cyberbullying, Exclusão Social, Ameaça/Outro*), nível de urgência (*Baixa, Média, Urgente*), local aproximado (*Sala de aula, Pátio, Redes sociais, Transporte, Outro*), data/período e descrição livre (mínimo de 20 e máximo de 2.000 caracteres, com lembrete visual para o aluno não escrever o próprio nome). Caso marque **Urgente** ou **Ameaça/Outro**, a interface exibe um aviso acolhedor reforçando que o canal é assíncrono e orientando buscar ajuda presencial imediata ou canais de apoio (ex.: CVV 188 / Disque 100) em situações de risco iminente.
   - **Recibo de Protocolo e Acompanhamento**: Ao enviar, o aluno recebe o código de protocolo com botão de copiar. Na aba **Meus Protocolos**, ele visualiza todas as denúncias enviadas pela sua conta (exibindo o nome da escola em cada card, preservando o histórico mesmo se trocar de escola), pode filtrar localmente pelo código de protocolo ou status, acompanhar a linha do tempo (*Recebida → Em análise → Em acompanhamento → Resolvida*) e conversar anonimamente com a equipe escolar via chat de texto.

3. **Fluxo da Escola (Painel Institucional)**:
   - **Acesso e Cadastro da Escola**: Ao selecionar **Painel da Escola**, o usuário escolhe entre:
     1. **Minhas Escolas**: Lista automática das instituições em que sua conta Google já está autorizada como administradora.
     2. **Acessar Painel com Código Único**: Campo para outro membro da coordenação/psicologia digitar o **Código do Painel** (ex.: `PNL-8K3M-9Q2P`) e vincular sua conta ao painel da instituição com segurança.
     3. **Cadastrar Nova Escola**: Formulário com Nome da Instituição e Cidade/UF. Ao concluir, gera automaticamente o **Código de Acesso dos Alunos** (ex.: `ESC-8492`) e o **Código Único do Painel** (ex.: `PNL-8K3M-9Q2P`), ambos com botão de copiar/compartilhar.
   - **Configurações e Rotação de Códigos**: O criador da escola (`ownerUid`) pode visualizar os códigos vigentes e **rotacionar (gerar novo)** o código dos alunos ou o código do painel caso ocorra vazamento, invalidando o código anterior imediatamente.
   - **Triagem de Denúncias**: Visão resumida com contadores minimalistas (*Novas, Em análise, Urgentes, Resolvidas*), filtros por status ou gravidade e destaque para casos com mensagens recentes do aluno. Cada card exibe apenas categoria, urgência, protocolo, data e relato — **sem nenhuma informação pessoal de quem enviou**.
   - **Atendimento e Resposta Anônima**: Ao abrir um caso, o gestor altera o status do atendimento e envia orientações ou perguntas no canal anônimo vinculado àquele protocolo.

### Identidade Visual e Tema

- **Direção Estética**: Minimalismo cívico e acolhedor — foco absoluto em legibilidade, clareza emocional e ausência de poluição visual.
- **Paleta de Cores Acessível (WCAG AA)**:
  - *Fundo principal (`background`)*: Branco gelo suave (`#F8FAFC`) para reduzir cansaço visual.
  - *Superfícies e cards (`surface`)*: Branco puro (`#FFFFFF`) com bordas finas neutras (`#E2E8F0`) no lugar de sombras pesadas.
  - *Cor primária (`primary` / `onPrimary`)*: Azul petróleo acolhedor (`#0F766E`) com texto branco puro (`#FFFFFF`) garantindo contraste superior a 5.4:1 em botões e links.
  - *Container primário (`primaryContainer` / `onPrimaryContainer`)*: Verde-água pastel suave (`#CCFBF1` / `#AFEDE8`) com texto escuro (`#0F172A`) para destaques, chips selecionados e banners informativos.
  - *Neutros e Tipografia*: Ardósia escura (`#0F172A`) para textos principais e cinza médio acessível (`#475569`) para metadados.
  - *Cores Semânticas de Status e Urgência*:
    - **Urgente / Erro**: Vermelho (`#DC2626`) com fundo suave (`#FEE2E2`) e texto (`#991B1B`).
    - **Média / Em análise**: Âmbar (`#D97706`) com fundo suave (`#FEF3C7`) e texto (`#92400E`).
    - **Baixa / Resolvida**: Esmeralda (`#059669`) com fundo suave (`#D1FAE5`) e texto (`#065F46`).
- **Tipografia e Hierarquia**: Combinação de **Alata** para títulos e códigos de protocolo com **Inter** para leitura confortável de relatos e formulários.
- **Feedback Interativo e Micro-interações**: Transições suaves entre etapas, estados vazios educativos (*"Nenhuma denúncia registrada ainda"*), feedback visual ao copiar códigos de protocolo/acesso, indicadores de carregamento explícitos, animações sutis de feedback tátil e mensagens de erro recuperáveis.

---

## 3. Decisões de Produto e Trade-Offs

- **Decisão 1: Multi-Tenancy via Subcoleções por Escola + Índices Isolados de Lookup**
  - *Abordagem Escolhida*: Armazenar cada escola em `/schools/{schoolId}`, seus administradores autorizados em `/schools/{schoolId}/admins/{uid}`, suas denúncias em `/schools/{schoolId}/reports/{reportId}`, o lookup do código do aluno em `/schoolCodes/{studentCode}` e o lookup do código do painel em `/schoolPanelCodes/{panelCode}` — ambos com listagem bloqueada (`allow list: if false`) e proteção contra sobrescrita.
  - *Por quê*: Garante que ninguém consiga listar todas as escolas cadastradas, impede sequestro de códigos existentes e evita que alunos acessem dados administrativos ou denúncias de outras instituições.
  - *Alternativas Consideradas*: Lista pública pesquisável de escolas (descartada para evitar envio acidental ou cadastros falsos visíveis) e uso de `adminUid` único na denúncia (descartado porque impediria que outros membros da coordenação/psicologia vinculados via código do painel visualizassem casos anteriores).

- **Decisão 2: Anonimato por Design com Autenticação de Canal**
  - *Abordagem Escolhida*: Usar Google Sign-In para autenticar a sessão no Firebase (exigência técnica de segurança contra spam/bots e isolamento de dados) e gravar apenas o `reporterUid` opaco para controle de regra no servidor, omitindo completamente nome, e-mail e foto do modelo de denúncia.
  - *Por quê*: Atende às regras *Zero-Trust* do Firebase sem comprometer a privacidade do aluno perante a equipe escolar.
  - *Alternativas Consideradas*: Login anônimo sem conta (não suportado neste ambiente de backend) ou envio totalmente sem autenticação (vulnerável a flood e impossível de isolar o acompanhamento privado do aluno).

- **Decisão 3: Fluxo Sem Anexos de Mídia Pesada na V1**
  - *Abordagem Escolhida*: Focar em relatos estruturados (categoria, local, data, gravidade, descrição) e chat anônimo em tempo real, sem upload de arquivos binários nesta primeira versão.
  - *Por quê*: Mantém o envio leve mesmo em conexões escolares limitadas, evita armazenamento de imagens sensíveis de menores sem Storage dedicado e dispensa qualquer permissão de galeria/câmera.

---

## 4. Arquitetura Técnica e Estratégia de Dados

### Diagrama de Arquitetura e Componentes

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                         Aplicativo Android (Compose)                         │
│                                                                              │
│  ┌──────────────────────┐       ┌──────────────────────────────────────────┐ │
│  │  AuthGate (Main)     │──────▶│  Hub de Perfil (Aluno / Painel Escola)   │ │
│  │  Credential Manager  │       └────────────┬────────────────┬────────────┘ │
│  └──────────────────────┘                    │                │              │
│                                              ▼                ▼              │
│                            ┌──────────────────────┐ ┌──────────────────────┐ │
│                            │  Fluxo do Aluno      │ │  Painel da Escola    │ │
│                            │  (StudentViewModel)  │ │  (SchoolViewModel)   │ │
│                            │  - Código ESC-XXXX   │ │  - Criar / Rotacionar│ │
│                            │  - Nova Denúncia     │ │  - Entrar PNL-XXXX   │ │
│                            │  - Meus Protocolos   │ │  - Triagem de Casos  │ │
│                            │  - Chat Anônimo      │ │  - Chat & Status     │ │
│                            └──────────┬───────────┘ └──────────┬───────────┘ │
│                                       │                        │             │
│                                       └───────────┬────────────┘             │
│                                                   ▼                          │
│                            ┌───────────────────────────────────────────────┐ │
│                            │   SchoolReportRepository (Result & Flow)      │ │
│                            └──────────────────────┬────────────────────────┘ │
└───────────────────────────────────────────────────┼──────────────────────────┘
                                                    │
                                                    ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                     Firebase (Auth + Firestore Enterprise)                   │
│  /schoolCodes/{studentCode}       ──(get apenas)──▶ schoolId, schoolName     │
│  /schoolPanelCodes/{panelCode}    ──(get apenas)──▶ schoolId, schoolName     │
│  /schools/{schoolId}              ──(somente admins)▶ Dados & códigos        │
│    ├─ /admins/{uid}               ──(vínculo RBAC)──▶ Autorização da equipe  │
│    └─ /reports/{reportId}         ──(reporterUid ou admin)                   │
│         └─ /messages/{msgId}      ──(imutável: senderRole = aluno | escola)  │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Modelo de Dados e Estado

- **`SchoolCodeLookup` (`/schoolCodes/{studentCode}`)**: Mapeia o código dos alunos (`ESC-XXXX`) apenas para `schoolId`, `schoolName` e `createdAt`. Permite `get` pontual por usuário autenticado, bloqueia `list` e `update`, e proíbe criação caso o código já exista (`!exists`). Não expõe `ownerUid` nem `panelCode`.
- **`SchoolPanelCodeLookup` (`/schoolPanelCodes/{panelCode}`)**: Mapeia o código de alta entropia do painel (`PNL-XXXX-XXXX`, 8+ caracteres alfanuméricos) para `schoolId`, `schoolName`, `ownerUid` e `createdAt`. Permite `get` pontual por usuário autenticado, bloqueia `list` e `update`, e proíbe criação se o documento já existir.
- **`School` (`/schools/{schoolId}`)**: Contém `name`, `city`, `state` (UF), `accessCode`, `panelCode`, `ownerUid`, `createdAt` e `updatedAt`. Legível apenas por usuários presentes na subcoleção `/schools/{schoolId}/admins/{uid}`.
- **`SchoolAdmin` (`/schools/{schoolId}/admins/{uid}`)**: Contém `uid`, `role` (`"owner"` ou `"staff"`), `panelCode` (validado na criação contra `/schools/{schoolId}.panelCode`) e `joinedAt`. Permite que múltiplos membros autorizados da escola operem o painel sem expor `panelCode` ou dados da escola a alunos que conheçam apenas o `schoolId`.
- **`BullyingReport` (`/schools/{schoolId}/reports/{reportId}`)**: Contém `protocolCode`, `schoolId`, `schoolName`, `reporterUid` (opaco, jamais exibido à escola), `category`, `severity`, `location`, `incidentPeriod`, `description`, `status` (`recebida`, `em_analise`, `em_acompanhamento`, `resolvida`), `lastMessageAt`, `lastMessageSenderRole`, `createdAt` e `updatedAt`.
- **`ReportMessage` (`/schools/{schoolId}/reports/{reportId}/messages/{messageId}`)**: Armazena `senderRole` (`aluno` ou `escola`), `text` (1–1000 caracteres), `reporterUid` e `createdAt`. Documentos são imutáveis após criação (`allow update, delete: if false`).

### Mapeamento de Interações e Estado

- **Validação de Códigos (Separação por ViewModel)**:
  - O **`StudentViewModel`** normaliza o código digitado para maiúsculas e consulta exclusivamente `/schoolCodes/{studentCode}` via `Result`, exibindo carregamento e erro claro caso o código não exista.
  - O **`SchoolViewModel`** normaliza e consulta exclusivamente `/schoolPanelCodes/{panelCode}` via `Result` para vincular um novo gestor em `/schools/{schoolId}/admins/{uid}`, validando o `panelCode` diretamente nas regras do Firestore antes de liberar o painel.
- **Envio de Denúncia**: Valida campos obrigatórios e limites de caracteres na UI, gera o `protocolCode` legível (`PRT-XXXX-XXXX`), executa escrita atômica em `/schools/{schoolId}/reports/{reportId}` com `FieldValue.serverTimestamp()` e navega para a tela de confirmação exibindo o protocolo copiável.
- **Acompanhamento e Chat em Tempo Real**:
  - `observeStudentReports(uid)` utiliza consulta **`collectionGroup("reports")`** filtrada por `.whereEqualTo("reporterUid", uid).orderBy("updatedAt", DESC)` (apoiada por índice composto em `firestore.indexes.json` e regra de collection group), garantindo que o aluno mantenha acesso a todas as suas denúncias mesmo após trocar de escola.
  - `observeSchoolReports(schoolId)` observa `/schools/{schoolId}/reports` ordenado por `updatedAt`.
  - Os fluxos usam `Query.snapshots()` convertidos em `StateFlow<UiState<...>>` (desempacotando erros do Firestore e preservando `CancellationException`). O envio de mensagem executa `WriteBatch` gravando a mensagem e atualizando `updatedAt` / `lastMessageAt` / `lastMessageSenderRole` na denúncia pai.
- **Criação e Rotação de Códigos da Escola (`WriteBatch`)**:
  - Na criação da escola, grava em um único lote (`WriteBatch`) os 4 documentos: `/schools/{schoolId}`, `/schools/{schoolId}/admins/{ownerUid}`, `/schoolCodes/{accessCode}` e `/schoolPanelCodes/{panelCode}`.
  - Na rotação de código, o `ownerUid` remove o documento de lookup antigo e cria o novo junto da atualização de `/schools/{schoolId}` em um único `WriteBatch`.

### Regras de Segurança e Validação

- Toda criação e atualização passa por funções de validação estrita (`isValidSchool`, `isValidReport`, `isValidMessage`, `isSchoolAdmin(schoolId)`) verificando tipos, limites de tamanho de string, valores permitidos de `status`/`severity`/`category`/`senderRole`, impedimento de spoofing de `senderRole` no chat (`aluno` só envia como `aluno` se for `reporterUid`; `escola` só envia como `escola` se for `isSchoolAdmin(schoolId)`), além da imutabilidade de `createdAt`, `schoolId`, `reporterUid`, `protocolCode` e dos campos originais do relato.
- A escola só pode atualizar `status`, `updatedAt` e metadados da última mensagem (`lastMessageAt`, `lastMessageSenderRole`) na denúncia; o aluno não pode alterar `status` nem excluir denúncias enviadas.
- Antes da publicação das regras no projeto Firebase, serão configurados o índice composto (`firestore.indexes.json` para o `collectionGroup` de `reports`) e executado o conjunto de testes automatizados (`firestore.test.js`) no emulador local do Firestore cobrindo acessos cruzados entre escolas, tentativa de entrada indevida no painel via `schoolId`, spoofing de `senderRole`, colisão/sobrescrita de códigos e payloads inválidos.
