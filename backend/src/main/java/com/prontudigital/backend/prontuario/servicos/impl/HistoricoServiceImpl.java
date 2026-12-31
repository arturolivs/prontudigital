package com.prontudigital.backend.prontuario.servicos.impl;

import com.prontudigital.backend.agendamento.entidades.Agendamento;
import com.prontudigital.backend.agendamento.entidades.EvolucaoCurativo;
import com.prontudigital.backend.agendamento.entidades.EvolucaoEnfermagem;
import com.prontudigital.backend.agendamento.enums.TipoAgendamento;
import com.prontudigital.backend.agendamento.repositorios.AgendamentoRepository;
import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioSemAutorizacaoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.prontuario.dto.HistoricoItemDTO;
import com.prontudigital.backend.prontuario.entidades.Anexo;
import com.prontudigital.backend.prontuario.entidades.Prescricao;
import com.prontudigital.backend.prontuario.enums.TipoHistorico;
import com.prontudigital.backend.prontuario.repositorios.AnexoRepository;
import com.prontudigital.backend.prontuario.repositorios.PrescricaoRepository;
import com.prontudigital.backend.prontuario.seguranca.ProntuarioPermissaoPolicy;
import com.prontudigital.backend.prontuario.servicos.HistoricoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class HistoricoServiceImpl implements HistoricoService {

    private final AgendamentoRepository agendamentoRepository;
    private final PrescricaoRepository prescricaoRepository;
    private final AnexoRepository anexoRepository;
    private final UsuarioContexto usuarioContexto;
    private final ProntuarioPermissaoPolicy permissaoPolicy;

    // Em caso de empate (ex.: evolucao ancorada no inicio do agendamento), o
    // agendamento fica abaixo dos registros dele, como raiz do fluxo.
    private static final Comparator<HistoricoItemDTO> POR_DATA_DESC =
            Comparator.comparing(HistoricoItemDTO::data,
                            Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                    .thenComparing(i -> i.tipo() == TipoHistorico.AGENDAMENTO);

    @Override
    @Transactional(readOnly = true)
    public List<HistoricoItemDTO> montarHistorico(UUID pacienteUuid) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        if (!permissaoPolicy.podeVisualizar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("historico.nao-autorizado.visualizar"));
        }

        List<Agendamento> agendamentos =
                agendamentoRepository.findByPacienteUuidOrderByInicioEmDesc(pacienteUuid);

        // agendamento -> avaliacao de origem, para agrupar cada item no fluxo
        // "avaliacao -> tratamentos" a que pertence.
        Map<UUID, UUID> avaliacaoPorAgendamento = new HashMap<>();
        agendamentos.forEach(a -> {
            UUID avaliacao = avaliacaoDe(a);
            if (a.getUuid() != null && avaliacao != null) {
                avaliacaoPorAgendamento.put(a.getUuid(), avaliacao);
            }
        });

        Stream<HistoricoItemDTO> deAgendamentos = agendamentos.stream().map(this::itemAgendamento);
        Stream<HistoricoItemDTO> deEvolucoesEnfermagem = agendamentos.stream()
                .filter(a -> a.getEvolucaoEnfermagem() != null)
                .map(this::itemEvolucaoEnfermagem);
        Stream<HistoricoItemDTO> deEvolucoesCurativos = agendamentos.stream()
                .filter(a -> a.getEvolucaoCurativo() != null)
                .map(this::itemEvolucaoCurativo);
        Stream<HistoricoItemDTO> dePrescricoes =
                prescricaoRepository.findByPacienteUuidOrderByCriadoEmDesc(pacienteUuid)
                        .stream().map(p -> itemPrescricao(p, avaliacaoPorAgendamento));
        Stream<HistoricoItemDTO> deAnexos =
                anexoRepository.findByPacienteUuidOrderByCriadoEmDesc(pacienteUuid)
                        .stream().map(a -> itemAnexo(a, avaliacaoPorAgendamento));

        return Stream.of(deAgendamentos, deEvolucoesEnfermagem, deEvolucoesCurativos,
                        dePrescricoes, deAnexos)
                .flatMap(s -> s)
                .sorted(POR_DATA_DESC)
                .collect(Collectors.toList());
    }

    private HistoricoItemDTO itemAgendamento(Agendamento a) {
        String procedimento = a.getProcedimento() != null
                ? a.getProcedimento().getNome()
                : (a.getTipoProcedimento() != null ? String.valueOf(a.getTipoProcedimento()) : null);
        String titulo = procedimento != null
                ? a.getTipo() + " — " + procedimento
                : String.valueOf(a.getTipo());
        return new HistoricoItemDTO(
                TipoHistorico.AGENDAMENTO,
                a.getInicioEm(),
                titulo,
                String.valueOf(a.getStatus()),
                a.getUuid(),
                a.getUuid(),
                avaliacaoDe(a));
    }

    /**
     * Avaliacao que origina o fluxo do agendamento: a propria, se ele for uma
     * avaliacao; a vinculada, se for um tratamento; nula caso contrario.
     */
    private UUID avaliacaoDe(Agendamento a) {
        if (a.getTipo() == TipoAgendamento.AVALIACAO) {
            return a.getUuid();
        }
        return a.getAvaliacao() != null ? a.getAvaliacao().getUuid() : null;
    }

    private HistoricoItemDTO itemEvolucaoEnfermagem(Agendamento a) {
        EvolucaoEnfermagem ev = a.getEvolucaoEnfermagem();
        return new HistoricoItemDTO(
                TipoHistorico.EVOLUCAO,
                a.getInicioEm(),
                Mensagens.get("historico.evolucao-enfermagem.titulo"),
                juntar(ev.getLocalizacaoAnatomica(), ev.getDiagnosticoMedico()),
                null,
                a.getUuid(),
                avaliacaoDe(a));
    }

    private HistoricoItemDTO itemEvolucaoCurativo(Agendamento a) {
        EvolucaoCurativo ev = a.getEvolucaoCurativo();
        return new HistoricoItemDTO(
                TipoHistorico.EVOLUCAO,
                a.getInicioEm(),
                Mensagens.get("historico.evolucao-curativo.titulo"),
                juntar(ev.getCoberturaPrimaria(), ev.getObservacoes()),
                null,
                a.getUuid(),
                avaliacaoDe(a));
    }

    private HistoricoItemDTO itemPrescricao(Prescricao p, Map<UUID, UUID> avaliacaoPorAgendamento) {
        return new HistoricoItemDTO(
                TipoHistorico.PRESCRICAO,
                p.getCriadoEm(),
                p.getDescricao(),
                juntar(p.getPosologia(), p.getFrequencia()),
                p.getUuid(),
                p.getAgendamentoUuid(),
                avaliacaoDoAgendamento(p.getAgendamentoUuid(), avaliacaoPorAgendamento));
    }

    private HistoricoItemDTO itemAnexo(Anexo a, Map<UUID, UUID> avaliacaoPorAgendamento) {
        return new HistoricoItemDTO(
                TipoHistorico.ANEXO,
                a.getCriadoEm(),
                a.getNomeOriginal(),
                a.getTipoConteudo(),
                a.getUuid(),
                a.getAgendamentoUuid(),
                avaliacaoDoAgendamento(a.getAgendamentoUuid(), avaliacaoPorAgendamento));
    }

    private UUID avaliacaoDoAgendamento(UUID agendamentoUuid, Map<UUID, UUID> avaliacaoPorAgendamento) {
        return agendamentoUuid != null ? avaliacaoPorAgendamento.get(agendamentoUuid) : null;
    }

    /** Concatena os trechos nao vazios com " · ", ignorando nulos/brancos. */
    private String juntar(String... partes) {
        String texto = Arrays.stream(partes)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining(" · "));
        return texto.isBlank() ? null : texto;
    }
}
