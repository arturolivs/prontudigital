# Roadmap — Módulo Financeiro (RF23–RF28, RN05–RN10)

Plano de implementação dos requisitos da seção 2.7 de `doc/Requisitos.md`.
Cada fase vira um PR para `develop`, entregável e testável por si só. A ordem
segue as dependências: o banco vem primeiro, depois a API, depois as telas.

| Fase | Entrega | Requisitos | Tamanho | Depende de |
|---|---|---|---|---|
| 0 | Decisões em aberto fechadas | — | P | — |
| 1 | Migração + domínio `financeiro` | RN05, RN06, RN10 | M | 0 |
| 2 | API de cadastro do ADMIN | RF23, RF24, RN07 | M | 1 |
| 3 | API de consulta, totais e resumo | RF25, RF26, RF27, RN08, RN09 | M | 2 |
| 4 | Tela do ADMIN `/dashboard/financeiro` | RF23–RF26 | G | 3 |
| 5 | Aba Financeiro no perfil do profissional | RF27 | P | 3 |
| 6 | Exportação PDF/Excel | RF28 | M | 3 |
| 7 | Fechamento: docs, cobertura e deploy | — | P | 4, 5, 6 |

As fases 4, 5 e 6 podem correr em paralelo depois da 3.

---

## Fase 0 — Decisões (antes de escrever a migração)

O esquema depende delas; mudar depois custa uma migração extra.

| Decisão | Recomendação | Impacto se mudar depois |
|---|---|---|
| Quem lança? | Só ADMIN (como está na RN07) | Baixo: abrir endpoint ao profissional com escopo próprio |
| Categoria? | Incluir já, como enum ou tabela simples (Aluguel, Impostos, Material, Atendimento, Outros) | Médio: lançamentos antigos ficam sem categoria |
| Vínculo com agendamento? | Coluna `agendamento_id` opcional, sem automação por ora | Baixo |
| Status pago/pendente, parcelas, taxa da maquininha, repasse | Fora deste ciclo | — |

---

## Fase 1 — Banco e domínio

**Migração `V27__criacao_tabela_lancamentos_financeiros.sql`** (em `backend/src/main/resources/db/migracoes/`):

- `id`, `uuid` (padrão das demais tabelas).
- `tipo VARCHAR(10) NOT NULL CHECK (tipo IN ('ENTRADA','SAIDA'))`.
- `descricao VARCHAR(255) NOT NULL`.
- `valor NUMERIC(12,2) NOT NULL CHECK (valor > 0)` → **RN06** garantida no banco.
- `data_lancamento DATE NOT NULL`.
- `forma_pagamento VARCHAR(20) NOT NULL CHECK (... IN ('DINHEIRO','PIX','CARTAO_CREDITO','CARTAO_DEBITO'))`.
- `profissional_id BIGINT NULL REFERENCES usuarios(id)`: **nulo = Clínica (geral)**. Com uma coluna só, "exatamente um vínculo" (**RN05**) vale por construção.
- Auditoria: `criado_por`, `criado_em`, `atualizado_por`, `atualizado_em`.
- Exclusão lógica (**RN10**): `excluido_em TIMESTAMP NULL`, `excluido_por BIGINT NULL`.
- Índices parciais `WHERE excluido_em IS NULL` em `(data_lancamento)` e `(profissional_id, data_lancamento)`.

**Pacote `com.prontudigital.backend.financeiro`**, com o layout dos outros módulos (`entidades/`, `repositorios/`, `dto/`, `servicos/` + `servicos/impl/`, `controladores/`):

- Entidade `LancamentoFinanceiro` com `BigDecimal` para valor, enums `TipoLancamento` e `FormaPagamento` (`@Enumerated(STRING)`).
- `@SQLRestriction("excluido_em IS NULL")` para os excluídos sumirem de todas as consultas sem filtro manual.

**Pronto quando:** a migração sobe limpa num banco com dados reais (rodar sobre um dump de produção) e há um teste de repositório que confirma que os CHECKs rejeitam valor ≤ 0 e tipo inválido.

---

## Fase 2 — API de cadastro (ADMIN)

Endpoints em `FinanceiroController`, todos com `@PreAuthorize("hasRole('ADMIN')")` (**RN07**):

| Método | Rota | Função |
|---|---|---|
| POST | `/api/financeiro/lancamentos` | Criar (RF23) |
| PUT | `/api/financeiro/lancamentos/{uuid}` | Editar (RF24) |
| DELETE | `/api/financeiro/lancamentos/{uuid}` | Exclusão lógica (RF24, RN10) |
| GET | `/api/financeiro/lancamentos/{uuid}` | Detalhe |

Regras no serviço:
- `profissionalUuid` opcional; se vier, o usuário precisa existir, estar ativo e ter perfil PROFISSIONAL (**RN05**). Se não vier, o lançamento é da clínica.
- `criado_por` / `atualizado_por` / `excluido_por` saem do usuário autenticado, nunca do payload.
- Mensagens de erro novas em `messages.properties` via `Mensagens.get()`.

**Testes:** serviço (validações e auditoria) e controller (401 sem token, 403 para PROFISSIONAL e PACIENTE).

---

## Fase 3 — Consultas, totais e resumo

| Método | Rota | Perfil | Função |
|---|---|---|---|
| GET | `/api/financeiro/lancamentos` | ADMIN | Lista paginada + totais do filtro (RF25) |
| GET | `/api/financeiro/resumo` | ADMIN | Totais por forma de pagamento e por profissional, com a linha "Clínica (geral)" (RF26) |
| GET | `/api/financeiro/meus-lancamentos` | PROFISSIONAL | Lista + totais dos próprios lançamentos (RF27) |

