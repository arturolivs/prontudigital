package com.prontudigital.backend.financeiro.entidades;

import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Lancamento do livro-caixa da clinica (RF23).
 *
 * <p>{@code profissionalUuid} nulo significa "Clinica (geral)": com uma coluna
 * so, o lancamento tem exatamente um vinculo por construcao (RN05).
 *
 * <p>A exclusao e logica (RN10). O {@link SQLRestriction} tira os excluidos de
 * toda consulta JPA, inclusive {@code findById}, sem filtro manual — e por
 * isso mesmo uma futura tela de auditoria precisa de consulta nativa propria.
 *
 * <p>Os {@link Check} repetem os da migracao V27 para que o banco H2 dos
 * testes, gerado a partir das entidades, recuse os mesmos dados que o
 * PostgreSQL de producao.
 */
@Entity
@Table(name = "lancamentos_financeiros")
@SQLRestriction("excluido_em IS NULL")
@Check(name = "chk_lancamento_valor_positivo", constraints = "valor > 0")
@Check(name = "chk_lancamento_exclusao_completa",
        constraints = "(excluido_em IS NULL) = (excluido_por IS NULL)")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LancamentoFinanceiro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", unique = true, nullable = false, updatable = false)
    @Builder.Default
    private UUID uuid = UUID.randomUUID();

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 10)
    private TipoLancamento tipo;

    @Enumerated(EnumType.STRING)
    @Column(name = "categoria", nullable = false, length = 20)
    private CategoriaLancamento categoria;

    @Column(name = "descricao", nullable = false, length = 255)
    private String descricao;

    @Column(name = "valor", nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "data_lancamento", nullable = false)
    private LocalDate dataLancamento;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", nullable = false, length = 20)
    private FormaPagamento formaPagamento;

    /** Nulo = Clinica (geral). */
    @Column(name = "profissional_uuid")
    private UUID profissionalUuid;

    @Column(name = "criado_por", nullable = false, updatable = false)
    private UUID criadoPor;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_por")
    private UUID atualizadoPor;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    @Column(name = "excluido_por")
    private UUID excluidoPor;

    @Column(name = "excluido_em")
    private LocalDateTime excluidoEm;

    /** Verdadeiro quando o lancamento e da clinica, sem profissional. */
    public boolean isDaClinica() {
        return profissionalUuid == null;
    }

    /** Marca a exclusao logica (RN10). Autor e momento andam juntos. */
    public void excluir(UUID autor, LocalDateTime momento) {
        this.excluidoPor = autor;
        this.excluidoEm = momento;
    }
}
