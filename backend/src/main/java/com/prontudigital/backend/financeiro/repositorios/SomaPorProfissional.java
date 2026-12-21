package com.prontudigital.backend.financeiro.repositorios;

import com.prontudigital.backend.financeiro.enums.TipoLancamento;

import java.math.BigDecimal;
import java.util.UUID;

/** Linha de agregacao: total de um tipo para um vinculo. {@code profissionalUuid} nulo = Clinica (geral). */
public record SomaPorProfissional(UUID profissionalUuid, TipoLancamento tipo, BigDecimal total) {}
