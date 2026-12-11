package com.prontudigital.backend.financeiro.controladores;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.servicos.LancamentoFinanceiroService;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RN07/RN09: so o ADMIN cadastra, edita e exclui lancamentos; profissional e
 * paciente sao barrados antes de chegar ao servico.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("FinanceiroController - seguranca do cadastro (RN07/RN09)")
class FinanceiroControllerSegurancaTest {

    private static final UUID LANCAMENTO_UUID = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private LancamentoFinanceiroService lancamentoService;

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

    private MockHttpServletRequestBuilder[] todasAsRotas() throws Exception {
        return new MockHttpServletRequestBuilder[] {
                post("/api/financeiro/lancamentos")
                        .contentType(MediaType.APPLICATION_JSON).content(json(PEDIDO)),
                get("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID),
                put("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID)
                        .contentType(MediaType.APPLICATION_JSON).content(json(PEDIDO)),
                delete("/api/financeiro/lancamentos/{uuid}", LANCAMENTO_UUID)
        };
    }

    @Test
    @WithAnonymousUser
    @DisplayName("nega anonimo em todas as rotas")
    void negaAnonimo() throws Exception {
        // 403, nao 401: a SecurityConfig nao declara authenticationEntryPoint,
        // entao vale o Http403ForbiddenEntryPoint padrao, como no resto da API.
        for (MockHttpServletRequestBuilder rota : todasAsRotas()) {
            mockMvc.perform(rota).andExpect(status().isForbidden());
        }
        verifyNoInteractions(lancamentoService);
    }

    @ParameterizedTest(name = "nega {0} em todas as rotas")
    @ValueSource(strings = {"PROFISSIONAL", "PACIENTE"})
    @DisplayName("nega perfis que nao sao ADMIN")
    void negaNaoAdmin(String perfil) throws Exception {
        for (MockHttpServletRequestBuilder rota : todasAsRotas()) {
            mockMvc.perform(rota.with(user("usuario").roles(perfil)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(lancamentoService);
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
