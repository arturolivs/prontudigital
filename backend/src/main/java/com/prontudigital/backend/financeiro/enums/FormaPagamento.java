package com.prontudigital.backend.financeiro.enums;

/** Meio pelo qual o dinheiro entrou ou saiu (RF23). */
public enum FormaPagamento {

    DINHEIRO("Dinheiro"),

    PIX("PIX"),

    CARTAO_CREDITO("Cartão de crédito"),

    CARTAO_DEBITO("Cartão de débito");

    private final String rotulo;

    FormaPagamento(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Nome para documentos (PDF/Excel). O JSON continua usando name(). */
    public String rotulo() {
        return rotulo;
    }
}
