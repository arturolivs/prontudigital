package com.prontudigital.backend.financeiro.repositorios;

import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lancamentos financeiros. Toda consulta JPA ja ignora os excluidos, pelo
 * {@code @SQLRestriction} da entidade — inclusive as somas abaixo (RN10).
 *
 * <p>Todas as consultas filtradas compartilham {@link #FILTRO}, para que a
 * lista, os totais e o resumo nunca discordem sobre quais linhas entram.
 * O vinculo chega em dois parametros: {@code somenteClinica} (apenas os
 * lancamentos sem profissional) e {@code profissionalUuid} (apenas os dele).
 */
@Repository
public interface LancamentoFinanceiroRepository extends JpaRepository<LancamentoFinanceiro, Long> {

    String FILTRO = """
             WHERE l.dataLancamento BETWEEN :inicio AND :fim
             AND (:tipo IS NULL OR l.tipo = :tipo)
             AND (:categoria IS NULL OR l.categoria = :categoria)
             AND (:formaPagamento IS NULL OR l.formaPagamento = :formaPagamento)
             AND (:somenteClinica = false OR l.profissionalUuid IS NULL)
             AND (:profissionalUuid IS NULL OR l.profissionalUuid = :profissionalUuid)
            """;

    Optional<LancamentoFinanceiro> findByUuid(UUID uuid);

    /** RF25/RF27 — pagina do filtro, do lancamento mais recente para o mais antigo. */
    @Query(value = "SELECT l FROM LancamentoFinanceiro l" + FILTRO
                    + " ORDER BY l.dataLancamento DESC, l.id DESC",
            countQuery = "SELECT COUNT(l) FROM LancamentoFinanceiro l" + FILTRO)
    Page<LancamentoFinanceiro> buscar(
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim,
            @Param("tipo") TipoLancamento tipo,
            @Param("categoria") CategoriaLancamento categoria,
            @Param("formaPagamento") FormaPagamento formaPagamento,
            @Param("somenteClinica") boolean somenteClinica,
            @Param("profissionalUuid") UUID profissionalUuid,
            Pageable pageable);

    /**
     * Soma por tipo sobre o filtro inteiro, nao sobre a pagina exibida.
     * No maximo duas linhas: ENTRADA e SAIDA.
     */
    @Query("SELECT new com.prontudigital.backend.financeiro.repositorios.SomaPorTipo("
            + "l.tipo, SUM(l.valor)) FROM LancamentoFinanceiro l" + FILTRO
            + " GROUP BY l.tipo")
    List<SomaPorTipo> somarPorTipo(
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim,
            @Param("tipo") TipoLancamento tipo,
            @Param("categoria") CategoriaLancamento categoria,
            @Param("formaPagamento") FormaPagamento formaPagamento,
            @Param("somenteClinica") boolean somenteClinica,
            @Param("profissionalUuid") UUID profissionalUuid);

    /** RF26 — soma por forma de pagamento e tipo. */
    @Query("SELECT new com.prontudigital.backend.financeiro.repositorios.SomaPorForma("
            + "l.formaPagamento, l.tipo, SUM(l.valor)) FROM LancamentoFinanceiro l" + FILTRO
            + " GROUP BY l.formaPagamento, l.tipo")
    List<SomaPorForma> somarPorFormaPagamento(
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim,
            @Param("tipo") TipoLancamento tipo,
            @Param("categoria") CategoriaLancamento categoria,
            @Param("formaPagamento") FormaPagamento formaPagamento,
            @Param("somenteClinica") boolean somenteClinica,
            @Param("profissionalUuid") UUID profissionalUuid);

    /** RF26 — soma por profissional e tipo; profissionalUuid nulo = Clinica (geral). */
    @Query("SELECT new com.prontudigital.backend.financeiro.repositorios.SomaPorProfissional("
            + "l.profissionalUuid, l.tipo, SUM(l.valor)) FROM LancamentoFinanceiro l" + FILTRO
            + " GROUP BY l.profissionalUuid, l.tipo")
    List<SomaPorProfissional> somarPorProfissional(
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim,
            @Param("tipo") TipoLancamento tipo,
            @Param("categoria") CategoriaLancamento categoria,
            @Param("formaPagamento") FormaPagamento formaPagamento,
            @Param("somenteClinica") boolean somenteClinica,
            @Param("profissionalUuid") UUID profissionalUuid);
}
