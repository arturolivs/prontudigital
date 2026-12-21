-- =============================================================
-- V27 - Lancamentos financeiros: livro-caixa da clinica (RF23-RF28)
--
-- Cada linha e uma entrada ou saida de dinheiro, atribuida a um
-- profissional ou a clinica como um todo.
--
-- Migracao so aditiva: tabela nova, nenhum dado existente e tocado.
-- =============================================================

CREATE TABLE lancamentos_financeiros (
    id                 BIGSERIAL     PRIMARY KEY,
    uuid               UUID          DEFAULT gen_random_uuid() UNIQUE NOT NULL,

    -- ENTRADA | SAIDA. O valor e sempre positivo; o tipo define o sinal (RN06).
    tipo               VARCHAR(10)   NOT NULL,

    -- ALUGUEL | IMPOSTOS | MATERIAL | ATENDIMENTO | OUTROS
    categoria          VARCHAR(20)   NOT NULL,

    descricao          VARCHAR(255)  NOT NULL,

    -- NUMERIC, nunca ponto flutuante: dinheiro nao pode perder centavos.
    valor              NUMERIC(12,2) NOT NULL,

    -- Data em que o dinheiro entrou ou saiu. DATE, sem fuso: os filtros
    -- usam a data local da clinica.
    data_lancamento    DATE          NOT NULL,

    -- DINHEIRO | PIX | CARTAO_CREDITO | CARTAO_DEBITO
    forma_pagamento    VARCHAR(20)   NOT NULL,

    -- Vinculo (RN05): o profissional, ou NULO para "Clinica (geral)".
    -- Uma coluna so garante "exatamente um vinculo" por construcao.
    -- Sem FK, como profissional_uuid em agendamentos: o historico
    -- financeiro nao pode impedir nem ser apagado junto com o usuario.
    profissional_uuid  UUID,

    -- Auditoria (RF24). Sempre o usuario autenticado, nunca o payload.
    criado_por         UUID          NOT NULL,
    criado_em          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_por     UUID,
    atualizado_em      TIMESTAMP,

    -- Exclusao logica (RN10): o registro sai das listagens e dos totais,
    -- mas fica no banco com autor e data da exclusao.
    excluido_por       UUID,
    excluido_em        TIMESTAMP,

    CONSTRAINT chk_lancamento_tipo
        CHECK (tipo IN ('ENTRADA', 'SAIDA')),

    CONSTRAINT chk_lancamento_categoria
        CHECK (categoria IN ('ALUGUEL', 'IMPOSTOS', 'MATERIAL', 'ATENDIMENTO', 'OUTROS')),

    CONSTRAINT chk_lancamento_forma_pagamento
        CHECK (forma_pagamento IN ('DINHEIRO', 'PIX', 'CARTAO_CREDITO', 'CARTAO_DEBITO')),

    CONSTRAINT chk_lancamento_valor_positivo
        CHECK (valor > 0),

    -- Quem excluiu e quando andam juntos: um sem o outro e auditoria quebrada.
    CONSTRAINT chk_lancamento_exclusao_completa
        CHECK ((excluido_em IS NULL) = (excluido_por IS NULL))
);

-- Indices parciais: as consultas do modulo so enxergam o que nao foi excluido.
CREATE INDEX idx_lancamentos_data
    ON lancamentos_financeiros (data_lancamento)
    WHERE excluido_em IS NULL;

CREATE INDEX idx_lancamentos_profissional_data
    ON lancamentos_financeiros (profissional_uuid, data_lancamento)
    WHERE excluido_em IS NULL;
