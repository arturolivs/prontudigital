package com.prontudigital.backend.financeiro.controladores;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.servicos.ConsultaFinanceiraService;
import com.prontudigital.backend.financeiro.servicos.ExportacaoFinanceiraService;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.financeiro.servicos.LancamentoFinanceiroService;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RN07-RN09: so o ADMIN cadastra, edita, exclui, lista tudo e resume; o
 * profissional so consulta os proprios; o paciente nao entra em nenhuma rota.
 * Os barrados nunca chegam aos servicos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("FinanceiroController - seguranca (RN07-RN09)")
class FinanceiroControllerSegurancaTest {

    private static final UUID LANCAMENTO_UUID = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private LancamentoFinanceiroService lancamentoService;
    @MockitoBean private ConsultaFinanceiraService consultaService;
    @MockitoBean private ExportacaoFinanceiraService exportacaoService;

    private static final MultiValueMap<String, String> PERIODO = new LinkedMultiValueMap<>(Map.of(
            "inicio", List.of("2026-12-01"),
            "fim", List.of("2026-12-31")));

    private static final LancamentoFinanceiroRequestDTO PEDIDO = LancamentoFinanceiroRequestDTO.builder()
            .tipo(TipoLancamento.SAIDA)
            .categoria(CategoriaLancamento.ALUGUEL)
            .descricao("Aluguel dezembro")
            .valor(new BigDecimal("2500.00"))
            .dataLancamento(LocalDate.of(2026, 12, 5))
            .formaPagamento(FormaPagamento.PIX)
            .build();

    private String json(Object corpo) throws Exception {
        return objectMapper.writeValueAsString(corpo);
    }

