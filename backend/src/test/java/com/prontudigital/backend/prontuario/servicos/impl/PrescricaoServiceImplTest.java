package com.prontudigital.backend.prontuario.servicos.impl;

import com.prontudigital.backend.agendamento.repositorios.AgendamentoRepository;
import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioSemAutorizacaoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.MarcaDocumento;
import com.prontudigital.backend.configuracao.servicos.MarcaDocumentoProvider;
import com.prontudigital.backend.prontuario.dto.PrescricaoRequestDTO;
import com.prontudigital.backend.prontuario.dto.PrescricaoResponseDTO;
import com.prontudigital.backend.prontuario.entidades.Prescricao;
import com.prontudigital.backend.prontuario.enums.TipoPrescricao;
import com.prontudigital.backend.prontuario.excecoes.PrescricaoNaoEncontradaException;
import com.prontudigital.backend.prontuario.repositorios.PrescricaoRepository;
import com.prontudigital.backend.prontuario.seguranca.ProntuarioPermissaoPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PrescricaoServiceImpl")
class PrescricaoServiceImplTest {

    @Mock private PrescricaoRepository prescricaoRepository;
    @Mock private UsuarioService usuarioService;
    @Mock private UsuarioContexto usuarioContexto;
    @Mock private AgendamentoRepository agendamentoRepository;
    @Mock private MarcaDocumentoProvider marcaProvider;

    private ProntuarioPermissaoPolicy permissaoPolicy;
    private PrescricaoServiceImpl service;

    private static final UUID PACIENTE_UUID     = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PROFISSIONAL_UUID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID OUTRO_UUID        = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID PRESCRICAO_UUID   = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @BeforeEach
    void setUp() {
        permissaoPolicy = new ProntuarioPermissaoPolicy(agendamentoRepository);
        service = new PrescricaoServiceImpl(
                prescricaoRepository, usuarioService, usuarioContexto, permissaoPolicy,
                marcaProvider);
    }

    private UsuarioDTO usuario(UUID uuid, String perfil) {
        return UsuarioDTO.builder().uuid(uuid).perfis(Set.of(perfil)).build();
    }

    private PrescricaoRequestDTO request() {
        return new PrescricaoRequestDTO(
                TipoPrescricao.MEDICAMENTO,
                "Sulfadiazina de prata 1%",
                "Aplicar camada fina sobre a ferida",
                "A cada 12 horas",
                "7 dias",
                "Trocar o curativo apos a aplicacao",
                null);
    }

    private Prescricao prescricaoExistente() {
        return Prescricao.builder()
                .id(1L)
                .pacienteUuid(PACIENTE_UUID)
                .tipo(TipoPrescricao.CUIDADO)
                .descricao("Antiga")
                .build();
    }

    private void mockPacienteNome() {
        when(usuarioService.buscarPorUuid(PACIENTE_UUID))
                .thenReturn(UsuarioDTO.builder().uuid(PACIENTE_UUID).nomeCompleto("Carlos").build());
    }

    // =========================================================
    // registrar()
    // =========================================================
    @Nested
    @DisplayName("registrar()")
    class Registrar {

        @Test
        @DisplayName("profissional vinculado registra prescricao com sucesso")
        void deveRegistrar() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(PROFISSIONAL_UUID, "PROFISSIONAL"));
            when(agendamentoRepository.existsByProfissionalUuidAndPacienteUuid(PROFISSIONAL_UUID, PACIENTE_UUID))
                    .thenReturn(true);
            when(prescricaoRepository.save(any(Prescricao.class))).thenAnswer(inv -> inv.getArgument(0));
            mockPacienteNome();

            PrescricaoResponseDTO resp = service.registrar(PACIENTE_UUID, request());

            assertEquals("Sulfadiazina de prata 1%", resp.descricao());
            assertEquals(TipoPrescricao.MEDICAMENTO, resp.tipo());
            assertEquals("Carlos", resp.pacienteNome());

