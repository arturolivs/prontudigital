# **Requisitos do Sistema**

## **1. Introdução**
O sistema gerencia as operações de uma **clínica de enfermagem especializada em feridas e curativos**, incluindo **agendamento de consultas/procedimentos** e **prontuário eletrônico do paciente (PEP)**. O objetivo é melhorar a eficiência no atendimento, garantir a segurança dos dados e facilitar o acesso às informações clínicas.

**Perfis de acesso:** Administrador, Profissional (enfermagem) e Paciente.

> **Legenda de status:** ✅ Implementado · 🟡 Parcial · ❌ Pendente

---

## **2. Requisitos Funcionais**

### **2.1 Módulo de Autenticação e Perfis de Acesso**
- **RF01:** ✅ Login com autenticação por e-mail e senha (JWT + refresh token).
- **RF02:** ✅ Diferentes níveis de acesso (Administrador, Profissional, Paciente).
- **RF03:** ✅ Recuperação de senha via código.

### **2.2 Módulo de Cadastro**
- **RF04:** ✅ Cadastro de pacientes (nome, telefone, e-mail, CPF, data de nascimento, endereço). Histórico médico coberto pelo prontuário (RF13/RF15/RF16/RF18).
- **RF05:** ✅ Cadastro de profissionais de enfermagem (nome, perfil, COREN, especialidade e horários de trabalho — estes validam a disponibilidade da agenda). O horário de trabalho é a única regra semanal: cada dia aceita várias faixas, e o intervalo entre elas (o almoço, por exemplo) é tempo sem atendimento.
- **RF06:** ✅ Serviços/procedimentos oferecidos pela clínica — tabela `procedimentos` com CRUD do ADMIN em `/dashboard/procedimentos`. O enum `TipoProcedimento` sobrevive apenas como `codigo` dos registros migrados.

### **2.3 Módulo de Agenda**
- **RF07:** ✅ Agendamento de consultas/procedimentos (data, horário, profissional, paciente, tipo de atendimento).
- **RF08:** ✅ Visualização da agenda por dia/semana/mês.
- **RF09:** ✅ Confirmação de consultas via **WhatsApp** (lembrete + solicitação de confirmação por token).
- **RF10:** ✅ Cancelamento e reagendamento de consultas.
- **RF11:** ✅ Bloqueio de horários indisponíveis com data — férias, folga, urgência. O que se repete toda semana fica no horário de trabalho (RF05); o antigo bloqueio recorrente foi absorvido por ele na V28.
- **RF12:** ✅ Lista de espera para remarcação.

### **2.4 Módulo de Prontuário Eletrônico (PEP)**
- **RF13:** ✅ Registro de anamnese (histórico do paciente, queixas, alergias, medicamentos em uso).
- **RF14:** ✅ Registro de evolução clínica do paciente (avaliação de ferida: mensuração, leito, exsudato, bordas, pele perilesional, sinais de infecção, dor, avaliação vascular e conduta).
- **RF15:** ✅ Anexação de exames e documentos (JPG, PNG, WEBP ou PDF, até 10 MB). Os binários ficam em volume via `ArmazenamentoService`; o banco guarda apenas a chave.
- **RF16:** ✅ Prescrição de medicamentos e cuidados de enfermagem — aba própria no prontuário, com CRUD.
- **RF17:** ✅ Emissão de relatórios e atestados (comparecimento e afastamento, com PDF gerado sob demanda).
- **RF18:** ✅ Histórico de atendimentos consolidado — `/api/prontuario/pacientes/{uuid}/historico` reúne a linha do tempo clínica do paciente, exibida na aba Histórico.

### **2.5 Módulo de Relatórios**
- **RF19:** ✅ Relatório de atendimentos por período/profissional.
- **RF20:** ✅ Relatório de ocupação da clínica (taxa de comparecimento e cancelamentos), com taxa de ocupação da agenda a partir dos horários de trabalho (RF05), descontadas as indisponibilidades do período (RF11).
- **RF21:** ✅ Exportação de dados em PDF/Excel (relatórios de atendimentos e de ocupação).

### **2.6 Módulo de Configuração da Clínica**
- **RF22:** ✅ Configuração da identidade da clínica pelo ADMIN (nome, CNPJ, endereço, contato, logo e rodapé dos documentos), aplicada ao cabeçalho dos atestados e relatórios em PDF e à tela de login. Editável em `/dashboard/configuracoes`, sem recompilação.

