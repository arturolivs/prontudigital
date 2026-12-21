package com.prontudigital.backend.financeiro.servicos;

import com.prontudigital.backend.financeiro.dto.ExtratoFinanceiro;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.dto.ListagemFinanceiraDTO;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/** Consultas, totais e resumo do modulo financeiro (RF25-RF27). */
public interface ConsultaFinanceiraService {

    /** RF25 — qualquer recorte; so ADMIN (restrito no controller). */
    ListagemFinanceiraDTO listar(FiltroLancamentos filtro, Pageable pageable);

    /** RF26 — resumo do recorte; so ADMIN (restrito no controller). */
    ResumoFinanceiroDTO resumir(FiltroLancamentos filtro);

    /**
     * RF28 — todas as linhas do recorte, sem paginacao, para exportar. Recusa
     * (422) recortes acima do limite em vez de gerar um arquivo truncado.
     * O escopo e o do proprio filtro: para o profissional, use
     * {@link FiltroLancamentos#doProfissional}.
     */
    ExtratoFinanceiro extrato(FiltroLancamentos filtro);

    /**
     * RF27/RN08 — lancamentos do profissional autenticado. Nao recebe vinculo:
     * o profissional vem sempre do token.
     */
    ListagemFinanceiraDTO listarMeus(LocalDate inicio, LocalDate fim, TipoLancamento tipo,
                                     CategoriaLancamento categoria, FormaPagamento formaPagamento,
                                     Pageable pageable);
}
