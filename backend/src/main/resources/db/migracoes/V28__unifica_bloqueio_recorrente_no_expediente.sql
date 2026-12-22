-- =============================================================
-- V28 - Bloqueio recorrente absorvido pelo horario de trabalho
--
-- Expediente (horarios_trabalho, RF05) e bloqueio recorrente
-- (bloqueios_recorrentes, V13) descreviam a mesma coisa — a
-- semana-padrao do profissional — por lados opostos: um dizia
-- quando ele atende, o outro quando nao atende. Tudo o que o
-- bloqueio expressava cabe no expediente, que aceita varias
-- janelas por dia: "08-18 com almoco 12-13" vira as janelas
-- 08-12 e 13-18.
--
-- A partir daqui:
--   horarios_trabalho  -> semana-padrao (unica regra semanal)
--   bloqueios_horario  -> excecoes com data (ferias, folga, urgencia)
--
-- Conversao, por profissional e dia da semana:
--
--   expediente novo = expediente atual - bloqueios recorrentes
--
-- feita com multirange (PostgreSQL 14+): cada janela vira um
-- tsrange numa data fixa, e o operador "-" recorta. Os intervalos
-- sao meio-abertos [inicio, fim), a mesma convencao do backend.
--
-- Profissional SEM nenhum expediente e COM bloqueio recorrente:
-- hoje ele pode ser agendado a qualquer hora, menos nos bloqueios.
-- Para manter isso sem a tabela de bloqueios, ganha expediente de
-- dia inteiro (00:00-23:59:59) nos sete dias, ja recortado pelos
-- bloqueios. 23:59:59 e nao 24:00 porque o LocalTime do Java nao
-- representa 24:00.
--
-- Limite conhecido: se os bloqueios cobrissem TODO o expediente de
-- um profissional em TODOS os dias, ele ficaria sem janela nenhuma,
-- e "sem expediente" significa "agenda livre". As telas recusavam
-- esse cadastro (ExpedienteEfetivo.cobreTudo), entao o caso nao
-- deve existir; se existir, basta cadastrar o expediente de novo.
-- =============================================================

-- Um comando so: os CTEs leem o banco como estava antes do DELETE e do
-- INSERT (mesmo snapshot), entao o calculo nao enxerga a propria troca e
-- nao depende de tabela temporaria nem de como a transacao e aberta.
WITH
afetados AS (
    SELECT DISTINCT profissional_uuid
    FROM bloqueios_recorrentes
    WHERE ativo
),
sem_expediente AS (
    SELECT a.profissional_uuid
    FROM afetados a
    WHERE NOT EXISTS (
        SELECT 1 FROM horarios_trabalho h
        WHERE h.profissional_uuid = a.profissional_uuid AND h.ativo
    )
),
expediente AS (
    -- expediente que ja existe, dos profissionais com bloqueio
    SELECT h.profissional_uuid,
           h.dia_semana,
           range_agg(tsrange(DATE '2000-01-01' + h.hora_inicio,
                             DATE '2000-01-01' + h.hora_fim)) AS janelas
    FROM horarios_trabalho h
    JOIN afetados a ON a.profissional_uuid = h.profissional_uuid
    WHERE h.ativo
    GROUP BY h.profissional_uuid, h.dia_semana

    UNION ALL

    -- dia inteiro, para quem nunca definiu expediente
    SELECT s.profissional_uuid,
           d.dia_semana,
           tsmultirange(tsrange(DATE '2000-01-01' + TIME '00:00',
                                DATE '2000-01-01' + TIME '23:59:59'))
    FROM sem_expediente s
    CROSS JOIN generate_series(1, 7) AS d(dia_semana)
),
bloqueios AS (
    SELECT profissional_uuid,
           dia_semana,
           range_agg(tsrange(DATE '2000-01-01' + hora_inicio,
                             DATE '2000-01-01' + hora_fim)) AS janelas
    FROM bloqueios_recorrentes
    WHERE ativo
    GROUP BY profissional_uuid, dia_semana
),
novo AS (
    SELECT e.profissional_uuid,
           e.dia_semana,
           lower(j)::time AS hora_inicio,
           upper(j)::time AS hora_fim
    FROM expediente e
    LEFT JOIN bloqueios b
           ON b.profissional_uuid = e.profissional_uuid
          AND b.dia_semana = e.dia_semana
    CROSS JOIN LATERAL unnest(
        e.janelas - COALESCE(b.janelas, '{}'::tsmultirange)
    ) AS j
),
-- Troca o expediente ativo de quem tinha bloqueio pelo recortado.
-- Janelas inativas ficam como estao: nao entram na agenda.
apagados AS (
    DELETE FROM horarios_trabalho h
    WHERE h.ativo
      AND h.profissional_uuid IN (SELECT profissional_uuid FROM afetados)
)
INSERT INTO horarios_trabalho (profissional_uuid, dia_semana, hora_inicio, hora_fim, ativo)
SELECT profissional_uuid, dia_semana, hora_inicio, hora_fim, TRUE
FROM novo;

DROP TABLE bloqueios_recorrentes;