            ArgumentCaptor<Prescricao> captor = ArgumentCaptor.forClass(Prescricao.class);
            verify(prescricaoRepository).save(captor.capture());
            assertEquals(PROFISSIONAL_UUID, captor.getValue().getRegistradoPor());
            assertEquals("7 dias", captor.getValue().getDuracao());
        }

        @Test
        @DisplayName("rejeita profissional sem vinculo com o paciente (RN03)")
        void deveRejeitarSemVinculo() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(PROFISSIONAL_UUID, "PROFISSIONAL"));
            when(agendamentoRepository.existsByProfissionalUuidAndPacienteUuid(PROFISSIONAL_UUID, PACIENTE_UUID))
                    .thenReturn(false);

            assertThrows(UsuarioSemAutorizacaoException.class,
                    () -> service.registrar(PACIENTE_UUID, request()));
            verify(prescricaoRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejeita paciente tentando registrar prescricao")
        void deveRejeitarPaciente() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(PACIENTE_UUID, "PACIENTE"));

            assertThrows(UsuarioSemAutorizacaoException.class,
                    () -> service.registrar(PACIENTE_UUID, request()));
            verify(prescricaoRepository, never()).save(any());
        }
    }

    // =========================================================
    // listarPorPaciente()
    // =========================================================
    @Nested
    @DisplayName("listarPorPaciente()")
    class Listar {

        @Test
        @DisplayName("paciente lista as proprias prescricoes")
        void pacienteVeProprias() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(PACIENTE_UUID, "PACIENTE"));
            when(prescricaoRepository.findByPacienteUuidOrderByCriadoEmDesc(PACIENTE_UUID))
                    .thenReturn(List.of(prescricaoExistente()));
            mockPacienteNome();

            List<PrescricaoResponseDTO> resp = service.listarPorPaciente(PACIENTE_UUID);

            assertEquals(1, resp.size());
            assertEquals(PACIENTE_UUID, resp.get(0).pacienteUuid());
        }

        @Test
        @DisplayName("paciente nao lista prescricoes de outro paciente")
        void pacienteNaoVeDeOutro() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "PACIENTE"));

            assertThrows(UsuarioSemAutorizacaoException.class,
                    () -> service.listarPorPaciente(PACIENTE_UUID));
            verify(prescricaoRepository, never()).findByPacienteUuidOrderByCriadoEmDesc(any());
        }
    }

    // =========================================================
    // atualizar()
    // =========================================================
    @Nested
    @DisplayName("atualizar()")
    class Atualizar {

        @Test
        @DisplayName("admin atualiza prescricao existente")
        void deveAtualizar() {
            Prescricao existente = prescricaoExistente();
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "ADMIN"));
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.of(existente));
            when(prescricaoRepository.save(any(Prescricao.class))).thenAnswer(inv -> inv.getArgument(0));
            mockPacienteNome();

            PrescricaoResponseDTO resp = service.atualizar(PACIENTE_UUID, PRESCRICAO_UUID, request());

            assertEquals("Sulfadiazina de prata 1%", resp.descricao());
            assertEquals(TipoPrescricao.MEDICAMENTO, existente.getTipo());
            assertEquals(OUTRO_UUID, existente.getRegistradoPor());
        }

        @Test
        @DisplayName("rejeita atualizacao quando prescricao inexistente")
        void deveRejeitarInexistente() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "ADMIN"));
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.empty());

            assertThrows(PrescricaoNaoEncontradaException.class,
                    () -> service.atualizar(PACIENTE_UUID, PRESCRICAO_UUID, request()));
            verify(prescricaoRepository, never()).save(any());
        }
    }

    // =========================================================
    // excluir()
    // =========================================================
    @Nested
    @DisplayName("excluir()")
    class Excluir {

        @Test
        @DisplayName("profissional vinculado exclui prescricao")
        void deveExcluir() {
            Prescricao existente = prescricaoExistente();
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(PROFISSIONAL_UUID, "PROFISSIONAL"));
            when(agendamentoRepository.existsByProfissionalUuidAndPacienteUuid(PROFISSIONAL_UUID, PACIENTE_UUID))
                    .thenReturn(true);
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.of(existente));

            service.excluir(PACIENTE_UUID, PRESCRICAO_UUID);

            verify(prescricaoRepository).delete(existente);
        }

        @Test
        @DisplayName("rejeita exclusao quando prescricao inexistente")
        void deveRejeitarInexistente() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "ADMIN"));
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.empty());

            assertThrows(PrescricaoNaoEncontradaException.class,
                    () -> service.excluir(PACIENTE_UUID, PRESCRICAO_UUID));
            verify(prescricaoRepository, never()).delete(any());
        }
    }

    // =========================================================
    // gerarPdf()
    // =========================================================
    @Nested
    @DisplayName("gerarPdf()")
    class GerarPdf {

        private Prescricao medicamento() {
            return Prescricao.builder()
                    .id(1L)
                    .uuid(PRESCRICAO_UUID)
                    .pacienteUuid(PACIENTE_UUID)
                    .tipo(TipoPrescricao.MEDICAMENTO)
                    .descricao("Sulfadiazina de prata 1%")
                    .posologia("Aplicar camada fina sobre a ferida")
                    .frequencia("A cada 12 horas")
                    .duracao("7 dias")
                    .orientacoes("Trocar o curativo apos a aplicacao")
                    .registradoPor(PROFISSIONAL_UUID)
                    .criadoEm(LocalDateTime.of(2026, 12, 20, 9, 30))
                    .build();
        }

        private String texto(ArquivoGerado arquivo) throws IOException {
            PdfReader leitor = new PdfReader(arquivo.conteudo());
            PdfTextExtractor extrator = new PdfTextExtractor(leitor);
            StringBuilder sb = new StringBuilder();
            for (int pagina = 1; pagina <= leitor.getNumberOfPages(); pagina++) {
                sb.append(extrator.getTextFromPage(pagina)).append('\n');
            }
            return sb.toString();
        }

        private void comAdminEMarca() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "ADMIN"));
            when(marcaProvider.obter()).thenReturn(MarcaDocumento.padrao("Clinica de Teste"));
            when(usuarioService.buscarPorUuid(PACIENTE_UUID)).thenReturn(
                    UsuarioDTO.builder().uuid(PACIENTE_UUID).nomeCompleto("Maria Souza").build());
            when(usuarioService.buscarPorUuid(PROFISSIONAL_UUID)).thenReturn(
                    UsuarioDTO.builder().uuid(PROFISSIONAL_UUID)
                            .nomeCompleto("Ana Enfermeira").coren("COREN-SP 123").build());
        }

        @Test
        @DisplayName("medicamento: PDF com paciente, todos os campos e assinatura")
        void medicamentoCompleto() throws IOException {
            comAdminEMarca();
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.of(medicamento()));

            ArquivoGerado arquivo = service.gerarPdf(PACIENTE_UUID, PRESCRICAO_UUID);

            assertEquals("application/pdf", arquivo.contentType());
            assertEquals("prescricao_" + PRESCRICAO_UUID + ".pdf", arquivo.nomeArquivo());
            String texto = texto(arquivo);
            assertTrue(texto.contains("Prescrição de medicamento"), texto);
            assertTrue(texto.contains("Registrada em 20/12/2026 às 09:30"), texto);
            assertTrue(texto.contains("Maria Souza"), texto);
            assertTrue(texto.contains("Sulfadiazina de prata 1%"), texto);
            assertTrue(texto.contains("Posologia / dose"), texto);
            assertTrue(texto.contains("A cada 12 horas"), texto);
            assertTrue(texto.contains("7 dias"), texto);
            assertTrue(texto.contains("Trocar o curativo apos a aplicacao"), texto);
            assertTrue(texto.contains("Ana Enfermeira"), texto);
        }

        @Test
        @DisplayName("cuidado: rotulos do cuidado e campos vazios omitidos")
        void cuidadoSemOpcionais() throws IOException {
            comAdminEMarca();
            Prescricao cuidado = medicamento();
            cuidado.setTipo(TipoPrescricao.CUIDADO);
            cuidado.setDescricao("Curativo com hidrocoloide");
            cuidado.setPosologia("Limpeza com SF 0,9%");
            cuidado.setFrequencia(" ");
            cuidado.setDuracao(null);
            cuidado.setOrientacoes(null);
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.of(cuidado));

            String texto = texto(service.gerarPdf(PACIENTE_UUID, PRESCRICAO_UUID));

            assertTrue(texto.contains("Prescrição de cuidado"), texto);
            assertTrue(texto.contains("Técnica / observações"), texto);
            assertFalse(texto.contains("Posologia"), texto);
            assertFalse(texto.contains("Frequência"), texto);
            assertFalse(texto.contains("Duração"), texto);
            assertFalse(texto.contains("Orientações"), texto);
        }

        @Test
        @DisplayName("paciente nao le prescricao de outro paciente")
        void semPermissao() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "PACIENTE"));

            assertThrows(UsuarioSemAutorizacaoException.class,
                    () -> service.gerarPdf(PACIENTE_UUID, PRESCRICAO_UUID));
            verify(prescricaoRepository, never()).findByUuidAndPacienteUuid(any(), any());
        }

        @Test
        @DisplayName("prescricao de outro paciente: nao encontrada")
        void naoEncontrada() {
            when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(OUTRO_UUID, "ADMIN"));
            when(prescricaoRepository.findByUuidAndPacienteUuid(PRESCRICAO_UUID, PACIENTE_UUID))
                    .thenReturn(Optional.empty());

            assertThrows(PrescricaoNaoEncontradaException.class,
                    () -> service.gerarPdf(PACIENTE_UUID, PRESCRICAO_UUID));
        }
    }
}
