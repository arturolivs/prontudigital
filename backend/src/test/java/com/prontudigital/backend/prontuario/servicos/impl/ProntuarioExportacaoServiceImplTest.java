package com.prontudigital.backend.prontuario.servicos.impl;

import com.prontudigital.backend.agendamento.entidades.Agendamento;
import com.prontudigital.backend.agendamento.entidades.EvolucaoCurativo;
import com.prontudigital.backend.agendamento.entidades.EvolucaoEnfermagem;
import com.prontudigital.backend.agendamento.enums.AvaliacaoEvolucao;
import com.prontudigital.backend.agendamento.enums.StatusAgendamento;
import com.prontudigital.backend.agendamento.enums.TecidoLeito;
import com.prontudigital.backend.agendamento.enums.TipoAgendamento;
import com.prontudigital.backend.agendamento.enums.TipoFerida;
import com.prontudigital.backend.agendamento.repositorios.AgendamentoRepository;
import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioSemAutorizacaoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.MarcaDocumento;
import com.prontudigital.backend.configuracao.servicos.MarcaDocumentoProvider;
import com.prontudigital.backend.prontuario.entidades.Anamnese;
import com.prontudigital.backend.prontuario.entidades.Prescricao;
import com.prontudigital.backend.prontuario.enums.TipoPrescricao;
import com.prontudigital.backend.prontuario.repositorios.AnamneseRepository;
import com.prontudigital.backend.prontuario.repositorios.AnexoRepository;
import com.prontudigital.backend.prontuario.repositorios.AtestadoRepository;
import com.prontudigital.backend.prontuario.repositorios.PrescricaoRepository;
import com.prontudigital.backend.prontuario.seguranca.ProntuarioPermissaoPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProntuarioExportacaoServiceImpl")
class ProntuarioExportacaoServiceImplTest {

    private static final UUID PACIENTE_UUID = UUID.randomUUID();
    private static final UUID PROFISSIONAL_UUID = UUID.randomUUID();

    @Mock private AgendamentoRepository agendamentoRepository;
    @Mock private AnamneseRepository anamneseRepository;
    @Mock private PrescricaoRepository prescricaoRepository;
    @Mock private AtestadoRepository atestadoRepository;
    @Mock private AnexoRepository anexoRepository;
    @Mock private UsuarioService usuarioService;
    @Mock private UsuarioContexto usuarioContexto;
    @Mock private ProntuarioPermissaoPolicy permissaoPolicy;
    @Mock private MarcaDocumentoProvider marcaProvider;

    private ProntuarioExportacaoServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProntuarioExportacaoServiceImpl(
                agendamentoRepository, anamneseRepository, prescricaoRepository,
                atestadoRepository, anexoRepository, usuarioService, usuarioContexto,
                permissaoPolicy, marcaProvider);