    private MockHttpServletRequestBuilder[] rotasDoAdmin() throws Exception {
        return new MockHttpServletRequestBuilder[] {
                post("/api/financeiro/lancamentos")
                        .contentType(MediaType.APPLICATION_JSON).content(json(PEDIDO)),
                get("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID),
                put("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID)
                        .contentType(MediaType.APPLICATION_JSON).content(json(PEDIDO)),
                delete("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID),
                get("/api/financeiro/lancamentos").params(PERIODO),
                get("/api/financeiro/resumo").params(PERIODO),
                get("/api/financeiro/lancamentos/exportar").params(PERIODO).param("formato", "XLSX")
        };
    }

    private static MockHttpServletRequestBuilder[] rotasDoProfissional() {
        return new MockHttpServletRequestBuilder[] {
                get("/api/financeiro/meus-lancamentos").params(PERIODO),
                get("/api/financeiro/meus-lancamentos/exportar").params(PERIODO)
        };
    }

    private static final ArquivoGerado ARQUIVO =
            ArquivoGerado.de("financeiro_teste", FormatoExportacao.XLSX, new byte[] {1, 2, 3});

    @Test
    @WithAnonymousUser
    @DisplayName("nega anonimo em todas as rotas")
    void negaAnonimo() throws Exception {
        // 403, nao 401: a SecurityConfig nao declara authenticationEntryPoint,
        // entao vale o Http403ForbiddenEntryPoint padrao, como no resto da API.
        for (MockHttpServletRequestBuilder rota : rotasDoAdmin()) {
            mockMvc.perform(rota).andExpect(status().isForbidden());
        }
        for (MockHttpServletRequestBuilder rota : rotasDoProfissional()) {
            mockMvc.perform(rota).andExpect(status().isForbidden());
        }
        verifyNoInteractions(lancamentoService, consultaService, exportacaoService);
    }

    @ParameterizedTest(name = "nega {0} nas rotas do ADMIN")
    @ValueSource(strings = {"PROFISSIONAL", "PACIENTE"})
    @DisplayName("RN07/RN08: nega perfis que nao sao ADMIN nas rotas do ADMIN")
    void negaNaoAdmin(String perfil) throws Exception {
        for (MockHttpServletRequestBuilder rota : rotasDoAdmin()) {
            mockMvc.perform(rota.with(user("usuario").roles(perfil)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(lancamentoService, consultaService, exportacaoService);
    }

    @ParameterizedTest(name = "nega {0} nas rotas do profissional")
    @ValueSource(strings = {"PACIENTE", "ADMIN"})
    @DisplayName("RN09: /meus-lancamentos e a exportacao dele sao so do PROFISSIONAL")
    void meusLancamentosSoProfissional(String perfil) throws Exception {
        for (MockHttpServletRequestBuilder rota : rotasDoProfissional()) {
            mockMvc.perform(rota.with(user("usuario").roles(perfil)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(consultaService, exportacaoService);
    }

    @Test
    @WithMockUser(roles = "PROFISSIONAL")
    @DisplayName("permite PROFISSIONAL consultar e exportar os proprios lancamentos")
    void permiteProfissionalMeusLancamentos() throws Exception {
        when(exportacaoService.exportarMeus(any(), any(), any(), any(), any(), any()))
                .thenReturn(ARQUIVO);

        mockMvc.perform(get("/api/financeiro/meus-lancamentos").params(PERIODO))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/financeiro/meus-lancamentos/exportar").params(PERIODO))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("permite ADMIN listar e resumir")
    void permiteAdminConsultar() throws Exception {
        mockMvc.perform(get("/api/financeiro/lancamentos").params(PERIODO)).andExpect(status().isOk());
        mockMvc.perform(get("/api/financeiro/resumo").params(PERIODO)).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("exportacao do ADMIN responde o arquivo como anexo, com nome e content-type")
    void exportacaoAdmin() throws Exception {
        when(exportacaoService.exportar(any(), eq(FormatoExportacao.XLSX))).thenReturn(ARQUIVO);

        mockMvc.perform(get("/api/financeiro/lancamentos/exportar")
                        .params(PERIODO).param("formato", "XLSX"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("financeiro_teste.xlsx")))
                .andExpect(content().contentType(FormatoExportacao.XLSX.contentType()));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("formato desconhecido e recusado antes do servico")
    void formatoInvalido() throws Exception {
        mockMvc.perform(get("/api/financeiro/lancamentos/exportar")
                        .params(PERIODO).param("formato", "DOCX"))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(exportacaoService);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("periodo ausente e 400; periodo invertido e vinculo invalido sao 422")
    void validaFiltros() throws Exception {
        mockMvc.perform(get("/api/financeiro/lancamentos"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/financeiro/lancamentos")
                        .param("inicio", "2026-12-31").param("fim", "2026-12-01"))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/financeiro/lancamentos").params(PERIODO).param("vinculo", "fulano"))
                .andExpect(status().isUnprocessableEntity());
        verifyNoInteractions(consultaService);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("permite ADMIN criar")
    void permiteAdminCriar() throws Exception {
        when(lancamentoService.criar(any())).thenReturn(
                LancamentoFinanceiroResponseDTO.builder().uuid(LANCAMENTO_UUID).build());

        mockMvc.perform(post("/api/financeiro/lancamentos")
                        .contentType(MediaType.APPLICATION_JSON).content(json(PEDIDO)))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("permite ADMIN excluir (204)")
    void permiteAdminExcluir() throws Exception {
        mockMvc.perform(delete("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("RN06: valor zero e recusado com 422")
    void recusaValorZero() throws Exception {
        LancamentoFinanceiroRequestDTO invalido = LancamentoFinanceiroRequestDTO.builder()
                .tipo(PEDIDO.tipo())
                .categoria(PEDIDO.categoria())
                .descricao(PEDIDO.descricao())
                .valor(BigDecimal.ZERO)
                .dataLancamento(PEDIDO.dataLancamento())
                .formaPagamento(PEDIDO.formaPagamento())
                .build();

        mockMvc.perform(post("/api/financeiro/lancamentos")
                        .contentType(MediaType.APPLICATION_JSON).content(json(invalido)))
                .andExpect(status().isUnprocessableEntity());
        verifyNoInteractions(lancamentoService);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("valor com mais de duas casas decimais e recusado com 422")
    void recusaFracaoDeCentavo() throws Exception {
        LancamentoFinanceiroRequestDTO invalido = LancamentoFinanceiroRequestDTO.builder()
                .tipo(PEDIDO.tipo())
                .categoria(PEDIDO.categoria())
                .descricao(PEDIDO.descricao())
                .valor(new BigDecimal("10.005"))
                .dataLancamento(PEDIDO.dataLancamento())
                .formaPagamento(PEDIDO.formaPagamento())
                .build();

        mockMvc.perform(post("/api/financeiro/lancamentos")
                        .contentType(MediaType.APPLICATION_JSON).content(json(invalido)))
                .andExpect(status().isUnprocessableEntity());
        verifyNoInteractions(lancamentoService);
    }
}
