package com.prontudigital.backend.financeiro.repositorios;

import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Lancamentos financeiros. Toda consulta JPA ja ignora os excluidos, pelo
 * {@code @SQLRestriction} da entidade.
 */
@Repository
public interface LancamentoFinanceiroRepository extends JpaRepository<LancamentoFinanceiro, Long> {

    Optional<LancamentoFinanceiro> findByUuid(UUID uuid);
}
