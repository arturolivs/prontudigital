package com.prontudigital.backend.financeiro.repositorios;

import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;

import java.math.BigDecimal;

/** Linha de agregacao: total de um tipo numa forma de pagamento. */
public record SomaPorForma(FormaPagamento formaPagamento, TipoLancamento tipo, BigDecimal total) {}