### **2.7 Módulo Financeiro (Gestão Financeira)**
Livro-caixa da clínica: cada movimentação é um **lançamento** de entrada ou saída, atribuído a um profissional ou à clínica como um todo.

- **RF23:** ✅ Cadastro de lançamento financeiro pelo ADMIN, com os campos:
  - **Tipo:** Entrada ou Saída.
  - **Descrição:** texto livre, obrigatório (ex.: "Curativo – paciente X", "Aluguel dezembro", "DAS/Simples").
  - **Valor:** monetário, maior que zero.
  - **Data do lançamento:** data em que o dinheiro entrou ou saiu.
  - **Forma de pagamento:** Dinheiro, PIX, Cartão de crédito ou Cartão de débito.
  - **Categoria:** Aluguel, Impostos, Material, Atendimento ou Outros (lista fixa no código; categoria nova exige deploy).
  - **Vínculo:** um **profissional** específico ou **Clínica (geral)**, este último para despesas e receitas que não pertencem a ninguém (aluguel, impostos, contas de consumo).

  Tabela `lancamentos_financeiros` (V27), `POST /api/financeiro/lancamentos`. Fora deste ciclo, por decisão: status pago/pendente, parcelas, taxa da maquininha, repasse e vínculo com agendamento.
- **RF24:** ✅ Edição e exclusão de lançamentos pelo ADMIN. Ficam registrados quem criou, quem alterou por último e quando (ver RN10). A autoria sai sempre do usuário autenticado, nunca do payload.
- **RF25:** ✅ Gestão financeira completa para o ADMIN em `/dashboard/financeiro`: lista de **todos** os lançamentos, gerais e de todos os profissionais, com filtros por período, tipo, categoria, forma de pagamento e vínculo (um profissional, "Clínica (geral)" ou todos). Exibe os totais do filtro: entradas, saídas e saldo, somados no banco sobre o filtro inteiro, não sobre a página.
- **RF26:** ✅ Resumo financeiro do ADMIN no período: saldo consolidado da clínica, totais por forma de pagamento e totais por profissional, com uma linha separada para os lançamentos gerais da clínica — `GET /api/financeiro/resumo`.
- **RF27:** ✅ Financeiro do profissional no **próprio perfil**: o profissional vê **somente** os lançamentos vinculados a ele, com os mesmos filtros (período, tipo, categoria, forma de pagamento) e totais (entradas, saídas, saldo). Somente leitura — aba "Meu financeiro" em `/perfil`, via `GET /api/financeiro/meus-lancamentos`.
- **RF28:** ✅ Exportação da listagem financeira em PDF/Excel, reaproveitando a infraestrutura do RF21. O ADMIN exporta qualquer recorte; o profissional exporta apenas o próprio. No Excel o valor sai numérico e com sinal (a soma da coluna dá o saldo); recortes acima de 5000 linhas são recusados em vez de truncados.

---

---

## **3. Requisitos Não Funcionais**
### **3.1 Segurança**
- **RNF01:** 🟡 Criptografia de dados sensíveis. *Feito:* senhas com BCrypt; TLS automático com HSTS na borda (Caddy); Postgres sem porta publicada em produção. *Pendente:* cifra em repouso (disco/volume) e cifra do backup antes do envio externo.
- **RNF02:** ✅ Backup automático diário — `docker/prod/scripts/backup.sh` exporta banco **e** anexos (nesta ordem, para o pior caso ser arquivo órfão e não download quebrado), com retenção e verificação. Instalação no cron às 3h documentada em `scripts/README.md`; `restore.sh` valida (`--teste`) ou restaura (`--real`).
- **RNF03:** 🟡 Registro de logs de auditoria. *Feito:* `historico_agendamentos` (mudanças de status) e `log_notificacoes_whatsapp` (envios). *Pendente:* trilha de **acesso a prontuário** — quem leu o quê e quando, que é o que a LGPD cobra para dado sensível.

### **3.2 Usabilidade**
- **RNF04:** ✅ Interface intuitiva e responsiva (desktop e mobile) — Next.js + Tailwind.
- **RNF05:** ⚪ Tempo de carregamento inferior a 3 segundos (não medido).

### **3.3 Desempenho**
- **RNF06:** ⚪ Suporte a pelo menos 100 usuários simultâneos (não testado).
- **RNF07:** 🟡 Banco otimizado para consultas rápidas — índices declarados nas migrações de todas as tabelas de consulta frequente. *Pendente:* medição sob carga real.

