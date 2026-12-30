'use client'

import { useState, useEffect, useCallback } from 'react'
import Modal from '@/components/Modal'
import SelectAutocomplete, { OpcaoSAC } from '@/components/SelectAutocomplete'
import { usuariosAPI } from '@/lib/usuario.service'
import { procedimentoAPI } from '@/lib/procedimento.service'
import { agendamentoAPI } from '@/lib/agendamento.service'
import { horarioTrabalhoAPI } from '@/lib/horarioTrabalho.service'
import { bloqueioAPI } from '@/lib/bloqueio.service'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import { useNotificacao } from '@/contexts/ToastContext'
import { Agendamento, AgendamentoRequisicao } from '@/tipos/agendamento'
import { Procedimento } from '@/tipos/procedimento'
import { HorarioTrabalho } from '@/tipos/horarioTrabalho'
import { BloqueioHorario } from '@/tipos/bloqueio'
import { TipoProcedimento } from '@/tipos/TipoProcedimento'
import {
  LocalAtendimento,
  ROTULO_LOCAL_ATENDIMENTO,
} from '@/tipos/LocalAtendimento'
import {
  DURACAO_MAX_MINUTOS,
  DURACAO_MIN_MINUTOS,
  DURACAO_PADRAO_MINUTOS,
  OPCOES_DURACAO,
  dataLocalISO,
  descreverExpediente,
  expedienteDoDia,
  gerarSlots,
  proximoDiaDeAtendimento,
} from './disponibilidade'
import './ModalNovoAgendamento.css'

interface PrefillNovoAgendamento {
  pacienteUuid?: string
  profissionalUuid?: string
  avaliacaoId?: number
  tipo?: 'AVALIACAO' | 'TRATAMENTO'
  tipoProcedimento?: TipoProcedimento
  procedimentoId?: number
  localAtendimento?: LocalAtendimento
  pacienteAcamado?: boolean
  data?: string
}

interface Props {
  onClose: () => void
  onSalvar: (dados: AgendamentoRequisicao) => Promise<void>
  profissionalUuidAtual: string
  isAdmin: boolean
  prefill?: PrefillNovoAgendamento
}

const hojeISO = (): string => dataLocalISO(new Date())

/** Duração padrão do procedimento, dentro dos limites que o backend aceita. */
const duracaoDoProcedimento = (p: Procedimento): number =>
  Math.min(
    Math.max(
      p.duracaoPadraoMinutos || DURACAO_PADRAO_MINUTOS,
      DURACAO_MIN_MINUTOS,
    ),
    DURACAO_MAX_MINUTOS,
  )

/** "2026-05-12T14:00:00" → "12/05/2026 às 14:00" (sem conversão de fuso). */
const formatarDataHora = (iso: string): string => {
  const [dataParte, horaParte = ''] = iso.split('T')
  const [ano, mes, dia] = dataParte.split('-')
  return `${dia}/${mes}/${ano} às ${horaParte.slice(0, 5)}`
}

const rotuloAvaliacao = (a: Agendamento): string =>
  a.procedimentoNome
    ? `${formatarDataHora(a.inicioEm)} — ${a.procedimentoNome}`
    : formatarDataHora(a.inicioEm)

