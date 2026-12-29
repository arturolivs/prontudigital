package com.prontudigital.backend.prontuario.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioSemAutorizacaoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.compartilhado.documento.PdfBuilder;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.configuracao.servicos.MarcaDocumentoProvider;
import com.prontudigital.backend.prontuario.dto.PrescricaoRequestDTO;
import com.prontudigital.backend.prontuario.dto.PrescricaoResponseDTO;
import com.prontudigital.backend.prontuario.entidades.Prescricao;
import com.prontudigital.backend.prontuario.enums.TipoPrescricao;
import com.prontudigital.backend.prontuario.excecoes.PrescricaoNaoEncontradaException;
import com.prontudigital.backend.prontuario.repositorios.PrescricaoRepository;
import com.prontudigital.backend.prontuario.seguranca.ProntuarioPermissaoPolicy;
import com.prontudigital.backend.prontuario.servicos.PrescricaoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PrescricaoServiceImpl implements PrescricaoService {

    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    private final PrescricaoRepository prescricaoRepository;
    private final UsuarioService usuarioService;
    private final UsuarioContexto usuarioContexto;
    private final ProntuarioPermissaoPolicy permissaoPolicy;
    private final MarcaDocumentoProvider marcaProvider;

    @Override
    @Transactional(readOnly = true)
    public List<PrescricaoResponseDTO> listarPorPaciente(UUID pacienteUuid) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        if (!permissaoPolicy.podeVisualizar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("prescricao.nao-autorizado.visualizar"));
        }

        String pacienteNome = usuarioService.buscarPorUuid(pacienteUuid).nomeCompleto();
        return prescricaoRepository.findByPacienteUuidOrderByCriadoEmDesc(pacienteUuid).stream()
                .map(p -> toResponse(p, pacienteNome))
                .toList();
    }

    @Override
    @Transactional
    public PrescricaoResponseDTO registrar(UUID pacienteUuid, PrescricaoRequestDTO request) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        usuarioService.validarUsuarioExiste(pacienteUuid);

        if (!permissaoPolicy.podeEditar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("prescricao.nao-autorizado.registrar"));
        }

        Prescricao prescricao = Prescricao.builder()
                .pacienteUuid(pacienteUuid)
                .registradoPor(usuario.uuid())
                .build();
        aplicar(prescricao, request);

        Prescricao salva = prescricaoRepository.save(prescricao);
        log.info("Prescricao registrada para paciente {} por {}", pacienteUuid, usuario.uuid());
        return toResponse(salva, usuarioService.buscarPorUuid(pacienteUuid).nomeCompleto());
    }

    @Override
    @Transactional
    public PrescricaoResponseDTO atualizar(UUID pacienteUuid, UUID prescricaoUuid, PrescricaoRequestDTO request) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();

        if (!permissaoPolicy.podeEditar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("prescricao.nao-autorizado.alterar"));
        }

        Prescricao prescricao = buscarObrigatoria(prescricaoUuid, pacienteUuid);
        aplicar(prescricao, request);
        prescricao.setRegistradoPor(usuario.uuid());

        Prescricao salva = prescricaoRepository.save(prescricao);
        log.info("Prescricao {} atualizada para paciente {} por {}",
                prescricaoUuid, pacienteUuid, usuario.uuid());
        return toResponse(salva, usuarioService.buscarPorUuid(pacienteUuid).nomeCompleto());
    }

    @Override
    @Transactional
    public void excluir(UUID pacienteUuid, UUID prescricaoUuid) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();

        if (!permissaoPolicy.podeEditar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("prescricao.nao-autorizado.excluir"));
        }

        Prescricao prescricao = buscarObrigatoria(prescricaoUuid, pacienteUuid);
        prescricaoRepository.delete(prescricao);
        log.info("Prescricao {} excluida do paciente {} por {}",
                prescricaoUuid, pacienteUuid, usuario.uuid());
    }

    @Override
    @Transactional(readOnly = true)
    public ArquivoGerado gerarPdf(UUID pacienteUuid, UUID prescricaoUuid) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        if (!permissaoPolicy.podeVisualizar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("prescricao.nao-autorizado.visualizar"));
        }

        Prescricao prescricao = buscarObrigatoria(prescricaoUuid, pacienteUuid);
        return ArquivoGerado.de(
                "prescricao_" + prescricaoUuid,
                FormatoExportacao.PDF,
                montarPdf(prescricao));
    }

    // ── PDF ──────────────────────────────────────────────────────

    /**
     * Mesmo layout do atestado (cabecalho da clinica, assinatura de quem
     * registrou). Os rotulos acompanham o formulario: num cuidado, "posologia"
     * guarda a tecnica.
     */
    private byte[] montarPdf(Prescricao prescricao) {
        boolean medicamento = prescricao.getTipo() == TipoPrescricao.MEDICAMENTO;
        UsuarioDTO profissional = prescricao.getRegistradoPor() == null
                ? null : buscarUsuario(prescricao.getRegistradoPor());
        UsuarioDTO paciente = buscarUsuario(prescricao.getPacienteUuid());

        String subtitulo = "Registrada em " + prescricao.getCriadoEm().format(DATA_HORA);
        if (prescricao.getAtualizadoEm() != null) {
            subtitulo += " · atualizada em " + prescricao.getAtualizadoEm().format(DATA_HORA);
        }

        PdfBuilder pdf = new PdfBuilder(marcaProvider.obter(),
                medicamento ? "Prescrição de medicamento" : "Prescrição de cuidado")
                .subtitulo(subtitulo);

        pdf.secao("Paciente");
        pdf.campo("Nome", paciente == null
                ? Mensagens.get("prescricao.usuario-indisponivel")
                : paciente.nomeCompleto());

        pdf.secao("Prescrição");
        pdf.campo(medicamento ? "Medicamento" : "Cuidado", prescricao.getDescricao());
        campoOpcional(pdf, medicamento ? "Posologia / dose" : "Técnica / observações",
                prescricao.getPosologia());
        campoOpcional(pdf, "Frequência", prescricao.getFrequencia());
        campoOpcional(pdf, "Duração", prescricao.getDuracao());

        if (temTexto(prescricao.getOrientacoes())) {
            pdf.secao("Orientações ao paciente/cuidador");
            pdf.paragrafo(prescricao.getOrientacoes().trim());
        }

        if (profissional != null) {
            pdf.assinatura(profissional.nomeCompleto(), profissional.coren());
        }
        return pdf.gerar();
    }

    private void campoOpcional(PdfBuilder pdf, String rotulo, String valor) {
        if (temTexto(valor)) {
            pdf.campo(rotulo, valor.trim());
        }
    }

    private boolean temTexto(String valor) {
        return valor != null && !valor.isBlank();
    }

    /** Usuario removido ou inacessivel nao impede o documento. */
    private UsuarioDTO buscarUsuario(UUID uuid) {
        try {
            return usuarioService.buscarPorUuid(uuid);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Prescricao buscarObrigatoria(UUID prescricaoUuid, UUID pacienteUuid) {
        return prescricaoRepository.findByUuidAndPacienteUuid(prescricaoUuid, pacienteUuid)
                .orElseThrow(() -> new PrescricaoNaoEncontradaException(
                        Mensagens.get("prescricao.nao-encontrada")));
    }

    private void aplicar(Prescricao prescricao, PrescricaoRequestDTO request) {
        prescricao.setTipo(request.tipo());
        prescricao.setDescricao(request.descricao());
        prescricao.setPosologia(request.posologia());
        prescricao.setFrequencia(request.frequencia());
        prescricao.setDuracao(request.duracao());
        prescricao.setOrientacoes(request.orientacoes());
        prescricao.setAgendamentoUuid(request.agendamentoUuid());
    }

    private PrescricaoResponseDTO toResponse(Prescricao p, String pacienteNome) {
        return new PrescricaoResponseDTO(
                p.getUuid(),
                p.getPacienteUuid(),
                pacienteNome,
                p.getAgendamentoUuid(),
                p.getTipo(),
                p.getDescricao(),
                p.getPosologia(),
                p.getFrequencia(),
                p.getDuracao(),
                p.getOrientacoes(),
                p.getRegistradoPor(),
                p.getCriadoEm(),
                p.getAtualizadoEm());
    }
}
