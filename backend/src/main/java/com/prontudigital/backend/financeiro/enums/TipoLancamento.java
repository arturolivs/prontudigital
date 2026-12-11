package com.prontudigital.backend.financeiro.enums;

import java.math.BigDecimal;

/**
 * Direcao do dinheiro (RN06): o valor do lancamento e sempre positivo e o
 * tipo decide se ele soma ou subtrai do saldo.
 */
public enum TipoLancamento {

    ENTRADA("Entrada"),

    SAIDA("Saída");

    private final String rotulo;

    TipoLancamento(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Nome para documentos (PDF/Excel). O JSON continua usando name(). */
    public String rotulo() {
        return rotulo;
    }

    /** Valor com o sinal que o tipo da ao saldo. */
    public BigDecimal comSinal(BigDecimal valor) {
        return this == SAIDA ? valor.negate() : valor;
    }
}
