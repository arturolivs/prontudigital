package com.prontudigital.backend.financeiro.enums;

import java.math.BigDecimal;

/**
 * Direcao do dinheiro (RN06): o valor do lancamento e sempre positivo e o
 * tipo decide se ele soma ou subtrai do saldo.
 */
public enum TipoLancamento {

    ENTRADA,

    SAIDA;

    /** Valor com o sinal que o tipo da ao saldo. */
    public BigDecimal comSinal(BigDecimal valor) {
        return this == SAIDA ? valor.negate() : valor;
    }
}
