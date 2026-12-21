package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.financeiro.dto.ExtratoFinanceiro;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.dto.ListagemFinanceiraDTO;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO.PorFormaPagamento;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO.PorVinculo;
import com.prontudigital.backend.financeiro.dto.TotaisFinanceirosDTO;
import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.repositorios.LancamentoFinanceiroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.prontudigital.backend.financeiro.enums.FormaPagamento.*;
import static com.prontudigital.backend.financeiro.enums.TipoLancamento.ENTRADA;
import static com.prontudigital.backend.financeiro.enums.TipoLancamento.SAIDA;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * RF25-RF27 contra as consultas reais (H2), nao contra mocks do repositorio:
 * o que se testa aqui e justamente o JPQL de filtro e as somas.
 *
 * <p>Massa de dezembro/2026:
 * <pre>
 *  vinculo        tipo     forma           valor     obs
 *  Clinica        SAIDA    PIX            1000.00    aluguel, dia 1
 *  Prof. A        ENTRADA  PIX             100.00    dia 2
 *  Prof. A        ENTRADA  PIX             999.99    dia 2, EXCLUIDO
 *  Prof. A        ENTRADA  DINHEIRO         50.50    dia 3
 *  Prof. A        SAIDA    PIX              20.00    dia 4
 *  Prof. B        ENTRADA  CARTAO_CREDITO  300.00    dia 5
 *  Clinica        ENTRADA  DINHEIRO         10.00    dia 6
 *  Prof. A        ENTRADA  PIX              77.00    30/11, FORA do periodo
 * </pre>
 */
