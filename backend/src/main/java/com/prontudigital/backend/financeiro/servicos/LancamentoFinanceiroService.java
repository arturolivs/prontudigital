package com.prontudigital.backend.financeiro.servicos;

import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;

import java.util.UUID;

/**
 * Cadastro de lancamentos financeiros (RF23/RF24). Exclusivo do ADMIN (RN07):
 * o controller restringe o acesso e o servico nao repete a checagem.
 */
public interface LancamentoFinanceiroService {

    LancamentoFinanceiroResponseDTO criar(LancamentoFinanceiroRequestDTO request);

    LancamentoFinanceiroResponseDTO atualizar(UUID uuid, LancamentoFinanceiroRequestDTO request);

    /** Exclusao logica (RN10). */
    void excluir(UUID uuid);

    LancamentoFinanceiroResponseDTO buscar(UUID uuid);
}
