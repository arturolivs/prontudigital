package com.prontudigital.backend.prontuario.servicos.impl;

import com.prontudigital.backend.agendamento.entidades.Agendamento;
import com.prontudigital.backend.agendamento.entidades.EvolucaoCurativo;
import com.prontudigital.backend.agendamento.entidades.EvolucaoEnfermagem;
import com.prontudigital.backend.agendamento.enums.AvaliacaoEvolucao;
import com.prontudigital.backend.agendamento.enums.BordasFerida;
import com.prontudigital.backend.agendamento.enums.ExsudatoTime;
import com.prontudigital.backend.agendamento.enums.InfeccaoInflamacao;
import com.prontudigital.backend.agendamento.enums.InfeccaoInflamacaoCurativo;
import com.prontudigital.backend.agendamento.enums.LocalAtendimento;
import com.prontudigital.backend.agendamento.enums.StatusAgendamento;
import com.prontudigital.backend.agendamento.enums.TecidoLeito;
import com.prontudigital.backend.agendamento.enums.TipoAgendamento;
import com.prontudigital.backend.agendamento.enums.TipoDesbridamento;
import com.prontudigital.backend.agendamento.enums.TipoFerida;
import com.prontudigital.backend.agendamento.enums.TipoLimpeza;
import com.prontudigital.backend.agendamento.enums.TipoProcedimento;
import com.prontudigital.backend.agendamento.repositorios.AgendamentoRepository;
import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioSemAutorizacaoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.compartilhado.documento.PdfBuilder;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.configuracao.servicos.MarcaDocumentoProvider;
import com.prontudigital.backend.prontuario.entidades.Anamnese;
import com.prontudigital.backend.prontuario.entidades.Anexo;
import com.prontudigital.backend.prontuario.entidades.Atestado;
import com.prontudigital.backend.prontuario.entidades.Prescricao;
import com.prontudigital.backend.prontuario.enums.RedeApoio;
import com.prontudigital.backend.prontuario.enums.TipoAtestado;
import com.prontudigital.backend.prontuario.enums.TipoPrescricao;
import com.prontudigital.backend.prontuario.repositorios.AnamneseRepository;
import com.prontudigital.backend.prontuario.repositorios.AnexoRepository;
import com.prontudigital.backend.prontuario.repositorios.AtestadoRepository;
import com.prontudigital.backend.prontuario.repositorios.PrescricaoRepository;
import com.prontudigital.backend.prontuario.seguranca.ProntuarioPermissaoPolicy;
import com.prontudigital.backend.prontuario.servicos.ProntuarioExportacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Prontuario completo em PDF. Segue a organizacao e os rotulos das fichas da
 * tela de procedimento, para o documento ler como o que o profissional
 * preencheu. Campos vazios ficam de fora: uma ficha com metade dos campos em
 * branco viraria uma pagina de tracos.
 */
