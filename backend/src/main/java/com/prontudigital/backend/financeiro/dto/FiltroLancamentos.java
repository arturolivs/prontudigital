package com.prontudigital.backend.financeiro.dto;

import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.excecoes.LancamentoInvalidoException;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Recorte das consultas financeiras (RF25-RF27). Periodo obrigatorio; os
 * demais campos nulos significam "sem filtro".
 *
 * <p>O vinculo e representado por {@code somenteClinica} e
 * {@code profissionalUuid}, nunca os dois ao mesmo tempo. So se constroi por
 * {@link #doAdmin} e {@link #doProfissional}: o segundo e a unica forma de o
 * profissional consultar, e fixa o vinculo nele mesmo (RN08).
 */
public record FiltroLancamentos(
        LocalDate inicio,
        LocalDate fim,
        TipoLancamento tipo,
        CategoriaLancamento categoria,
        FormaPagamento formaPagamento,
        boolean somenteClinica,
        UUID profissionalUuid) {

    public static final String VINCULO_TODOS = "TODOS";
    public static final String VINCULO_CLINICA = "CLINICA";

    public FiltroLancamentos {
        if (inicio == null || fim == null) {
            throw new LancamentoInvalidoException(Mensagens.get("financeiro.filtro.periodo-obrigatorio"));
        }
        if (fim.isBefore(inicio)) {
            throw new LancamentoInvalidoException(Mensagens.get("financeiro.filtro.periodo-invertido"));
        }
    }

    /**
     * Recorte do ADMIN. {@code vinculo}: ausente ou TODOS, CLINICA, ou o uuid
     * de um profissional.
     */
    public static FiltroLancamentos doAdmin(LocalDate inicio, LocalDate fim, TipoLancamento tipo,
                                            CategoriaLancamento categoria, FormaPagamento formaPagamento,
                                            String vinculo) {
        if (vinculo == null || vinculo.isBlank() || VINCULO_TODOS.equalsIgnoreCase(vinculo.trim())) {
            return new FiltroLancamentos(inicio, fim, tipo, categoria, formaPagamento, false, null);
        }
        if (VINCULO_CLINICA.equalsIgnoreCase(vinculo.trim())) {
            return new FiltroLancamentos(inicio, fim, tipo, categoria, formaPagamento, true, null);
        }
        try {
            UUID profissional = UUID.fromString(vinculo.trim());
            return new FiltroLancamentos(inicio, fim, tipo, categoria, formaPagamento, false, profissional);
        } catch (IllegalArgumentException e) {
            throw new LancamentoInvalidoException(Mensagens.get("financeiro.filtro.vinculo-invalido"));
        }
    }

    /** Recorte do profissional: o vinculo e sempre ele mesmo, vindo do token (RN08). */
    public static FiltroLancamentos doProfissional(LocalDate inicio, LocalDate fim, TipoLancamento tipo,
                                                   CategoriaLancamento categoria, FormaPagamento formaPagamento,
                                                   UUID profissionalAutenticado) {
        if (profissionalAutenticado == null) {
            throw new IllegalArgumentException("profissionalAutenticado e obrigatorio");
        }
        return new FiltroLancamentos(inicio, fim, tipo, categoria, formaPagamento, false, profissionalAutenticado);
    }
}
