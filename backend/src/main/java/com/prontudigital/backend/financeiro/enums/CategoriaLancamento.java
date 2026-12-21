package com.prontudigital.backend.financeiro.enums;

/**
 * Categoria do lancamento. Lista fixa por decisao do produto: uma categoria
 * nova exige deploy, e isso e aceitavel enquanto a lista for curta.
 */
public enum CategoriaLancamento {

    ALUGUEL("Aluguel"),

    IMPOSTOS("Impostos"),

    MATERIAL("Material"),

    ATENDIMENTO("Atendimento"),

    OUTROS("Outros");

    private final String rotulo;

    CategoriaLancamento(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Nome para documentos (PDF/Excel). O JSON continua usando name(). */
    public String rotulo() {
        return rotulo;
    }
}
