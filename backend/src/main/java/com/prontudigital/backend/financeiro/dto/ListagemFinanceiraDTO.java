package com.prontudigital.backend.financeiro.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Pagina de lancamentos mais os totais do filtro inteiro (RF25/RF27).
 *
 * <p>Os campos de paginacao seguem o formato que o frontend ja consome
 * ({@code PageResponse}); {@code totais} cobre todas as paginas, nao so esta.
 */
@Schema(description = "Lancamentos paginados e totais do filtro")
public record ListagemFinanceiraDTO(
        List<LancamentoFinanceiroResponseDTO> content,
        int totalPages,
        long totalElements,
        int number,
        int size,
        boolean first,
        boolean last,
        TotaisFinanceirosDTO totais) {

    public static ListagemFinanceiraDTO de(Page<LancamentoFinanceiroResponseDTO> pagina,
                                           TotaisFinanceirosDTO totais) {
        return new ListagemFinanceiraDTO(
                pagina.getContent(),
                pagina.getTotalPages(),
                pagina.getTotalElements(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.isFirst(),
                pagina.isLast(),
                totais);
    }
}
