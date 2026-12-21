package com.prontudigital.backend.financeiro.dto;

import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** RF26 — resumo financeiro do ADMIN no periodo. */
@Schema(description = "Resumo do periodo: consolidado, por forma de pagamento e por vinculo")
public record ResumoFinanceiroDTO(
        LocalDate inicio,
        LocalDate fim,

        @Schema(description = "Saldo consolidado da clinica no recorte")
        TotaisFinanceirosDTO consolidado,

        @Schema(description = "Uma linha por forma de pagamento, inclusive as zeradas")
        List<PorFormaPagamento> porFormaPagamento,

        @Schema(description = "Primeiro a Clinica (geral), sempre presente; depois os "
                + "profissionais com lancamento no recorte, por nome")
        List<PorVinculo> porVinculo) {

    public record PorFormaPagamento(FormaPagamento formaPagamento, TotaisFinanceirosDTO totais) {}

    public record PorVinculo(
            @Schema(description = "Nulo na linha da Clinica (geral)")
            UUID profissionalUuid,
            String nome,
            boolean clinica,
            TotaisFinanceirosDTO totais) {}
}
