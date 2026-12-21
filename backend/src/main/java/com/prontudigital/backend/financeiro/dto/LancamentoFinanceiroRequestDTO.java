package com.prontudigital.backend.financeiro.dto;

import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Criacao e edicao de lancamento (RF23/RF24). Os campos de auditoria nao
 * existem aqui de proposito: saem sempre do usuario autenticado.
 */
@Schema(description = "Dados de um lancamento financeiro (RF23)")
@Builder
public record LancamentoFinanceiroRequestDTO(

        @Schema(description = "ENTRADA ou SAIDA")
        @NotNull(message = "Informe o tipo do lancamento")
        TipoLancamento tipo,

        @Schema(description = "ALUGUEL, IMPOSTOS, MATERIAL, ATENDIMENTO ou OUTROS")
        @NotNull(message = "Informe a categoria do lancamento")
        CategoriaLancamento categoria,

        @Schema(description = "Descricao livre", example = "Aluguel dezembro")
        @NotBlank(message = "Informe a descricao do lancamento")
        @Size(max = 255, message = "A descricao deve ter no maximo 255 caracteres")
        String descricao,

        @Schema(description = "Valor positivo; o tipo define se soma ou subtrai (RN06)",
                example = "150.00")
        @NotNull(message = "Informe o valor do lancamento")
        @DecimalMin(value = "0.01", message = "O valor deve ser maior que zero")
        @Digits(integer = 10, fraction = 2,
                message = "O valor deve ter no maximo 10 digitos inteiros e 2 decimais")
        BigDecimal valor,

        @Schema(description = "Data em que o dinheiro entrou ou saiu", example = "2026-12-11")
        @NotNull(message = "Informe a data do lancamento")
        LocalDate dataLancamento,

        @Schema(description = "DINHEIRO, PIX, CARTAO_CREDITO ou CARTAO_DEBITO")
        @NotNull(message = "Informe a forma de pagamento")
        FormaPagamento formaPagamento,

        @Schema(description = "Profissional vinculado; ausente = Clinica (geral) (RN05)")
        UUID profissionalUuid

) {}
