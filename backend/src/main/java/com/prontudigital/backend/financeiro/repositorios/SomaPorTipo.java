package com.prontudigital.backend.financeiro.repositorios;

import com.prontudigital.backend.financeiro.enums.TipoLancamento;

import java.math.BigDecimal;

/** Linha de agregacao: total de um tipo de lancamento. */
public record SomaPorTipo(TipoLancamento tipo, BigDecimal total) {}
