package com.prontudigital.backend.financeiro.dto;

import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Lancamento financeiro (RF23/RF24)")
@Builder
public record LancamentoFinanceiroResponseDTO(

        UUID uuid,

        TipoLancamento tipo,

        CategoriaLancamento categoria,

        String descricao,

        BigDecimal valor,

        LocalDate dataLancamento,

        FormaPagamento formaPagamento,

        @Schema(description = "Nulo quando o lancamento e da Clinica (geral)")
        UUID profissionalUuid,

        @Schema(description = "Nulo quando o lancamento e da Clinica (geral)")
        String nomeProfissional,

        UUID criadoPor,

        String nomeCriadoPor,

        LocalDateTime criadoEm,

        UUID atualizadoPor,

        String nomeAtualizadoPor,

        LocalDateTime atualizadoEm

) {}
