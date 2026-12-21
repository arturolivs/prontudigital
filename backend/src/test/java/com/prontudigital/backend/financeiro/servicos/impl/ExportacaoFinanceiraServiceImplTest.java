package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.compartilhado.documento.MarcaDocumento;
import com.prontudigital.backend.configuracao.servicos.MarcaDocumentoProvider;
import com.prontudigital.backend.financeiro.dto.ExtratoFinanceiro;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.dto.TotaisFinanceirosDTO;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.servicos.ConsultaFinanceiraService;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ExportacaoFinanceiraServiceImpl (RF28)")
class ExportacaoFinanceiraServiceImplTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIM = LocalDate.of(2026, 12, 31);
    private static final UUID PROFISSIONAL = UUID.randomUUID();

    @Mock private ConsultaFinanceiraService consultaService;
    @Mock private UsuarioContexto usuarioContexto;
    @Mock private UsuarioService usuarioService;
    @Mock private MarcaDocumentoProvider marcaProvider;

    private ExportacaoFinanceiraServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ExportacaoFinanceiraServiceImpl(
                consultaService, usuarioContexto,
                new LancamentoFinanceiroMapper(usuarioService), marcaProvider);

        when(marcaProvider.obter()).thenReturn(MarcaDocumento.padrao("Clinica de Teste"));
        when(usuarioService.buscarPorUuid(PROFISSIONAL))
                .thenReturn(UsuarioDTO.builder().uuid(PROFISSIONAL).nomeCompleto("Enf. Ana").build());
        when(usuarioContexto.getUsuarioAtual())
                .thenReturn(UsuarioDTO.builder().uuid(PROFISSIONAL).nomeCompleto("Enf. Ana")
                        .perfis(Set.of("PROFISSIONAL")).build());
        when(consultaService.extrato(any())).thenAnswer(inv -> extrato(inv.getArgument(0)));
    }

    /** Clinica: saida de 1000; Ana: entrada de 150,50. Saldo: -849,50. */
    private static ExtratoFinanceiro extrato(FiltroLancamentos filtro) {
        List<LancamentoFinanceiroResponseDTO> linhas = List.of(
                lancamento(TipoLancamento.SAIDA, "1000.00", null, null, "Aluguel dezembro"),
                lancamento(TipoLancamento.ENTRADA, "150.50", PROFISSIONAL, "Enf. Ana", "Curativo"));
        return new ExtratoFinanceiro(filtro, linhas,
                TotaisFinanceirosDTO.de(new BigDecimal("150.50"), new BigDecimal("1000.00")));
    }

    private static LancamentoFinanceiroResponseDTO lancamento(TipoLancamento tipo, String valor,
                                                              UUID profissional, String nome,
                                                              String descricao) {
        return LancamentoFinanceiroResponseDTO.builder()
                .uuid(UUID.randomUUID())
                .tipo(tipo)
                .categoria(CategoriaLancamento.OUTROS)
                .descricao(descricao)
                .valor(new BigDecimal(valor))
                .dataLancamento(LocalDate.of(2026, 12, 5))
                .formaPagamento(FormaPagamento.CARTAO_CREDITO)
                .profissionalUuid(profissional)
                .nomeProfissional(nome)
                .build();
    }

    private static Workbook abrir(ArquivoGerado arquivo) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(arquivo.conteudo()));
    }

    private static List<String> cabecalho(Sheet aba) {
        List<String> colunas = new ArrayList<>();
        aba.getRow(0).forEach(c -> colunas.add(c.getStringCellValue()));
        return colunas;
    }

    // =========================================================
    @Nested
    @DisplayName("exportar() - ADMIN")
    class Admin {

        @Test
        @DisplayName("PDF: arquivo valido, nome com o periodo e content-type de PDF")
        void pdf() {
            ArquivoGerado arquivo = service.exportar(
                    FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, null),
                    FormatoExportacao.PDF);

            assertEquals("financeiro_2026-12-01_a_2026-12-31.pdf", arquivo.nomeArquivo());
            assertEquals("application/pdf", arquivo.contentType());
            assertEquals("%PDF", new String(arquivo.conteudo(), 0, 4, StandardCharsets.US_ASCII));
        }

        @Test
        @DisplayName("XLSX: valor numerico com sinal, coluna de vinculo e totais no rodape")
        void xlsx() throws IOException {
            ArquivoGerado arquivo = service.exportar(
                    FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, null),
                    FormatoExportacao.XLSX);

            assertEquals("financeiro_2026-12-01_a_2026-12-31.xlsx", arquivo.nomeArquivo());

            try (Workbook wb = abrir(arquivo)) {
                Sheet aba = wb.getSheet("Lançamentos");
                List<String> colunas = cabecalho(aba);
                assertTrue(colunas.contains("Vínculo"));
                int colValor = colunas.indexOf("Valor (R$)");
                assertEquals(colunas.size() - 1, colValor);

                // Linhas de dados: sinal pelo tipo, celula numerica (soma no Excel).
                Cell saida = aba.getRow(1).getCell(colValor);
                Cell entrada = aba.getRow(2).getCell(colValor);
                assertEquals(CellType.NUMERIC, saida.getCellType());
                assertEquals(-1000.00, saida.getNumericCellValue(), 0.001);
                assertEquals(150.50, entrada.getNumericCellValue(), 0.001);
                assertEquals("Clínica (geral)",
                        aba.getRow(1).getCell(colunas.indexOf("Vínculo")).getStringCellValue());
                assertEquals("Cartão de crédito",
                        aba.getRow(1).getCell(colunas.indexOf("Forma de pagamento"))
                                .getStringCellValue());

                // Rodape: linha 3 em branco; 4 entradas, 5 saidas, 6 saldo.
                Row saldo = aba.getRow(6);
                assertEquals("Saldo", saldo.getCell(colValor - 1).getStringCellValue());
                assertEquals(-849.50, saldo.getCell(colValor).getNumericCellValue(), 0.001);
                assertEquals(saida.getNumericCellValue() + entrada.getNumericCellValue(),
                        saldo.getCell(colValor).getNumericCellValue(), 0.001,
                        "somar a coluna de valor deve dar o saldo");

                Sheet filtros = wb.getSheet("Filtros");
                assertNotNull(filtros);
                assertEquals("Toda a clínica", filtros.getRow(2).getCell(1).getStringCellValue());
            }
        }

        @Test
        @DisplayName("escopo de um profissional sai com o nome dele")
        void escopoDoProfissional() throws IOException {
            ArquivoGerado arquivo = service.exportar(
                    FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, PROFISSIONAL.toString()),
                    FormatoExportacao.XLSX);

            try (Workbook wb = abrir(arquivo)) {
                assertEquals("Enf. Ana",
                        wb.getSheet("Filtros").getRow(2).getCell(1).getStringCellValue());
            }
        }
    }

    // =========================================================
    @Nested
    @DisplayName("exportarMeus() - PROFISSIONAL (RN08)")
    class Profissional {

        @Test
        @DisplayName("o recorte enviado a consulta e sempre o do usuario do token")
        void escopoDoToken() {
            service.exportarMeus(INICIO, FIM, TipoLancamento.ENTRADA, null, null, FormatoExportacao.PDF);

            ArgumentCaptor<FiltroLancamentos> captor = ArgumentCaptor.forClass(FiltroLancamentos.class);
            verify(consultaService).extrato(captor.capture());
            FiltroLancamentos filtro = captor.getValue();
            assertEquals(PROFISSIONAL, filtro.profissionalUuid());
            assertFalse(filtro.somenteClinica());
            assertEquals(TipoLancamento.ENTRADA, filtro.tipo());
        }

        @Test
        @DisplayName("XLSX sem coluna de vinculo e com nome proprio")
        void semVinculo() throws IOException {
            ArquivoGerado arquivo = service.exportarMeus(
                    INICIO, FIM, null, null, null, FormatoExportacao.XLSX);

            assertEquals("meu_financeiro_2026-12-01_a_2026-12-31.xlsx", arquivo.nomeArquivo());
            try (Workbook wb = abrir(arquivo)) {
                assertFalse(cabecalho(wb.getSheet("Lançamentos")).contains("Vínculo"));
                assertEquals("Enf. Ana",
                        wb.getSheet("Filtros").getRow(2).getCell(1).getStringCellValue());
            }
        }
    }
}
