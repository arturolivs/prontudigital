package com.prontudigital.backend.financeiro.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Schema(description = "Totais de um recorte: entradas, saidas e saldo (entradas - saidas)")
public record TotaisFinanceirosDTO(BigDecimal entradas, BigDecimal saidas, BigDecimal saldo) {

    public static final TotaisFinanceirosDTO ZERO = de(BigDecimal.ZERO, BigDecimal.ZERO);

    public static TotaisFinanceirosDTO de(BigDecimal entradas, BigDecimal saidas) {
        BigDecimal e = escala(entradas);
        BigDecimal s = escala(saidas);
        return new TotaisFinanceirosDTO(e, s, e.subtract(s));
    }

    /** Duas casas sempre, para o JSON nao alternar entre 10 e 10.00. */
    private static BigDecimal escala(BigDecimal valor) {
        return (valor == null ? BigDecimal.ZERO : valor).setScale(2, RoundingMode.UNNECESSARY);
    }
}
