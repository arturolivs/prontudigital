package com.prontudigital.backend.financeiro.dto;

import java.util.List;

/**
 * Todas as linhas de um recorte, sem paginacao, e os totais — o que a
 * exportacao (RF28) poe no arquivo. Uso interno; nao e resposta de API.
 */
public record ExtratoFinanceiro(
        FiltroLancamentos filtro,
        List<LancamentoFinanceiroResponseDTO> lancamentos,
        TotaisFinanceirosDTO totais) {}
