package com.prontudigital.backend.financeiro.enums;

/**
 * Categoria do lancamento. Lista fixa por decisao do produto: uma categoria
 * nova exige deploy, e isso e aceitavel enquanto a lista for curta.
 */
public enum CategoriaLancamento {

    ALUGUEL,

    IMPOSTOS,

    MATERIAL,

    ATENDIMENTO,

    OUTROS
}