        when(marcaProvider.obter()).thenReturn(MarcaDocumento.padrao("Clinica de Teste"));
        when(usuarioContexto.getUsuarioAtual()).thenReturn(UsuarioDTO.builder()
                .uuid(PROFISSIONAL_UUID)
                .perfis(Set.of("PROFISSIONAL"))
                .build());
        when(usuarioService.buscarPorUuid(PACIENTE_UUID)).thenReturn(UsuarioDTO.builder()
                .uuid(PACIENTE_UUID)
                .nomeCompleto("Maria da Silva")
                .cpf("123.456.789-00")
                .build());
        when(usuarioService.buscarPorUuid(PROFISSIONAL_UUID)).thenReturn(UsuarioDTO.builder()
                .nomeCompleto("Enf. Ana Souza")
                .build());
        when(permissaoPolicy.podeVisualizar(any(), any())).thenReturn(true);
        when(anamneseRepository.findByPacienteUuid(PACIENTE_UUID)).thenReturn(Optional.empty());
    }

    private static String texto(ArquivoGerado arquivo) throws IOException {
        PdfReader leitor = new PdfReader(arquivo.conteudo());
        PdfTextExtractor extrator = new PdfTextExtractor(leitor);
        StringBuilder sb = new StringBuilder();
        for (int pagina = 1; pagina <= leitor.getNumberOfPages(); pagina++) {
            sb.append(extrator.getTextFromPage(pagina)).append('\n');
        }
        return sb.toString();
    }

    private Agendamento agendamento(LocalDateTime inicio) {
        return Agendamento.builder()
                .uuid(UUID.randomUUID())
                .pacienteUuid(PACIENTE_UUID)
                .profissionalUuid(PROFISSIONAL_UUID)
                .inicioEm(inicio)
                .fimEm(inicio.plusHours(1))
                .tipo(TipoAgendamento.AVALIACAO)
                .status(StatusAgendamento.REALIZADO)
                .build();
    }

    @Test
    @DisplayName("sem acesso ao paciente: recusa e nao consulta nada")
    void deveRecusarSemPermissao() {
        when(permissaoPolicy.podeVisualizar(any(), any())).thenReturn(false);

        assertThrows(UsuarioSemAutorizacaoException.class,
                () -> service.gerarPdf(PACIENTE_UUID));
        verifyNoInteractions(agendamentoRepository, prescricaoRepository);
    }

    @Test
    @DisplayName("gera PDF com paciente, fichas dos atendimentos e prescricoes")
    void deveGerarPdfComTodasAsSecoes() throws IOException {
        Agendamento avaliacao = agendamento(LocalDateTime.of(2026, 12, 1, 9, 0));
        avaliacao.setEvolucaoEnfermagem(EvolucaoEnfermagem.builder()
                .localizacaoAnatomica("Maleolo medial esquerdo")
                .tipoFerida(TipoFerida.ULCERA_VENOSA)
                .comprimento(new BigDecimal("3.50"))
                .comorbDiabetes(true)
                .comorbNeuropatia(true)
                .tecidoLeito(TecidoLeito.GRANULACAO)
                .build());

        Agendamento tratamento = agendamento(LocalDateTime.of(2026, 12, 8, 9, 0));
        tratamento.setTipo(TipoAgendamento.TRATAMENTO);
        tratamento.setEvolucaoCurativo(EvolucaoCurativo.builder()
                .coberturaPrimaria("Hidrocoloide")
                .evolucao(AvaliacaoEvolucao.MELHORA)
                .build());

        when(agendamentoRepository.findByPacienteUuidOrderByInicioEmDesc(PACIENTE_UUID))
                .thenReturn(List.of(tratamento, avaliacao));
        when(prescricaoRepository.findByPacienteUuidOrderByCriadoEmDesc(PACIENTE_UUID))
                .thenReturn(List.of(Prescricao.builder()
                        .tipo(TipoPrescricao.MEDICAMENTO)
                        .descricao("Dipirona 500mg")
                        .posologia("1 comprimido")
                        .criadoEm(LocalDateTime.of(2026, 12, 1, 10, 0))
                        .build()));

        ArquivoGerado arquivo = service.gerarPdf(PACIENTE_UUID);

        assertEquals("application/pdf", arquivo.contentType());
        assertEquals("prontuario_maria_da_silva.pdf", arquivo.nomeArquivo());

        String texto = texto(arquivo);
        assertTrue(texto.contains("Maria da Silva"));
        assertTrue(texto.contains("123.456.789-00"));
        assertTrue(texto.contains("Enf. Ana Souza"));
        assertTrue(texto.contains("Maleolo medial esquerdo"));
        assertTrue(texto.contains("Úlcera venosa"), "enum sai com o rotulo da tela");
        assertTrue(texto.contains("3,5 cm"), "decimal no formato brasileiro");
        assertTrue(texto.contains("Diabetes mellitus, Neuropatia"),
                "checkboxes marcados numa linha so");
        assertTrue(texto.contains("Hidrocoloide"));
        assertTrue(texto.contains("Melhora"));
        assertTrue(texto.contains("Dipirona 500mg"));
        assertTrue(texto.contains("Nenhum atestado emitido."));

        assertTrue(texto.indexOf("01/12/2026") < texto.indexOf("08/12/2026"),
                "atendimentos em ordem cronologica");
    }

    @Test
    @DisplayName("anamnese: grupos vazios ficam de fora e sim/nao mostra o detalhe")
    void deveEscreverAnamneseSemGruposVazios() throws IOException {
        when(agendamentoRepository.findByPacienteUuidOrderByInicioEmDesc(PACIENTE_UUID))
                .thenReturn(List.of());
        when(anamneseRepository.findByPacienteUuid(PACIENTE_UUID))
                .thenReturn(Optional.of(Anamnese.builder()
                        .motivoConsulta("Ferida que nao cicatriza")
                        .diabetesMellitus(true)
                        .diabetesMellitusDetalhe("Tipo 2")
                        .tabagismo(false)
                        .build()));

        String texto = texto(service.gerarPdf(PACIENTE_UUID));

        assertTrue(texto.contains("Ferida que nao cicatriza"));
        assertTrue(texto.contains("Sim — Tipo 2"));
        assertTrue(texto.contains("Tabagismo: Não"));
        assertFalse(texto.contains("Mobilidade e funcionalidade"),
                "grupo sem nenhum campo preenchido nao aparece");
        assertTrue(texto.contains("Nenhum atendimento registrado."));
    }
}
