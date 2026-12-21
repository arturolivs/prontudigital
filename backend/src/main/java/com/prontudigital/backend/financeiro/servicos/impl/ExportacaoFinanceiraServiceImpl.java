package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.compartilhado.documento.PdfBuilder;
import com.prontudigital.backend.compartilhado.documento.PlanilhaBuilder;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.configuracao.servicos.MarcaDocumentoProvider;
import com.prontudigital.backend.financeiro.dto.ExtratoFinanceiro;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.dto.TotaisFinanceirosDTO;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.servicos.ConsultaFinanceiraService;
import com.prontudigital.backend.financeiro.servicos.ExportacaoFinanceiraService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RF28 — exporta o recorte financeiro em PDF e Excel.
 *
 * <p>Delega a consulta ao {@link ConsultaFinanceiraService}: escopo (RN08),
 * filtro e totais ficam num lugar so, e aqui e apenas formatacao — o mesmo
 * desenho do RF21.
 *
 * <p>No Excel o valor sai numerico e com sinal (saida negativa), para que
 * somar a coluna de o saldo. No PDF sai formatado em reais.
 */
@Service
@RequiredArgsConstructor
public class ExportacaoFinanceiraServiceImpl implements ExportacaoFinanceiraService {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final ConsultaFinanceiraService consultaService;
    private final UsuarioContexto usuarioContexto;
    private final LancamentoFinanceiroMapper mapper;
    private final MarcaDocumentoProvider marcaProvider;

    @Override
    @Transactional(readOnly = true)
    public ArquivoGerado exportar(FiltroLancamentos filtro, FormatoExportacao formato) {
        String escopo = escopoDoAdmin(filtro);
        return gerar(consultaService.extrato(filtro), escopo, true, "financeiro", formato);
    }

    @Override
    @Transactional(readOnly = true)
    public ArquivoGerado exportarMeus(LocalDate inicio, LocalDate fim, TipoLancamento tipo,
                                      CategoriaLancamento categoria, FormaPagamento formaPagamento,
                                      FormatoExportacao formato) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        FiltroLancamentos filtro = FiltroLancamentos.doProfissional(
                inicio, fim, tipo, categoria, formaPagamento, usuario.uuid());

