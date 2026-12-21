package com.prontudigital.backend.financeiro.servicos;

import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;

import java.time.LocalDate;

/** RF28 — exportacao da listagem financeira em PDF/Excel. */
public interface ExportacaoFinanceiraService {

    /** ADMIN: qualquer recorte (restrito no controller). */
    ArquivoGerado exportar(FiltroLancamentos filtro, FormatoExportacao formato);

    /** PROFISSIONAL: so os proprios lancamentos; o vinculo vem do token (RN08). */
    ArquivoGerado exportarMeus(LocalDate inicio, LocalDate fim, TipoLancamento tipo,
                               CategoriaLancamento categoria, FormaPagamento formaPagamento,
                               FormatoExportacao formato);
}