@DataJpaTest
@ActiveProfiles("test")
@Import({ConsultaFinanceiraServiceImpl.class, LancamentoFinanceiroMapper.class})
@DisplayName("ConsultaFinanceiraServiceImpl (RF25-RF27, RN08)")
class ConsultaFinanceiraServiceImplTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIM = LocalDate.of(2026, 12, 31);
    private static final Pageable PAGINA = PageRequest.of(0, 20);

    private static final UUID ADMIN = UUID.randomUUID();
    private static final UUID PROF_A = UUID.randomUUID();
    private static final UUID PROF_B = UUID.randomUUID();

    @Autowired private ConsultaFinanceiraServiceImpl service;
    @Autowired private LancamentoFinanceiroRepository repository;
    @Autowired private TestEntityManager entityManager;

    @MockitoBean private UsuarioContexto usuarioContexto;
    @MockitoBean private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        // Nomes invertidos de proposito: B ("Aline") deve vir antes de A ("Bruno")
        // no resumo, provando que a ordem e por nome e nao por chegada.
        when(usuarioService.buscarPorUuid(PROF_A)).thenReturn(usuario(PROF_A, "Bruno"));
        when(usuarioService.buscarPorUuid(PROF_B)).thenReturn(usuario(PROF_B, "Aline"));
        when(usuarioService.buscarPorUuid(ADMIN)).thenReturn(usuario(ADMIN, "Admin"));

        salvar(null, SAIDA, PIX, "1000.00", 1, CategoriaLancamento.ALUGUEL);
        salvar(PROF_A, ENTRADA, PIX, "100.00", 2, CategoriaLancamento.ATENDIMENTO);
        LancamentoFinanceiro excluido =
                salvar(PROF_A, ENTRADA, PIX, "999.99", 2, CategoriaLancamento.ATENDIMENTO);
        salvar(PROF_A, ENTRADA, DINHEIRO, "50.50", 3, CategoriaLancamento.ATENDIMENTO);
        salvar(PROF_A, SAIDA, PIX, "20.00", 4, CategoriaLancamento.MATERIAL);
        salvar(PROF_B, ENTRADA, CARTAO_CREDITO, "300.00", 5, CategoriaLancamento.ATENDIMENTO);
        salvar(null, ENTRADA, DINHEIRO, "10.00", 6, CategoriaLancamento.OUTROS);

        LancamentoFinanceiro foraDoPeriodo =
                salvar(PROF_A, ENTRADA, PIX, "77.00", 1, CategoriaLancamento.ATENDIMENTO);
        foraDoPeriodo.setDataLancamento(LocalDate.of(2026, 11, 30));

        excluido.excluir(ADMIN, LocalDateTime.of(2026, 12, 10, 9, 0));
        entityManager.flush();
        entityManager.clear();
    }

    private static UsuarioDTO usuario(UUID uuid, String nome) {
        return UsuarioDTO.builder().uuid(uuid).nomeCompleto(nome)
                .perfis(Set.of("PROFISSIONAL")).ativo(true).build();
    }

    private LancamentoFinanceiro salvar(UUID profissional, TipoLancamento tipo, FormaPagamento forma,
                                        String valor, int dia, CategoriaLancamento categoria) {
        return repository.save(LancamentoFinanceiro.builder()
                .tipo(tipo)
                .categoria(categoria)
                .descricao(tipo + " " + valor)
                .valor(new BigDecimal(valor))
                .dataLancamento(LocalDate.of(2026, 12, dia))
                .formaPagamento(forma)
                .profissionalUuid(profissional)
                .criadoPor(ADMIN)
                .build());
    }

    private void autenticadoComo(UUID uuid) {
        when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(uuid, "logado"));
    }

    private static FiltroLancamentos admin(String vinculo) {
        return FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, vinculo);
    }

    private static void assertTotais(String entradas, String saidas, String saldo, TotaisFinanceirosDTO t) {
        assertEquals(new BigDecimal(entradas), t.entradas(), "entradas");
        assertEquals(new BigDecimal(saidas), t.saidas(), "saidas");
        assertEquals(new BigDecimal(saldo), t.saldo(), "saldo");
    }

    // =========================================================
    @Nested
    @DisplayName("listarMeus() - RN08: o profissional so ve o que e dele")
    class EscopoDoProfissional {

        @Test
        @DisplayName("A ve apenas os proprios: nada de B, da clinica, excluido ou fora do periodo")
        void profissionalAVeSoOsDele() {
            autenticadoComo(PROF_A);

            ListagemFinanceiraDTO r = service.listarMeus(INICIO, FIM, null, null, null, PAGINA);

            assertEquals(3, r.totalElements());
            assertTrue(r.content().stream().allMatch(l -> PROF_A.equals(l.profissionalUuid())));
            assertTotais("150.50", "20.00", "130.50", r.totais());
        }

        @Test
        @DisplayName("B ve apenas o proprio lancamento")
        void profissionalBVeSoOsDele() {
            autenticadoComo(PROF_B);

            ListagemFinanceiraDTO r = service.listarMeus(INICIO, FIM, null, null, null, PAGINA);

            assertEquals(1, r.totalElements());
            assertEquals(PROF_B, r.content().get(0).profissionalUuid());
            assertTotais("300.00", "0.00", "300.00", r.totais());
        }

        @Test
        @DisplayName("profissional sem lancamentos recebe lista vazia e totais zerados, nao os da clinica")
        void profissionalSemLancamentos() {
            autenticadoComo(UUID.randomUUID());

            ListagemFinanceiraDTO r = service.listarMeus(INICIO, FIM, null, null, null, PAGINA);

            assertEquals(0, r.totalElements());
            assertTotais("0.00", "0.00", "0.00", r.totais());
        }

        @Test
        @DisplayName("os filtros de tipo e forma valem dentro do escopo dele")
        void filtrosDentroDoEscopo() {
            autenticadoComo(PROF_A);

            ListagemFinanceiraDTO r = service.listarMeus(INICIO, FIM, ENTRADA, null, PIX, PAGINA);

            assertEquals(1, r.totalElements());
            assertTotais("100.00", "0.00", "100.00", r.totais());
        }
    }

    // =========================================================
    @Nested
    @DisplayName("listar() - RF25")
    class ListarAdmin {

        @Test
        @DisplayName("TODOS: totais batem com a soma manual e ignoram excluido e fora do periodo")
        void todos() {
            ListagemFinanceiraDTO r = service.listar(admin(null), PAGINA);

            assertEquals(6, r.totalElements());
            // 100 + 50.50 + 300 + 10 | 1000 + 20
            assertTotais("460.50", "1020.00", "-559.50", r.totais());
        }

        @Test
        @DisplayName("CLINICA: so os lancamentos sem profissional")
        void clinica() {
            ListagemFinanceiraDTO r = service.listar(admin("CLINICA"), PAGINA);

            assertEquals(2, r.totalElements());
            assertTrue(r.content().stream().allMatch(l -> l.profissionalUuid() == null));
            assertTotais("10.00", "1000.00", "-990.00", r.totais());
        }

        @Test
        @DisplayName("uuid de profissional: so os dele")
        void umProfissional() {
            ListagemFinanceiraDTO r = service.listar(admin(PROF_B.toString()), PAGINA);

            assertEquals(1, r.totalElements());
            assertTotais("300.00", "0.00", "300.00", r.totais());
        }

        @Test
        @DisplayName("categoria filtra lista e totais")
        void categoria() {
            FiltroLancamentos f = FiltroLancamentos.doAdmin(
                    INICIO, FIM, null, CategoriaLancamento.MATERIAL, null, "TODOS");

            ListagemFinanceiraDTO r = service.listar(f, PAGINA);

            assertEquals(1, r.totalElements());
            assertTotais("0.00", "20.00", "-20.00", r.totais());
        }

        @Test
        @DisplayName("totais cobrem o filtro inteiro, nao so a pagina")
        void totaisNaoDependemDaPagina() {
            ListagemFinanceiraDTO r = service.listar(admin(null), PageRequest.of(1, 2));

            assertEquals(2, r.content().size());
            assertEquals(3, r.totalPages());
            assertEquals(6, r.totalElements());
            assertFalse(r.first());
            assertTotais("460.50", "1020.00", "-559.50", r.totais());
        }

        @Test
        @DisplayName("ordem da data mais recente para a mais antiga; sort do cliente e ignorado")
        void ordem() {
            ListagemFinanceiraDTO r = service.listar(admin(null),
                    PageRequest.of(0, 20, Sort.by("campoQueNaoExiste")));

            List<LocalDate> datas = r.content().stream()
                    .map(LancamentoFinanceiroResponseDTO::dataLancamento).toList();
            assertEquals(LocalDate.of(2026, 12, 6), datas.get(0));
            assertEquals(LocalDate.of(2026, 12, 1), datas.get(datas.size() - 1));
        }

        @Test
        @DisplayName("tamanho de pagina acima do teto e limitado")
        void tetoDaPagina() {
            ListagemFinanceiraDTO r = service.listar(admin(null), PageRequest.of(0, 5000));

            assertEquals(ConsultaFinanceiraServiceImpl.TAMANHO_MAXIMO_PAGINA, r.size());
        }

        @Test
        @DisplayName("resolve o nome do profissional e do criador")
        void nomes() {
            ListagemFinanceiraDTO r = service.listar(admin(PROF_A.toString()), PAGINA);

            assertTrue(r.content().stream().allMatch(l -> "Bruno".equals(l.nomeProfissional())));
            assertTrue(r.content().stream().allMatch(l -> "Admin".equals(l.nomeCriadoPor())));
        }
    }

    // =========================================================
    @Nested
    @DisplayName("extrato() - RF28")
    class Extrato {

        @Test
        @DisplayName("traz todas as linhas do recorte, sem paginar, com os mesmos totais da lista")
        void todasAsLinhas() {
            ExtratoFinanceiro e = service.extrato(admin(null));

            assertEquals(6, e.lancamentos().size());
            assertTotais("460.50", "1020.00", "-559.50", e.totais());
            assertEquals(service.listar(admin(null), PAGINA).totais(), e.totais());
        }

        @Test
        @DisplayName("RN08: com o filtro do profissional, so as linhas dele")
        void escopoDoProfissional() {
            ExtratoFinanceiro e = service.extrato(
                    FiltroLancamentos.doProfissional(INICIO, FIM, null, null, null, PROF_A));

            assertEquals(3, e.lancamentos().size());
            assertTrue(e.lancamentos().stream().allMatch(l -> PROF_A.equals(l.profissionalUuid())));
            assertTotais("150.50", "20.00", "130.50", e.totais());
        }
    }

    // =========================================================
    @Nested
    @DisplayName("resumir() - RF26")
    class Resumo {

        @Test
        @DisplayName("consolidado, por forma (todas as formas) e por vinculo (clinica primeiro)")
        void resumoCompleto() {
            ResumoFinanceiroDTO r = service.resumir(admin(null));

            assertEquals(INICIO, r.inicio());
            assertEquals(FIM, r.fim());
            assertTotais("460.50", "1020.00", "-559.50", r.consolidado());

            List<PorFormaPagamento> formas = r.porFormaPagamento();
            assertEquals(FormaPagamento.values().length, formas.size());
            assertTotais("100.00", "1020.00", "-920.00", forma(formas, PIX));
            assertTotais("60.50", "0.00", "60.50", forma(formas, DINHEIRO));
            assertTotais("300.00", "0.00", "300.00", forma(formas, CARTAO_CREDITO));
            assertTotais("0.00", "0.00", "0.00", forma(formas, CARTAO_DEBITO));

            List<PorVinculo> vinculos = r.porVinculo();
            assertEquals(3, vinculos.size());

            assertTrue(vinculos.get(0).clinica());
            assertNull(vinculos.get(0).profissionalUuid());
            assertEquals("Clínica (geral)", vinculos.get(0).nome());
            assertTotais("10.00", "1000.00", "-990.00", vinculos.get(0).totais());

            assertEquals("Aline", vinculos.get(1).nome());
            assertTotais("300.00", "0.00", "300.00", vinculos.get(1).totais());
            assertEquals("Bruno", vinculos.get(2).nome());
            assertTotais("150.50", "20.00", "130.50", vinculos.get(2).totais());
        }

        @Test
        @DisplayName("a linha da clinica aparece mesmo zerada")
        void clinicaSempre() {
            ResumoFinanceiroDTO r = service.resumir(admin(PROF_B.toString()));

            assertEquals(2, r.porVinculo().size());
            assertTrue(r.porVinculo().get(0).clinica());
            assertTotais("0.00", "0.00", "0.00", r.porVinculo().get(0).totais());
        }

        private TotaisFinanceirosDTO forma(List<PorFormaPagamento> formas, FormaPagamento forma) {
            return formas.stream().filter(f -> f.formaPagamento() == forma)
                    .findFirst().orElseThrow().totais();
        }
    }
}