export default function ModalNovoAgendamento({
  onClose,
  onSalvar,
  profissionalUuidAtual,
  isAdmin,
  prefill,
}: Props) {
  const { exibirNotificacao } = useNotificacao()
  const [salvando, setSalvando] = useState(false)

  const [pacienteUuid, setPacienteUuid] = useState(prefill?.pacienteUuid ?? '')
  const [profissionalUuid, setProfissionalUuid] = useState(
    prefill?.profissionalUuid ?? (isAdmin ? '' : profissionalUuidAtual),
  )
  const [data, setData] = useState(prefill?.data ?? hojeISO())
  /** Início escolhido na grade ("HH:mm"); o fim sai da duração. */
  const [horaInicio, setHoraInicio] = useState('')
  const [duracao, setDuracao] = useState(DURACAO_PADRAO_MINUTOS)
  const [tipo, setTipo] = useState<'AVALIACAO' | 'TRATAMENTO'>(
    prefill?.tipo ?? 'AVALIACAO',
  )
  const [procedimentos, setProcedimentos] = useState<Procedimento[]>([])
  const [procedimentoId, setProcedimentoId] = useState<number | null>(
    prefill?.procedimentoId ?? null,
  )
  const [localAtendimento, setLocalAtendimento] = useState<
    LocalAtendimento | ''
  >(prefill?.localAtendimento ?? '')
  const [pacienteAcamado, setPacienteAcamado] = useState<boolean | null>(
    prefill?.pacienteAcamado ?? null,
  )
  const [avaliacaoId, setAvaliacaoId] = useState(
    prefill?.avaliacaoId?.toString() ?? '',
  )
  const [avaliacoes, setAvaliacoes] = useState<Agendamento[]>([])
  const [carregandoAvaliacoes, setCarregandoAvaliacoes] = useState(false)
  /** Paciente|profissional a que a lista atual se refere. */
  const [avaliacoesDe, setAvaliacoesDe] = useState('')

  // Tratamento: as avaliações de origem possíveis dependem do paciente e do
  // profissional. Recarrega quando qualquer um muda.
  useEffect(() => {
    if (tipo !== 'TRATAMENTO' || !pacienteUuid || !profissionalUuid) {
      setAvaliacoes([])
      return
    }
    let cancelado = false
    setCarregandoAvaliacoes(true)
    agendamentoAPI
      .listarAvaliacoesDoPaciente(pacienteUuid, profissionalUuid)
      .then(lista => {
        if (cancelado) return
        setAvaliacoes(lista)
        setAvaliacoesDe(`${pacienteUuid}|${profissionalUuid}`)
        // Mantém a escolha (ou o prefill) se ainda for válida; com uma única
        // opção, já a seleciona.
        setAvaliacaoId(atual =>
          lista.some(a => String(a.id) === atual)
            ? atual
            : lista.length === 1
              ? String(lista[0].id)
              : '',
        )
      })
      .catch(err => {
        if (cancelado) return
        setAvaliacoes([])
        setAvaliacoesDe('')
        setAvaliacaoId('')
        exibirNotificacao(
          mensagemErro(err, MENSAGENS.erro.carregarAvaliacoes),
          'error',
          6000,
        )
      })
      .finally(() => {
        if (!cancelado) setCarregandoAvaliacoes(false)
      })
    return () => {
      cancelado = true
    }
  }, [tipo, pacienteUuid, profissionalUuid])

  useEffect(() => {
    procedimentoAPI
      .listar()
      .then(lista => {
        setProcedimentos(lista)
        const inicial = lista.find(
          p =>
            p.id === prefill?.procedimentoId ||
            (!prefill?.procedimentoId &&
              p.codigo === prefill?.tipoProcedimento),
        )
        if (inicial) setDuracao(duracaoDoProcedimento(inicial))
        // Prefill legado por código do enum (links antigos)
        if (prefill?.tipoProcedimento && !prefill?.procedimentoId) {
          const legado = lista.find(p => p.codigo === prefill.tipoProcedimento)
          if (legado) setProcedimentoId(legado.id)
        }
      })
      .catch(() =>
        exibirNotificacao(MENSAGENS.erro.carregarProcedimentos, 'error', 6000),
      )
  }, [])

  const carregarPacientes = useCallback(async (): Promise<OpcaoSAC[]> => {
    const todos = await usuariosAPI.listarUsuarios(0, 1000)
    return todos.content
      .filter(u => u.perfis.includes('PACIENTE'))
      .map(u => ({ label: u.nomeCompleto, value: u.uuid }))
  }, [])

  const carregarProfissionais = useCallback(async (): Promise<OpcaoSAC[]> => {
    const todos = await usuariosAPI.listarUsuarios(0, 1000)
    return todos.content
      .filter(u => u.perfis.includes('PROFISSIONAL'))
      .map(u => ({ label: u.nomeCompleto, value: u.uuid }))
  }, [])

  // Grade de horários livres: expediente semanal, bloqueios e agenda do dia
  // do profissional. Recarrega ao trocar profissional ou data, e depois de uma
  // recusa do backend (o horário pode ter sido ocupado nesse meio tempo).
  const [horarios, setHorarios] = useState<HorarioTrabalho[]>([])
  const [bloqueios, setBloqueios] = useState<BloqueioHorario[]>([])
  const [agendaDoDia, setAgendaDoDia] = useState<Agendamento[]>([])
  const [carregandoGrade, setCarregandoGrade] = useState(false)
  const [versaoGrade, setVersaoGrade] = useState(0)

  useEffect(() => {
    setHorarios([])
    if (!profissionalUuid) return
    let cancelado = false
    horarioTrabalhoAPI
      .listar(profissionalUuid)
      .then(lista => {
        if (!cancelado) setHorarios(lista.filter(h => h.ativo !== false))
      })
      .catch(() => {
        // Lista vazia = "sem restrição", então a falha não pode passar calada.
        if (!cancelado)
          exibirNotificacao(
            MENSAGENS.erro.carregarHorariosTrabalho,
            'error',
            6000,
          )
      })
    return () => {
      cancelado = true
    }
  }, [profissionalUuid])

  useEffect(() => {
    setBloqueios([])
    setAgendaDoDia([])
    if (!profissionalUuid || !data) return
    let cancelado = false
    setCarregandoGrade(true)
    Promise.allSettled([
      bloqueioAPI.listar(profissionalUuid, data, data),
      agendamentoAPI.getAgendamentos('day', data, profissionalUuid),
    ]).then(([bloqueiosResp, agendaResp]) => {
      if (cancelado) return
      setBloqueios(
        bloqueiosResp.status === 'fulfilled' ? bloqueiosResp.value : [],
      )
      setAgendaDoDia(agendaResp.status === 'fulfilled' ? agendaResp.value : [])
      setCarregandoGrade(false)
    })
    return () => {
      cancelado = true
    }
  }, [profissionalUuid, data, versaoGrade])

  const slots = gerarSlots({
    data,
    duracaoMinutos: duracao,
    horarios,
    bloqueios,
    agendamentos: agendaDoDia,
    agora: new Date(),
  })
  const slotSelecionado = slots.find(s => s.livre && s.inicio === horaInicio)
  const expedienteHoje = data ? expedienteDoDia(data, horarios) : []
  const semExpedienteNoDia = horarios.length > 0 && expedienteHoje.length === 0
  const semHorarioLivre = slots.length > 0 && !slots.some(s => s.livre)
  const proximoDia =
    semExpedienteNoDia || semHorarioLivre
      ? proximoDiaDeAtendimento(data, horarios)
      : null

  // A escolha deixa de valer se a troca de data, duração ou agenda a tornou
  // indisponível.
  useEffect(() => {
    if (horaInicio && !carregandoGrade && !slotSelecionado) setHoraInicio('')
  }, [horaInicio, carregandoGrade, slotSelecionado])

  const selecionarProcedimento = (p: Procedimento) => {
    setProcedimentoId(p.id)
    setDuracao(duracaoDoProcedimento(p))
  }

  const opcoesDuracao = Array.from(new Set([...OPCOES_DURACAO, duracao])).sort(
    (a, b) => a - b,
  )

  const avaliacoesAtuais =
    avaliacoesDe === `${pacienteUuid}|${profissionalUuid}`

  const podeSubmeter =
    pacienteUuid &&
    profissionalUuid &&
    data &&
    slotSelecionado &&
    procedimentoId !== null &&
    localAtendimento &&
    pacienteAcamado !== null &&
    (tipo === 'AVALIACAO' ||
      (avaliacaoId && !carregandoAvaliacoes && avaliacoesAtuais))

  const semAvaliacoes =
    !!pacienteUuid &&
    !!profissionalUuid &&
    avaliacoesAtuais &&
    !carregandoAvaliacoes &&
    avaliacoes.length === 0
  const selecaoAvaliacaoBloqueada =
    !pacienteUuid ||
    !profissionalUuid ||
    carregandoAvaliacoes ||
    !avaliacoesAtuais ||
    semAvaliacoes
  const placeholderAvaliacao = !pacienteUuid
    ? 'Selecione o paciente primeiro'
    : !profissionalUuid
      ? 'Selecione o profissional primeiro'
      : carregandoAvaliacoes || !avaliacoesAtuais
        ? 'Carregando avaliações…'
        : semAvaliacoes
          ? 'Nenhuma avaliação realizada encontrada'
          : 'Selecione a avaliação'

  const handleSubmit = async () => {
    if (!podeSubmeter) return
    setSalvando(true)
    try {
      const dados: AgendamentoRequisicao = {
        pacienteUuid,
        profissionalUuid,
        inicioEm: `${data}T${slotSelecionado!.inicio}:00`,
        fimEm: `${data}T${slotSelecionado!.fim}:00`,
        tipo,
        procedimentoId: procedimentoId!,
        localAtendimento: localAtendimento as LocalAtendimento,
        pacienteAcamado: pacienteAcamado!,
        avaliacaoId:
          tipo === 'TRATAMENTO' && avaliacaoId
            ? Number(avaliacaoId)
            : undefined,
      }
      await onSalvar(dados)
    } catch (err: any) {
      setVersaoGrade(v => v + 1)
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.criarAgendamento),
        'error',
        6000,
      )
    } finally {
      setSalvando(false)
    }
  }

  const rodape = (
    <>
      <button
        className="mna-btn-cancelar"
        onClick={onClose}
        disabled={salvando}
      >
        Cancelar
      </button>
      <button
        className="mna-btn-salvar"
        onClick={handleSubmit}
        disabled={!podeSubmeter || salvando}
      >
        {salvando ? 'Agendando…' : 'Confirmar agendamento'}
      </button>
    </>
  )

  return (
    <Modal
      titulo="Novo agendamento"
      tamanho="md"
      onClose={onClose}
      rodape={rodape}
    >
      <div className="mna-form">
        {/* Tipo de agendamento */}
        <div className="mna-grupo">
          <label className="mna-rotulo">Tipo de agendamento</label>
          <div className="mna-opcoes">
            {(['AVALIACAO', 'TRATAMENTO'] as const).map(t => (
              <button
                key={t}
                type="button"
                className={`mna-opcao-btn${tipo === t ? ' ativo' : ''}`}
                onClick={() => setTipo(t)}
              >
                {t === 'AVALIACAO' ? 'Avaliação' : 'Tratamento'}
              </button>
            ))}
          </div>
        </div>

        {/* Paciente */}
        <div className="mna-grupo">
          <label className="mna-rotulo" htmlFor="mna-paciente">
            Paciente
          </label>
          <SelectAutocomplete
            id="mna-paciente"
            placeholder="Buscar paciente pelo nome…"
            value={pacienteUuid}
            onChange={setPacienteUuid}
            carregarOpcoes={carregarPacientes}
          />
        </div>

        {/* Profissional (somente admin) */}
        {isAdmin && (
          <div className="mna-grupo">
            <label className="mna-rotulo" htmlFor="mna-profissional">
              Profissional
            </label>
            <SelectAutocomplete
              id="mna-profissional"
              placeholder="Buscar profissional pelo nome…"
              value={profissionalUuid}
              onChange={setProfissionalUuid}
              carregarOpcoes={carregarProfissionais}
            />
          </div>
        )}

        {/* Avaliação de origem (somente tratamento) */}
        {tipo === 'TRATAMENTO' && (
          <div className="mna-grupo">
            <label className="mna-rotulo" htmlFor="mna-avaliacao">
              Avaliação de origem
            </label>
            <select
              id="mna-avaliacao"
              className="mna-input"
              value={avaliacaoId}
              onChange={e => setAvaliacaoId(e.target.value)}
              disabled={selecaoAvaliacaoBloqueada}
            >
              <option value="">{placeholderAvaliacao}</option>
              {avaliacoes.map(a => (
                <option key={a.id} value={String(a.id)}>
                  {rotuloAvaliacao(a)}
                </option>
              ))}
            </select>
            {semAvaliacoes && (
              <span className="mna-dica">
                O tratamento precisa partir de uma avaliação já realizada deste
                paciente com o profissional.
              </span>
            )}
          </div>
        )}

        {/* Procedimento (define a duração padrão da grade) */}
        <div className="mna-grupo">
          <label className="mna-rotulo">Procedimento</label>
          <div className="mna-opcoes">
            {procedimentos.map(p => (
              <button
                key={p.id}
                type="button"
                className={`mna-opcao-btn${procedimentoId === p.id ? ' ativo' : ''}`}
                onClick={() => selecionarProcedimento(p)}
              >
                {p.nome}
              </button>
            ))}
          </div>
        </div>

        {/* Data, duração e grade de horários livres */}
        <div className="mna-grupo">
          <label className="mna-rotulo">Data e horário</label>
          <div className="mna-linha-datas">
            <input
              type="date"
              className="mna-input mna-input-data"
              aria-label="Data"
              value={data}
              min={hojeISO()}
              onChange={e => setData(e.target.value)}
            />
            <select
              className="mna-input mna-input-duracao"
              aria-label="Duração"
              value={duracao}
              onChange={e => setDuracao(Number(e.target.value))}
            >
              {opcoesDuracao.map(m => (
                <option key={m} value={m}>
                  {m < 60
                    ? `${m} min`
                    : m % 60 === 0
                      ? `${m / 60} h`
                      : `${Math.floor(m / 60)} h ${m % 60} min`}
                </option>
              ))}
            </select>
          </div>

          {!profissionalUuid ? (
            <p className="mna-dica">
              Selecione o profissional para ver os horários livres.
            </p>
          ) : carregandoGrade ? (
            <p className="mna-dica">Verificando disponibilidade…</p>
          ) : semExpedienteNoDia || semHorarioLivre || slots.length === 0 ? (
            <div className="mna-aviso" role="status">
              <span>
                {semExpedienteNoDia
                  ? 'O profissional não atende neste dia da semana.'
                  : semHorarioLivre
                    ? 'Nenhum horário livre neste dia.'
                    : 'A duração escolhida não cabe no expediente do dia.'}
              </span>
              {proximoDia && (
                <button
                  type="button"
                  className="mna-aviso-acao"
                  onClick={() => setData(proximoDia)}
                >
                  Ir para {proximoDia.split('-').reverse().join('/')}
                </button>
              )}
            </div>
          ) : (
            <>
              <div className="mna-slots" role="listbox" aria-label="Horários">
                {slots.map(s => (
                  <button
                    key={s.inicio}
                    type="button"
                    role="option"
                    aria-selected={horaInicio === s.inicio}
                    className={`mna-slot${horaInicio === s.inicio ? ' selecionado' : ''}`}
                    disabled={!s.livre}
                    title={s.motivo ?? `${s.inicio} – ${s.fim}`}
                    onClick={() => setHoraInicio(s.inicio)}
                  >
                    {s.inicio}
                  </button>
                ))}
              </div>
              <div className="mna-slots-rodape">
                {slotSelecionado ? (
                  <span className="mna-slot-escolhido">
                    {slotSelecionado.inicio} – {slotSelecionado.fim}
                  </span>
                ) : (
                  <span className="mna-dica">
                    {expedienteHoje.length > 0
                      ? `Expediente: ${descreverExpediente(expedienteHoje)}`
                      : 'Escolha um horário.'}
                  </span>
                )}
                <span className="mna-legenda">
                  <span className="mna-legenda-cor mna-legenda-cor--livre" />
                  Livre
                  <span className="mna-legenda-cor mna-legenda-cor--indisp" />
                  Indisponível
                </span>
              </div>
            </>
          )}
        </div>

        {/* Local */}
        <div className="mna-grupo">
          <label className="mna-rotulo">Local de atendimento</label>
          <div className="mna-opcoes">
            {(['CLINICA', 'RESIDENCIAL'] as LocalAtendimento[]).map(l => (
              <button
                key={l}
                type="button"
                className={`mna-opcao-btn${localAtendimento === l ? ' ativo' : ''}`}
                onClick={() => setLocalAtendimento(l)}
              >
                {ROTULO_LOCAL_ATENDIMENTO[l]}
              </button>
            ))}
          </div>
        </div>

        {/* Paciente acamado */}
        <div className="mna-grupo">
          <label className="mna-rotulo">Paciente acamado?</label>
          <div className="mna-opcoes">
            {([true, false] as boolean[]).map(v => (
              <button
                key={String(v)}
                type="button"
                className={`mna-opcao-btn${pacienteAcamado === v ? ' ativo' : ''}`}
                onClick={() => setPacienteAcamado(v)}
              >
                {v ? 'Sim' : 'Não'}
              </button>
            ))}
          </div>
        </div>
      </div>
    </Modal>
  )
}