- Filtros: `inicio`, `fim`, `tipo`, `formaPagamento`, `vinculo` (`TODOS`, `CLINICA` ou uuid do profissional).
- Totais calculados no banco (`SUM(CASE WHEN tipo='ENTRADA' ...)`), não na página carregada: precisam cobrir o filtro inteiro, não só a página exibida.
- Parâmetros opcionais nulos: usar `CAST(:param AS ...)` (problema conhecido do Postgres com parâmetro nulo).
- **RN08:** `meus-lancamentos` não aceita filtro de vínculo; o `profissional_id` vem sempre do token. É a mesma abordagem da RN03 no prontuário.
- **RN09:** nenhuma rota do módulo aceita PACIENTE.

**Testes:** o profissional A nunca recebe lançamentos do B nem da clínica; os totais batem com a soma manual; os excluídos não entram nos totais.

---

## Fase 4 — Tela do ADMIN

- `frontend-web/tipos/financeiro.ts` e `frontend-web/lib/financeiro.service.ts` (padrão de `relatorio.service.ts`).
- Página `frontend-web/app/dashboard/financeiro/` com:
  - cards de Entradas / Saídas / Saldo do filtro;
  - barra de filtros (período, tipo, forma de pagamento, vínculo com "Clínica (geral)");
  - tabela paginada com ações de editar e excluir (`ModalConfirmacao`);
  - modal de lançamento (reaproveitar `Modal` e `CampoValidado`; vínculo com `SelectAutocomplete`);
  - bloco de resumo (RF26): por forma de pagamento e por profissional.
- Máscara monetária BRL em `lib/mascaras.ts`.
- Item "Financeiro" em `components/Layout/BarraLateral.tsx`, visível só para ADMIN.

---

## Fase 5 — Financeiro do profissional

- Aba ou seção "Meu financeiro" em `frontend-web/app/perfil/`, consumindo `/meus-lancamentos`.
- Mesmos cards e filtros da fase 4, sem vínculo e **sem ações de edição**.
- Visível apenas para o perfil PROFISSIONAL.

---

## Fase 6 — Exportação (RF28)

- Seguir o padrão de `RelatorioExportacaoService` (`ArquivoGerado`, OpenPDF + POI, cabeçalho via `MarcaDocumentoProvider`).
- `GET /api/financeiro/lancamentos/exportar?formato=pdf|xlsx` (ADMIN) e `GET /api/financeiro/meus-lancamentos/exportar` (PROFISSIONAL), com os mesmos filtros e a mesma regra de escopo da fase 3.
- O arquivo traz as linhas do filtro e os totais no rodapé.
- Botões de exportar nas telas das fases 4 e 5.

---

## Fase 7 — Fechamento

- `doc/Requisitos.md`: RF23–RF28 e RN05–RN10 de ❌ para ✅ e panorama atualizado.
- Cobertura JaCoCo dos `servicos/impl` do módulo no mesmo nível dos demais.
- Deploy: a migração V27 é só aditiva (tabela nova), sem risco para os dados existentes. Ainda assim, rodar o `backup.sh` antes.
- Validar em produção com um lançamento de teste de cada forma de pagamento e excluí-lo em seguida (o que também testa a exclusão lógica).

### Situação em 11/12/2026

Fases 0 a 7 concluídas no branch `modulo-financeiro`.

- **Requisitos:** RF23–RF28 e RN05–RN10 marcados como ✅ em `doc/Requisitos.md`; README com a seção da API, a V27 e as funcionalidades.
- **Testes:** suíte do backend com 444 testes, todos passando em H2.
- **PostgreSQL:** a migração e as consultas foram validadas num PostgreSQL 16 (mesma imagem da produção). O Flyway aplicou V1–V27 do zero, o Hibernate validou o schema (`ddl-auto=validate`) e os testes de repositório e de consulta do módulo passaram contra esse banco. Os `CHECK` e os índices parciais foram conferidos no catálogo.
- **Cobertura JaCoCo:** o pacote `financeiro` tem 98% das linhas e 86% dos ramos cobertos; o projeto inteiro, 76% e 65%.
- **Frontend:** `tsc`, `eslint` e `next build` sem erros. As telas não foram exercitadas num navegador contra a API.

Pendente, no deploy:

1. Rodar o `backup.sh` e então subir a nova versão. A V27 é aplicada sozinha na partida.
2. Testar as telas no navegador: cadastro, filtros, resumo, aba "Meu financeiro" e os dois downloads.
3. Os lançamentos de teste do item acima ficam na tabela como excluídos (RN10 não apaga de fato). Lançá-los com uma descrição reconhecível, por exemplo "TESTE DEPLOY", para que uma futura auditoria os identifique.

---

## Riscos e cuidados

- **Dinheiro:** sempre `BigDecimal` / `NUMERIC`, nunca `double`. Arredondamento só na exibição.
- **Vazamento entre profissionais:** é o risco de maior impacto. O escopo é imposto no backend e tem teste específico (fase 3).
- **Fuso horário:** `data_lancamento` é `DATE`; os filtros de período usam a data local da clínica, sem conversão para UTC.
- **Excluídos:** `@SQLRestriction` esconde os registros também de consultas futuras de auditoria. Para listá-los, usar consulta nativa dedicada.