        // Sem coluna de vinculo: todas as linhas sao dele.
        return gerar(consultaService.extrato(filtro), usuario.nomeCompleto(), false,
                "meu_financeiro", formato);
    }

    private ArquivoGerado gerar(ExtratoFinanceiro extrato, String escopo, boolean comVinculo,
                                String prefixo, FormatoExportacao formato) {
        FiltroLancamentos f = extrato.filtro();
        String nomeBase = prefixo + "_" + f.inicio() + "_a_" + f.fim();
        byte[] conteudo = formato == FormatoExportacao.PDF
                ? pdf(extrato, escopo, comVinculo)
                : xlsx(extrato, escopo, comVinculo);
        return ArquivoGerado.de(nomeBase, formato, conteudo);
    }

    // ── PDF ──────────────────────────────────────────────────────

    private byte[] pdf(ExtratoFinanceiro extrato, String escopo, boolean comVinculo) {
        FiltroLancamentos f = extrato.filtro();
        // Seis/sete colunas com descricao livre: paisagem.
        PdfBuilder pdf = new PdfBuilder(marcaProvider.obter(), "Relatório financeiro", true)
                .subtitulo(periodo(f) + " — " + escopo);

        String filtrosAplicados = filtrosAplicados(f);
        if (filtrosAplicados != null) {
            pdf.campo("Filtros", filtrosAplicados);
        }

        pdf.secao("Lançamentos");
        if (extrato.lancamentos().isEmpty()) {
            pdf.paragrafo("Nenhum lançamento no período com os filtros escolhidos.");
        } else {
            List<List<String>> linhas = extrato.lancamentos().stream()
                    .map(l -> {
                        List<String> linha = new ArrayList<>(List.of(
                                l.dataLancamento().format(DATA),
                                l.descricao(),
                                l.categoria().rotulo(),
                                l.formaPagamento().rotulo()));
                        if (comVinculo) {
                            linha.add(vinculo(l));
                        }
                        linha.add(l.tipo().rotulo());
                        linha.add(moeda(l.tipo().comSinal(l.valor())));
                        return linha;
                    })
                    .toList();
            pdf.tabela(colunas(comVinculo), linhas);
        }

        TotaisFinanceirosDTO t = extrato.totais();
        pdf.secao("Totais do período");
        pdf.campo("Lançamentos", String.valueOf(extrato.lancamentos().size()));
        pdf.campo("Entradas", moeda(t.entradas()));
        pdf.campo("Saídas", moeda(t.saidas()));
        pdf.campo("Saldo", moeda(t.saldo()));

        return pdf.gerar();
    }

    // ── XLSX ─────────────────────────────────────────────────────

    private byte[] xlsx(ExtratoFinanceiro extrato, String escopo, boolean comVinculo) {
        FiltroLancamentos f = extrato.filtro();
        List<String> colunas = colunas(comVinculo);
        int colunaValor = colunas.size() - 1;

        List<List<Object>> linhas = new ArrayList<>();
        for (LancamentoFinanceiroResponseDTO l : extrato.lancamentos()) {
            List<Object> linha = new ArrayList<>(List.of(
                    l.dataLancamento().format(DATA),
                    l.descricao(),
                    l.categoria().rotulo(),
                    l.formaPagamento().rotulo()));
            if (comVinculo) {
                linha.add(vinculo(l));
            }
            linha.add(l.tipo().rotulo());
            linha.add(l.tipo().comSinal(l.valor()));
            linhas.add(linha);
        }

        // Totais no rodape da propria aba, alinhados a coluna de valor.
        TotaisFinanceirosDTO t = extrato.totais();
        linhas.add(List.of());
        linhas.add(linhaTotal(colunaValor, "Entradas", t.entradas()));
        linhas.add(linhaTotal(colunaValor, "Saídas", t.saidas().negate()));
        linhas.add(linhaTotal(colunaValor, "Saldo", t.saldo()));

        List<List<String>> recorte = new ArrayList<>();
        recorte.add(List.of("Período", periodo(f)));
        recorte.add(List.of("Escopo", escopo));
        recorte.add(List.of("Tipo", f.tipo() == null ? "Todos" : f.tipo().rotulo()));
        recorte.add(List.of("Categoria", f.categoria() == null ? "Todas" : f.categoria().rotulo()));
        recorte.add(List.of("Forma de pagamento",
                f.formaPagamento() == null ? "Todas" : f.formaPagamento().rotulo()));
        recorte.add(List.of("Lançamentos", String.valueOf(extrato.lancamentos().size())));

        try (PlanilhaBuilder planilha = new PlanilhaBuilder()) {
            planilha.aba("Lançamentos", colunas, linhas);
            planilha.aba("Filtros", List.of("Filtro", "Valor"), recorte);
            return planilha.gerar();
        }
    }

    /** Linha com o rotulo na coluna anterior ao valor e o valor na ultima. */
    private List<Object> linhaTotal(int colunaValor, String rotulo, BigDecimal valor) {
        List<Object> linha = new ArrayList<>();
        for (int i = 0; i < colunaValor - 1; i++) {
            linha.add("");
        }
        linha.add(rotulo);
        linha.add(valor);
        return linha;
    }

    // ── formatacao ───────────────────────────────────────────────

    private List<String> colunas(boolean comVinculo) {
        List<String> colunas = new ArrayList<>(
                List.of("Data", "Descrição", "Categoria", "Forma de pagamento"));
        if (comVinculo) {
            colunas.add("Vínculo");
        }
        colunas.add("Tipo");
        colunas.add("Valor (R$)");
        return colunas;
    }

    private String escopoDoAdmin(FiltroLancamentos f) {
        if (f.somenteClinica()) {
            return Mensagens.get("financeiro.vinculo.clinica");
        }
        if (f.profissionalUuid() != null) {
            return mapper.novosNomes().de(f.profissionalUuid());
        }
        return "Toda a clínica";
    }

    private String vinculo(LancamentoFinanceiroResponseDTO l) {
        return l.profissionalUuid() == null
                ? Mensagens.get("financeiro.vinculo.clinica")
                : l.nomeProfissional();
    }

    /** Filtros alem do periodo e do vinculo, ou nulo se nao houver. */
    private String filtrosAplicados(FiltroLancamentos f) {
        List<String> partes = new ArrayList<>();
        if (f.tipo() != null) partes.add("tipo " + f.tipo().rotulo());
        if (f.categoria() != null) partes.add("categoria " + f.categoria().rotulo());
        if (f.formaPagamento() != null) partes.add("forma " + f.formaPagamento().rotulo());
        return partes.isEmpty() ? null : String.join(", ", partes);
    }

    private String periodo(FiltroLancamentos f) {
        return f.inicio().format(DATA) + " a " + f.fim().format(DATA);
    }

    /** NumberFormat nao e thread-safe: um por chamada. */
    private String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }
}