### **3.4 Integrações**
- **RNF08:** ❌ API para integração com sistemas de terceiros (ex.: laboratórios, planos de saúde). A API REST é documentada em OpenAPI/Swagger, mas não há contrato, autenticação por aplicação nem versionamento voltados a parceiros.
- **RNF09:** ✅ Envio automatizado de lembretes via **WhatsApp** (scheduler).

---

## **4. Regras de Negócio**
- **RN01:** ❌ Pacientes inativos há mais de 2 anos devem ser arquivados. Sem implementação — exige definir o que é "arquivar" para dado de saúde, dado que o CFM exige guarda mínima do prontuário.
- **RN02:** ✅ Consultas só podem ser canceladas com até 24h de antecedência (Administrador ignora a regra).
- **RN03:** ✅ Profissionais só podem visualizar prontuários de seus próprios pacientes.
- **RN04:** ⚪ Não se aplica — o perfil Recepcionista não existe no produto atual.
- **RN05:** ✅ Todo lançamento financeiro tem exatamente um vínculo: um profissional **ou** a clínica (geral), nunca os dois nem nenhum. O profissional vinculado precisa ter perfil Profissional. Uma coluna só (`profissional_uuid`, nula = clínica) garante o vínculo único; o perfil e o status ativo são validados no serviço.
- **RN06:** ✅ O valor é sempre positivo; o tipo (Entrada/Saída) define se ele soma ou subtrai do saldo. Garantido no banco (`CHECK (valor > 0)`) e na API.
- **RN07:** ✅ Somente o ADMIN cria, edita e exclui lançamentos. O profissional só consulta.
- **RN08:** ✅ O profissional vê apenas os lançamentos vinculados a ele. Lançamentos gerais da clínica e os de outros profissionais são visíveis só ao ADMIN. A restrição é aplicada no backend, como na RN03, e não apenas escondida na tela. A rota do profissional não aceita vínculo: ele vem sempre do token.
- **RN09:** ✅ O paciente não tem nenhum acesso ao módulo financeiro.
- **RN10:** ✅ A exclusão de lançamento é lógica: o registro sai das listagens e dos totais, mas continua no banco com autor e data da exclusão, para que o histórico financeiro possa ser auditado. Colunas `excluido_em`/`excluido_por`; `@SQLRestriction` tira os excluídos de toda consulta JPA.

---

## **5. Tecnologias**
- **Backend:** Java (Spring Boot).
- **Frontend:** Next.js (React) + Tailwind CSS.
- **Banco de Dados:** PostgreSQL (migrations Flyway).
- **Notificações:** WhatsApp Cloud API (Meta).
- **Hospedagem:** VPS única em São Paulo, executando `docker/prod/docker-compose.prod.yml` — ver `doc/DEPLOY.md`.

---

---

## **6. Modelo de Distribuição**

O produto é entregue em **modelo silo**: uma instalação por cliente, com banco e
volumes próprios. Não há discriminador de *tenant* — a tabela
`configuracao_clinica` guarda uma única linha, garantida por `CHECK (id = 1)`.

A escolha foi deliberada para o estágio atual (poucos clientes, dado de saúde):
isolamento absoluto entre clínicas, sem risco de vazamento cruzado, ao custo de
operação linear. Migrar para multi-tenant (schema por cliente, ou tabela compartilhada com RLS)
só se justifica com volume de clientes; até lá, cliente novo é instalação nova.

---

## **7. Panorama de Status**

| Categoria | ✅ | 🟡 | ❌ | ⚪ |
|---|---|---|---|---|
| Requisitos Funcionais (28) | 28 | 0 | 0 | 0 |
| Requisitos Não Funcionais (9) | 3 | 3 | 1 | 2 |
| Regras de Negócio (10) | 8 | 0 | 1 | 1 |

Os 28 requisitos funcionais estão implementados, incluindo o **módulo
financeiro** (RF23–RF28, RN05–RN10; ver `doc/PLANO_MODULO_FINANCEIRO.md`). Das
regras de negócio, só a RN01 (arquivamento de pacientes) segue pendente. As
demais pendências são não funcionais e concentram-se em três frentes:

1. **RNF01 / RNF03 — LGPD.** Cifra em repouso e trilha de acesso ao prontuário
   são o que falta para uma postura defensável com dado sensível.
2. **RNF05 / RNF06 — desempenho.** Nunca medidos; nenhum teste de carga foi feito.
3. **RNF08 — integrações.** Sem demanda concreta até aqui.

> ⚪ = não avaliado. Este panorama reflete a verificação feita diretamente no
> código; ao alterar um status, confirme no repositório em vez de estimar.