@Service
@RequiredArgsConstructor
public class ProntuarioExportacaoServiceImpl implements ProntuarioExportacaoService {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Mesmos textos das opcoes da tela (frontend: FichaEnfermagem, page.tsx...). */
    private static final Map<Enum<?>, String> ROTULOS = Map.ofEntries(
            Map.entry(TipoAgendamento.AVALIACAO, "Avaliação"),
            Map.entry(TipoAgendamento.TRATAMENTO, "Tratamento"),
            Map.entry(StatusAgendamento.AGENDADO, "Agendado"),
            Map.entry(StatusAgendamento.CONFIRMADO, "Confirmado"),
            Map.entry(StatusAgendamento.CANCELADO, "Cancelado"),
            Map.entry(StatusAgendamento.REMARCADO, "Remarcado"),
            Map.entry(StatusAgendamento.REALIZADO, "Realizado"),
            Map.entry(StatusAgendamento.NAO_COMPARECEU, "Não compareceu"),
            Map.entry(TipoProcedimento.PODIATRIA, "Podiatria"),
            Map.entry(TipoProcedimento.TRATAMENTO_FERIDAS, "Tratamento de Feridas"),
            Map.entry(LocalAtendimento.CLINICA, "Clínica"),
            Map.entry(LocalAtendimento.RESIDENCIAL, "Residencial"),
            Map.entry(TipoFerida.CIRURGICA, "Cirúrgica"),
            Map.entry(TipoFerida.TRAUMATICA, "Traumática"),
            Map.entry(TipoFerida.ULCERA_VENOSA, "Úlcera venosa"),
            Map.entry(TipoFerida.LESAO_PRESSAO, "Lesão por pressão (classificação NPIAP)"),
            Map.entry(TipoFerida.PE_DIABETICO, "Pé diabético"),
            Map.entry(TipoFerida.OUTRA, "Outra"),
            Map.entry(TecidoLeito.GRANULACAO, "Granulação"),
            Map.entry(TecidoLeito.ESFACELO, "Esfacelo"),
            Map.entry(TecidoLeito.NECROSE, "Necrose"),
            Map.entry(TecidoLeito.EPITELIZACAO, "Epitelização"),
            Map.entry(InfeccaoInflamacao.AUSENTE, "Ausente"),
            Map.entry(InfeccaoInflamacao.EXSUDATO_PURULENTO, "Exsudato purulento"),
            Map.entry(InfeccaoInflamacao.ODOR, "Odor"),
            Map.entry(InfeccaoInflamacao.DOR, "Dor"),
            Map.entry(InfeccaoInflamacaoCurativo.AUSENTE, "0 — Ausente"),
            Map.entry(InfeccaoInflamacaoCurativo.LOCAL, "1 — Local"),
            Map.entry(InfeccaoInflamacaoCurativo.SISTEMICA, "2 — Sistêmica"),
            Map.entry(ExsudatoTime.AUSENTE, "Ausente"),
            Map.entry(ExsudatoTime.PEQUENO, "Pequeno"),
            Map.entry(ExsudatoTime.MODERADO, "Moderado"),
            Map.entry(ExsudatoTime.INTENSO, "Intenso"),
            Map.entry(BordasFerida.INTEGRAS, "Íntegras"),
            Map.entry(BordasFerida.MACERADAS, "Maceradas"),
            Map.entry(BordasFerida.DESCOLADAS, "Descoladas"),
            Map.entry(BordasFerida.EPITELIZANDO, "Epitelizando"),
            Map.entry(TipoLimpeza.SF_09, "SF 0,9%"),
            Map.entry(TipoLimpeza.OUTRO, "Outro"),
            Map.entry(TipoDesbridamento.NAO, "Não"),
            Map.entry(TipoDesbridamento.AUTOLITICO, "Autolítico"),
            Map.entry(TipoDesbridamento.INSTRUMENTAL, "Instrumental"),
            Map.entry(TipoDesbridamento.ENZIMATICO, "Enzimático"),
            Map.entry(AvaliacaoEvolucao.MELHORA, "Melhora"),
            Map.entry(AvaliacaoEvolucao.ESTAVEL, "Estável"),
            Map.entry(AvaliacaoEvolucao.PIORA, "Piora"),
            Map.entry(RedeApoio.CUIDADOR, "Cuidador"),
            Map.entry(RedeApoio.FAMILIAR_RESPONSAVEL, "Familiar responsável"),
            Map.entry(RedeApoio.CONDICOES_CURATIVOS_CASA,
                    "Condições para realizar curativos em casa"),
            Map.entry(TipoPrescricao.MEDICAMENTO, "Medicamento"),
            Map.entry(TipoPrescricao.CUIDADO, "Cuidado de enfermagem"),
            Map.entry(TipoAtestado.COMPARECIMENTO, "Comparecimento"),
            Map.entry(TipoAtestado.AFASTAMENTO, "Afastamento"));

    private final AgendamentoRepository agendamentoRepository;
    private final AnamneseRepository anamneseRepository;
    private final PrescricaoRepository prescricaoRepository;
    private final AtestadoRepository atestadoRepository;
    private final AnexoRepository anexoRepository;
    private final UsuarioService usuarioService;
    private final UsuarioContexto usuarioContexto;
    private final ProntuarioPermissaoPolicy permissaoPolicy;
    private final MarcaDocumentoProvider marcaProvider;

    @Override
    @Transactional(readOnly = true)
    public ArquivoGerado gerarPdf(UUID pacienteUuid) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        if (!permissaoPolicy.podeVisualizar(usuario, pacienteUuid)) {
            throw new UsuarioSemAutorizacaoException(
                    Mensagens.get("historico.nao-autorizado.visualizar"));
        }

