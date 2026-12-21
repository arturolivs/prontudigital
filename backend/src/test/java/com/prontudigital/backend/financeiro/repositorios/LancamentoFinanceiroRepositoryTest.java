package com.prontudigital.backend.financeiro.repositorios;

import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Garantias do banco para o lancamento (RN06, RN10).
 *
 * <p>Roda no H2 dos testes, com o esquema gerado das entidades. Os CHECKs da
 * entidade espelham os da migracao V27; a migracao em si e validada contra o
 * PostgreSQL no deploy.
 */
@DataJpaTest
@ActiveProfiles("test")
@DisplayName("LancamentoFinanceiroRepository - restricoes do banco")
class LancamentoFinanceiroRepositoryTest {

    @Autowired private LancamentoFinanceiroRepository repository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestEntityManager entityManager;

    private static LancamentoFinanceiro lancamento(BigDecimal valor) {
        return LancamentoFinanceiro.builder()
                .tipo(TipoLancamento.ENTRADA)
                .categoria(CategoriaLancamento.ATENDIMENTO)
                .descricao("Curativo")
                .valor(valor)
                .dataLancamento(LocalDate.of(2026, 12, 10))
                .formaPagamento(FormaPagamento.PIX)
                .criadoPor(UUID.randomUUID())
                .build();
    }

    /** Insercao direta, sem passar pelos enums, para testar o CHECK do banco. */
    private void inserirCru(String tipo, String valor) {
        jdbc.update("""
                INSERT INTO lancamentos_financeiros
                    (uuid, tipo, categoria, descricao, valor, data_lancamento,
                     forma_pagamento, criado_por, criado_em)
                VALUES (?, ?, 'OUTROS', 'x', CAST(? AS NUMERIC(12,2)), DATE '2026-12-10',
                        'PIX', ?, CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), tipo, valor, UUID.randomUUID());
    }

    @Test
    @DisplayName("aceita um lancamento valido e preserva os centavos")
    void aceitaValido() {
        LancamentoFinanceiro salvo = repository.saveAndFlush(lancamento(new BigDecimal("0.01")));

        LancamentoFinanceiro lido = repository.findByUuid(salvo.getUuid()).orElseThrow();
        assertEquals(0, new BigDecimal("0.01").compareTo(lido.getValor()));
    }

    @Test
    @DisplayName("RN06: recusa valor zero")
    void recusaValorZero() {
        assertThrows(DataIntegrityViolationException.class, () -> inserirCru("ENTRADA", "0"));
    }

    @Test
    @DisplayName("RN06: recusa valor negativo")
    void recusaValorNegativo() {
        assertThrows(DataIntegrityViolationException.class, () -> inserirCru("SAIDA", "-10.00"));
    }

    @Test
    @DisplayName("recusa tipo fora de ENTRADA/SAIDA")
    void recusaTipoInvalido() {
        assertThrows(DataIntegrityViolationException.class, () -> inserirCru("ESTORNO", "10.00"));
    }

    @Test
    @DisplayName("RN10: recusa exclusao sem autor")
    void recusaExclusaoIncompleta() {
        LancamentoFinanceiro salvo = repository.saveAndFlush(lancamento(BigDecimal.TEN));

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE lancamentos_financeiros SET excluido_em = CURRENT_TIMESTAMP WHERE id = ?",
                salvo.getId()));
    }

    @Test
    @DisplayName("RN10: o excluido some das consultas JPA, mas continua no banco")
    void exclusaoLogica() {
        LancamentoFinanceiro salvo = repository.saveAndFlush(lancamento(BigDecimal.TEN));
        UUID autor = UUID.randomUUID();

        salvo.excluir(autor, LocalDateTime.of(2026, 12, 11, 10, 0));
        repository.saveAndFlush(salvo);
        // Sem isso o findById responde do cache da sessao, que nao passa pelo
        // @SQLRestriction. Em producao cada requisicao tem sessao propria.
        entityManager.clear();

        assertTrue(repository.findByUuid(salvo.getUuid()).isEmpty());
        assertTrue(repository.findById(salvo.getId()).isEmpty());
        assertEquals(0, repository.count());

        Integer noBanco = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamentos_financeiros WHERE id = ? AND excluido_por = ?",
                Integer.class, salvo.getId(), autor);
        assertEquals(1, noBanco);
    }
}