        Map<UUID, String> nomes = new HashMap<>();
        UsuarioDTO paciente = buscarUsuario(pacienteUuid);
        String nomePaciente = paciente != null && paciente.nomeCompleto() != null
                ? paciente.nomeCompleto()
                : Mensagens.get("atestado.usuario-indisponivel");

        PdfBuilder pdf = new PdfBuilder(marcaProvider.obter(), "Prontuário do paciente")
                .subtitulo(nomePaciente);

        escreverPaciente(pdf, nomePaciente, paciente);
        anamneseRepository.findByPacienteUuid(pacienteUuid)
                .ifPresent(a -> escreverAnamnese(pdf, a));
        escreverAtendimentos(pdf, pacienteUuid, nomes);
        escreverPrescricoes(pdf, pacienteUuid);
        escreverAtestados(pdf, pacienteUuid, nomes);
        escreverAnexos(pdf, pacienteUuid);

        return ArquivoGerado.de(
                "prontuario_" + nomeArquivo(nomePaciente),
                FormatoExportacao.PDF,
                pdf.gerar());
    }

    // ── Paciente ─────────────────────────────────────────────────

    private void escreverPaciente(PdfBuilder pdf, String nome, UsuarioDTO paciente) {
        pdf.secao("Paciente");
        pdf.campo("Nome", nome);
        if (paciente == null) {
            return;
        }
        campoSePreenchido(pdf, "CPF", paciente.cpf());
        campoSePreenchido(pdf, "Data de nascimento", data(paciente.dataNascimento()));
        campoSePreenchido(pdf, "Telefone", paciente.telefone());
        campoSePreenchido(pdf, "E-mail", paciente.email());
    }

    // ── Anamnese ─────────────────────────────────────────────────

    private void escreverAnamnese(PdfBuilder pdf, Anamnese a) {
        pdf.secao("Anamnese");

        new Grupo("Identificação do paciente")
                .campo("Profissão", a.getProfissao())
                .campo("Responsável / cuidador", a.getResponsavelCuidador())
                .escrever(pdf);

        new Grupo("Queixa principal e história da ferida")
                .campo("Motivo da consulta", a.getMotivoConsulta())
                .campo("Tempo de existência da ferida", a.getTempoExistenciaFerida())
                .campo("Data aproximada de início", data(a.getDataInicioAproximada()))
                .campo("Como a ferida surgiu", a.getComoFeridaSurgiu())
                .campo("Tratamentos anteriores realizados", a.getTratamentosAnteriores())
                .campo("Uso de curativos prévios", a.getCurativosPrevios())
                .escrever(pdf);

        new Grupo("Histórico de saúde")
                .simNao("Diabetes mellitus", a.getDiabetesMellitus(),
                        a.getDiabetesMellitusDetalhe())
                .simNao("Hipertensão arterial", a.getHipertensaoArterial(),
                        a.getHipertensaoArterialDetalhe())
                .simNao("Doença venosa crônica", a.getDoencaVenosaCronica(),
                        a.getDoencaVenosaCronicaDetalhe())
                .simNao("Doença arterial periférica", a.getDoencaArterialPeriferica(),
                        a.getDoencaArterialPerifericaDetalhe())
                .simNao("Insuficiência renal", a.getInsuficienciaRenal(),
                        a.getInsuficienciaRenalDetalhe())
                .simNao("Câncer", a.getCancer(), a.getCancerDetalhe())
                .simNao("Problemas neurológicos", a.getProblemasNeurologicos(),
                        a.getProblemasNeurologicosDetalhe())
                .simNao("Histórico de cirurgias", a.getHistoricoCirurgias(),
                        a.getHistoricoCirurgiasDetalhe())
                .escrever(pdf);

        new Grupo("Medicamentos e alergias")
                .marcados("Medicamentos em uso",
                        marcado(a.getMedAntibioticos(), "Antibióticos"),
                        marcado(a.getMedAnticoagulantes(), "Anticoagulantes"),
                        marcado(a.getMedCorticoides(), "Corticoides"),
                        marcado(a.getMedInsulinaHipoglicemiantes(),
                                "Insulina / hipoglicemiantes"),
                        marcado(a.getMedOutrosContinuos(), "Outros medicamentos contínuos"))
                .marcados("Alergias",
                        marcado(a.getAlergiaMedicamentos(), "Medicamentos"),
                        marcado(a.getAlergiaProdutosTopicos(), "Produtos tópicos"),
                        marcado(a.getAlergiaCurativosAdesivos(), "Curativos ou adesivos"))
                .escrever(pdf);

        new Grupo("Hábitos de vida")
                .simNao("Tabagismo", a.getTabagismo(), null)
                .simNao("Consumo de álcool", a.getConsumoAlcool(), null)
                .campo("Alimentação / estado nutricional", a.getAlimentacaoEstadoNutricional())
                .simNao("Ingestão hídrica", a.getIngestaoHidrica(),
                        a.getIngestaoHidricaDetalhe())
                .escrever(pdf);

        new Grupo("Mobilidade e funcionalidade")
                .simNao("Deambula sozinho", a.getDeambulaSozinho(),
                        a.getDeambulaSozinhoDetalhe())
                .simNao("Acamado ou cadeirante", a.getAcamadoOuCadeirante(),
                        a.getAcamadoOuCadeiranteDetalhe())
                .simNao("Uso de dispositivos", a.getUsoDispositivos(),
                        a.getUsoDispositivosDetalhe())
                .simNao("Mudança de posição no leito", a.getMudancaPosicaoLeito(),
                        a.getMudancaPosicaoLeitoDetalhe())
                .escrever(pdf);

        new Grupo("Exames, rede de apoio e acompanhamento")
                .simNao("Exames recentes", a.getExamesRecentes(), null)
                .campo("Rede de apoio", rotulo(a.getRedeApoio()))
                .simNao("Acompanhamento médico", a.getAcompanhamentoMedico(),
                        a.getAcompanhamentoMedicoDetalhe())
                .escrever(pdf);
    }

    // ── Atendimentos ─────────────────────────────────────────────

    private void escreverAtendimentos(PdfBuilder pdf, UUID pacienteUuid, Map<UUID, String> nomes) {
        // Ordem cronologica: o prontuario le como a historia do tratamento.
        List<Agendamento> agendamentos =
                agendamentoRepository.findByPacienteUuidOrderByInicioEmDesc(pacienteUuid)
                        .stream()
                        .sorted(Comparator.comparing(Agendamento::getInicioEm,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                        .toList();

        if (agendamentos.isEmpty()) {
            pdf.secao("Atendimentos");
            pdf.paragrafo("Nenhum atendimento registrado.");
            return;
        }

        for (Agendamento a : agendamentos) {
            pdf.secao("Atendimento — " + tituloAtendimento(a));
            pdf.campo("Status", rotulo(a.getStatus()));
            campoSePreenchido(pdf, "Profissional", nome(a.getProfissionalUuid(), nomes));
            campoSePreenchido(pdf, "Local", rotulo(a.getLocalAtendimento()));
            if (Boolean.TRUE.equals(a.getPacienteAcamado())) {
                pdf.campo("Paciente acamado", "Sim");
            }
            if (a.getEvolucaoEnfermagem() != null) {
                escreverEvolucaoEnfermagem(pdf, a.getEvolucaoEnfermagem());
            }
            if (a.getEvolucaoCurativo() != null) {
                escreverEvolucaoCurativo(pdf, a.getEvolucaoCurativo());
            }
        }
    }

    private String tituloAtendimento(Agendamento a) {
        String procedimento = a.getProcedimento() != null
                ? a.getProcedimento().getNome()
                : rotulo(a.getTipoProcedimento());
        return Stream.of(dataHora(a.getInicioEm()), rotulo(a.getTipo()), procedimento)
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" · "));
    }

    /** Ficha de Evolução de Enfermagem — mesmas seções da tela (1 a 6). */
    private void escreverEvolucaoEnfermagem(PdfBuilder pdf, EvolucaoEnfermagem e) {
        new Grupo("1. Dados da avaliação")
                .campo("Data", data(e.getDataAvaliacao()))
                .campo("Hora", hora(e.getHoraAvaliacao()))
                .campo("Diagnóstico médico", e.getDiagnosticoMedico())
                .marcados("Comorbidades",
                        marcado(e.getComorbDiabetes(), "Diabetes mellitus"),
                        marcado(e.getComorbHipertensao(), "Hipertensão arterial sistêmica"),
                        marcado(e.getComorbDoencaVascular(), "Doença vascular"),
                        marcado(e.getComorbNeuropatia(), "Neuropatia"),
                        marcado(e.getComorbOutras(), comDetalhe("Outras",
                                e.getComorbOutrasDetalhe())))
                .campo("Uso de medicamentos relevantes", e.getMedicamentosRelevantes())
                .escrever(pdf);

        new Grupo("2. Avaliação da ferida")
                .campo("Localização anatômica", e.getLocalizacaoAnatomica())
                .campo("Tipo de ferida", e.getTipoFerida() == TipoFerida.OUTRA
                        ? comDetalhe(rotulo(e.getTipoFerida()), e.getTipoFeridaOutra())
                        : rotulo(e.getTipoFerida()))
                .campo("Dimensões", e.getDimensoes())
                .campo("Comprimento", cm(e.getComprimento()))
                .campo("Largura", cm(e.getLargura()))
                .campo("Profundidade", cm(e.getProfundidade()))
                .simNao("Tunelização", e.getTunelizacao(), null)
                .simNao("Descolamento", e.getDescolamento(), null)
                .campo("T — Tecido no leito", rotulo(e.getTecidoLeito()))
                .campo("I — Infecção/inflamação", rotulo(e.getInfeccaoInflamacao()))
                .campo("M — Exsudato", comDetalhe(rotulo(e.getExsudato()), e.getExsudatoTipo()))
                .campo("E — Bordas", rotulo(e.getBordas()))
                .campo("Pele perilesional", e.getPelePerilesional())
                .campo("Dor (escala 0–10)", e.getDorEscala())
                .campo("Sinais vitais", e.getSinaisVitais())
                .campo("PA", e.getPa())
                .campo("FC", e.getFc())
                .campo("FR", e.getFr())
                .campo("Temp", e.getTemp())
                .escrever(pdf);

        new Grupo("3. Diagnósticos de enfermagem")
                .marcados("Diagnósticos",
                        marcado(e.getDiagIntegridadePele(), "Integridade da pele prejudicada"),
                        marcado(e.getDiagIntegridadeTissular(),
                                "Integridade tissular prejudicada"),
                        marcado(e.getDiagRiscoInfeccao(), "Risco de infecção"),
                        marcado(e.getDiagPerfusaoIneficaz(), "Perfusão periférica ineficaz"),
                        marcado(e.getDiagDorAguda(), "Dor aguda"))
                .campo("Outros diagnósticos", e.getDiagOutros())
                .escrever(pdf);

        new Grupo("4. Conduta realizada")
                .campo("Limpeza", e.getLimpeza() == TipoLimpeza.OUTRO
                        ? comDetalhe(rotulo(e.getLimpeza()), e.getLimpezaOutro())
                        : rotulo(e.getLimpeza()))
                .campo("Desbridamento", rotulo(e.getDesbridamento()))
                .campo("Cobertura primária", e.getCoberturaPrimaria())
                .campo("Cobertura secundária", e.getCoberturaSecundaria())
                .campo("Fixação", e.getFixacao())
                .campo("Orientações ao paciente", e.getOrientacoesPaciente())
                .escrever(pdf);

        new Grupo("5. Avaliação da evolução")
                .campo("Evolução", rotulo(e.getAvaliacaoEvolucao()))
                .simNao("Redução da área", e.getReducaoArea(), null)
                .campo("Observações", e.getObservacoes())
                .escrever(pdf);

        new Grupo("6. Plano")
                .marcados("Plano",
                        marcado(e.getPlanoManterConduta(), "Manter conduta"),
                        marcado(e.getPlanoAjustarCobertura(), "Ajustar cobertura"),
                        marcado(e.getPlanoAvaliacaoMedica(), "Solicitar avaliação médica"),
                        marcado(e.getPlanoSolicitarExames(), "Solicitar exames"),
                        marcado(e.getPlanoEncaminhamento(), "Encaminhamento"))
                .campo("Retorno em", e.getRetornoDias() == null
                        ? null : e.getRetornoDias() + " dia(s)")
                .escrever(pdf);
    }

    /** Evolução Diária – Curativos — mesmas seções da tela (1 a 4). */
    private void escreverEvolucaoCurativo(PdfBuilder pdf, EvolucaoCurativo c) {
        new Grupo("1. Avaliação diária da ferida")
                .campo("Comprimento", cm(c.getComprimento()))
                .campo("Largura", cm(c.getLargura()))
                .campo("Profundidade", cm(c.getProfundidade()))
                .campo("Área aproximada", c.getAreaAproximada() == null
                        ? null : decimal(c.getAreaAproximada()) + " cm²")
                .campo("Dor (0–10)", c.getDorEscala())
                .campo("Tecido (T — TIME)", rotulo(c.getTecido()))
                .campo("Infecção/Inflamação (I — TIME)", rotulo(c.getInfeccaoInflamacao()))
                .campo("Exsudato (M — TIME)", rotulo(c.getExsudato()))
                .campo("Bordas (E — TIME)", rotulo(c.getBordas()))
                .simNao("Odor presente", c.getOdorPresente(), null)
                .campo("Pele perilesional", c.getPelePerilesional())
                .escrever(pdf);

        new Grupo("2. Intervenções realizadas")
                .campo("Limpeza/Irrigação", c.getLimpezaIrrigacao())
                .campo("Desbridamento",
                        comDetalhe(rotulo(c.getDesbridamento()), c.getDesbridamentoObs()))
                .campo("Cobertura primária", c.getCoberturaPrimaria())
                .campo("Orientações ao paciente", c.getOrientacoesPaciente())
                .escrever(pdf);

        new Grupo("3. Avaliação da evolução")
                .campo("Evolução", rotulo(c.getEvolucao()))
                .campo("Observações", c.getObservacoes())
                .escrever(pdf);

        new Grupo("4. Plano / ações futuras")
                .campo("Manter conduta", c.getPlanoManterConduta())
                .campo("Alterar cobertura", c.getPlanoAlterarCobertura())
                .campo("Solicitar exames", c.getPlanoSolicitarExames())
                .campo("Encaminhamento", c.getPlanoEncaminhamento())
                .campo("Retorno previsto", c.getRetornoPrevisto())
                .escrever(pdf);
    }

    // ── Prescrições, atestados e anexos ──────────────────────────

    private void escreverPrescricoes(PdfBuilder pdf, UUID pacienteUuid) {
        List<Prescricao> prescricoes =
                prescricaoRepository.findByPacienteUuidOrderByCriadoEmDesc(pacienteUuid);
        pdf.secao("Prescrições");
        if (prescricoes.isEmpty()) {
            pdf.paragrafo("Nenhuma prescrição registrada.");
            return;
        }
        pdf.tabela(
                List.of("Data", "Tipo", "Descrição", "Uso", "Orientações"),
                prescricoes.stream()
                        .map(p -> linha(
                                dataHora(p.getCriadoEm()),
                                rotulo(p.getTipo()),
                                p.getDescricao(),
                                juntar(p.getPosologia(), p.getFrequencia(), p.getDuracao()),
                                p.getOrientacoes()))
                        .toList());
    }

    private void escreverAtestados(PdfBuilder pdf, UUID pacienteUuid, Map<UUID, String> nomes) {
        List<Atestado> atestados =
                atestadoRepository.findByPacienteUuidOrderByCriadoEmDesc(pacienteUuid);
        pdf.secao("Atestados");
        if (atestados.isEmpty()) {
            pdf.paragrafo("Nenhum atestado emitido.");
            return;
        }
        pdf.tabela(
                List.of("Data", "Tipo", "Dias", "CID", "Emitido por"),
                atestados.stream()
                        .map(a -> linha(
                                dataHora(a.getCriadoEm()),
                                rotulo(a.getTipo()),
                                a.getDiasAfastamento() == null ? null : String.valueOf(a.getDiasAfastamento()),
                                a.getCid(),
                                nome(a.getEmitidoPor(), nomes)))
                        .toList());
    }

    private void escreverAnexos(PdfBuilder pdf, UUID pacienteUuid) {
        List<Anexo> anexos = anexoRepository.findByPacienteUuidOrderByCriadoEmDesc(pacienteUuid);
        pdf.secao("Anexos e exames");
        if (anexos.isEmpty()) {
            pdf.paragrafo("Nenhum anexo enviado.");
            return;
        }
        // Os arquivos em si não entram no PDF (podem ser imagens grandes ou
        // outros PDFs); a lista diz o que existe e quando foi enviado.
        pdf.tabela(
                List.of("Data", "Arquivo", "Tipo"),
                anexos.stream()
                        .map(a -> linha(
                                dataHora(a.getCriadoEm()),
                                a.getNomeOriginal(),
                                a.getTipoConteudo()))
                        .toList());
    }

    // ── auxiliares ───────────────────────────────────────────────

    /** Subseção que só é escrita se tiver ao menos um campo preenchido. */
    private static final class Grupo {
        private final String titulo;
        private final List<String[]> campos = new ArrayList<>();

        Grupo(String titulo) {
            this.titulo = titulo;
        }

        Grupo campo(String rotulo, Object valor) {
            String texto = valor == null ? null : String.valueOf(valor).trim();
            if (texto != null && !texto.isEmpty()) {
                campos.add(new String[]{rotulo, texto});
            }
            return this;
        }

        /** Pergunta sim/não: sem resposta fica de fora; "Sim — detalhe" quando houver. */
        Grupo simNao(String rotulo, Boolean valor, String detalhe) {
            if (valor == null) {
                return this;
            }
            return campo(rotulo, valor ? comDetalhe("Sim", detalhe) : "Não");
        }

        /** Checkboxes viram uma linha com os itens marcados. */
        Grupo marcados(String rotulo, String... itens) {
            return campo(rotulo, Stream.of(itens)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(", ")));
        }

        void escrever(PdfBuilder pdf) {
            if (campos.isEmpty()) {
                return;
            }
            pdf.subsecao(titulo);
            campos.forEach(c -> pdf.campo(c[0], c[1]));
        }
    }

    private static String marcado(Boolean valor, String rotulo) {
        return Boolean.TRUE.equals(valor) ? rotulo : null;
    }

    private static String comDetalhe(String base, String detalhe) {
        if (base == null) {
            return null;
        }
        return detalhe == null || detalhe.isBlank() ? base : base + " — " + detalhe.trim();
    }

    private static String rotulo(Enum<?> valor) {
        return valor == null ? null : ROTULOS.getOrDefault(valor, valor.name());
    }

    private static String cm(BigDecimal valor) {
        return valor == null ? null : decimal(valor) + " cm";
    }

    private static String decimal(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String data(LocalDate data) {
        return data == null ? null : data.format(DATA);
    }

    private static String hora(LocalTime hora) {
        return hora == null ? null : hora.format(HORA);
    }

    private static String dataHora(LocalDateTime dataHora) {
        return dataHora == null ? null : dataHora.format(DATA_HORA);
    }

    /** Linha de tabela: célula vazia vira "—" (List.of recusa nulo). */
    private static List<String> linha(String... valores) {
        return Stream.of(valores)
                .map(v -> v == null || v.isBlank() ? "—" : v)
                .toList();
    }

    private static String juntar(String... partes) {
        String texto = Stream.of(partes)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining(" · "));
        return texto.isBlank() ? "—" : texto;
    }

    private static void campoSePreenchido(PdfBuilder pdf, String rotulo, String valor) {
        if (valor != null && !valor.isBlank()) {
            pdf.campo(rotulo, valor);
        }
    }

    /** Nome do usuário com cache por documento: vários atendimentos repetem o profissional. */
    private String nome(UUID uuid, Map<UUID, String> nomes) {
        if (uuid == null) {
            return null;
        }
        return nomes.computeIfAbsent(uuid, u -> {
            UsuarioDTO usuario = buscarUsuario(u);
            return usuario == null ? null : usuario.nomeCompleto();
        });
    }

    private UsuarioDTO buscarUsuario(UUID uuid) {
        try {
            return usuarioService.buscarPorUuid(uuid);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** "Maria da Silva" → "maria_da_silva": nome de arquivo sem acento nem espaço. */
    private static String nomeArquivo(String nome) {
        String semAcento = Normalizer.normalize(nome, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String slug = semAcento.toLowerCase().replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return slug.isEmpty() ? "paciente" : slug;
    }
}
