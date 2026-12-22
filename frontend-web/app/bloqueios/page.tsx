'use client'

import { useState, useEffect, useCallback } from 'react'
import {
  Plus,
  Ban,
  AlertCircle,
  Umbrella,
  Wrench,
  Clock,
  Trash2,
  Calendar,
} from 'lucide-react'
import { RotaProtegida } from '../../components/RotaProtegida'
import { useAuth } from '../../contexts/AuthContext'
import { useNotificacao } from '../../contexts/ToastContext'
import { usuariosAPI } from '../../lib/usuario.service'
import { bloqueioAPI } from '../../lib/bloqueio.service'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import HorariosTrabalho from './HorariosTrabalho'
import Layout from '@/components/Layout/Layout'
import {
  BloqueioHorario,
  BloqueioHorarioRequisicao,
  TipoBloqueio,
  TIPO_BLOQUEIO_LABELS,
} from '@/tipos/bloqueio'
import './bloqueios.css'
import Modal from '@/components/Modal'
import ModalConfirmacao from '@/components/ModalConfirmacao'
import CampoValidado from '@/components/CampoValidado'

/* ── helpers de data ── */

const hoje = () => new Date().toISOString().split('T')[0]

const inicioDaSemana = () => {
  const d = new Date()
  d.setDate(d.getDate() - d.getDay() + 1)
  return d.toISOString().split('T')[0]
}

const fimDaSemana = () => {
  const d = new Date()
  d.setDate(d.getDate() - d.getDay() + 7)
  return d.toISOString().split('T')[0]
}

const inicioDoMes = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`
}

const fimDoMes = () => {
  const d = new Date(new Date().getFullYear(), new Date().getMonth() + 1, 0)
  return d.toISOString().split('T')[0]
}

const proximos30 = () => {
  const d = new Date()
  d.setDate(d.getDate() + 30)
  return d.toISOString().split('T')[0]
}

const formatarDataHora = (iso: string) => {
  const d = new Date(iso)
  return {
    data: d.toLocaleDateString('pt-BR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    }),
    hora: d.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
  }
}

const calcularDuracao = (inicio: string, fim: string) => {
  const ms = new Date(fim).getTime() - new Date(inicio).getTime()
  const horas = Math.floor(ms / 3600000)
  const minutos = Math.floor((ms % 3600000) / 60000)
  if (horas === 0) return `${minutos}min`
  if (minutos === 0) return `${horas}h`
  return `${horas}h ${minutos}min`
}

/* ── tipos para o formulário ── */

interface FormState {
  inicioEm: string
  fimEm: string
  tipo: TipoBloqueio
  motivo: string
}

const TIPOS: { valor: TipoBloqueio; icone: React.ElementType }[] = [
  { valor: 'INDISPONIVEL', icone: Ban },
  { valor: 'URGENCIA', icone: AlertCircle },
  { valor: 'FOLGA', icone: Umbrella },
  { valor: 'MANUTENCAO', icone: Wrench },
]

type FiltroRapido = 'SEMANA' | 'MES' | '30DIAS' | 'PERSONALIZADO'

/* ── componente principal ── */

export default function BloqueiosPage() {
  const { usuario } = useAuth()
  const { exibirNotificacao } = useNotificacao()

  const [profissionalUuid, setProfissionalUuid] = useState<string | null>(null)
  const [bloqueios, setBloqueios] = useState<BloqueioHorario[]>([])
  const [loading, setLoading] = useState(true)
  const [salvando, setSalvando] = useState(false)
  const [modalAberto, setModalAberto] = useState(false)
  const [filtroRapido, setFiltroRapido] = useState<FiltroRapido>('MES')
  const [filtroTipo, setFiltroTipo] = useState<TipoBloqueio | ''>('')
  const [dataInicio, setDataInicio] = useState(inicioDoMes)
  const [dataFim, setDataFim] = useState(fimDoMes)
  const [confirmacao, setConfirmacao] = useState<{
    mensagem: string
    titulo: string
    textoBotao: string
    acao: () => void
  } | null>(null)

  const [form, setForm] = useState<FormState>({
    inicioEm: '',
    fimEm: '',
    tipo: 'INDISPONIVEL',
    motivo: '',
  })

  /* ── resolve UUID do profissional ── */
  useEffect(() => {
    if (usuario?.uuid) {
      setProfissionalUuid(usuario.uuid)
    } else {
      usuariosAPI
        .buscarUsuarioAtual()
        .then(u => setProfissionalUuid(u.uuid))
        .catch(() =>
          exibirNotificacao(
            MENSAGENS.erro.identificarProfissional,
            'error',
            5000,
          ),
        )
    }
  }, [usuario])

  /* ── busca bloqueios ── */
  const fetchBloqueios = useCallback(async () => {
    if (!profissionalUuid) return
    setLoading(true)
    try {
      const dados = await bloqueioAPI.listar(
        profissionalUuid,
        dataInicio,
        dataFim,
      )
      // O endpoint devolve também os agendamentos ocupados do período (sem
      // id, motivo "Horário reservado"), para a tela pública de agendamento
      // saber o que está tomado. Aqui só interessam as indisponibilidades
      // cadastradas — consulta marcada não é indisponibilidade e não se
      // remove por esta tela.
      setBloqueios(dados.filter(b => b.id != null))
    } catch {
      exibirNotificacao(
        MENSAGENS.erro.carregarHorariosIndisponiveis,
        'error',
        5000,
      )
    } finally {
      setLoading(false)
    }
  }, [profissionalUuid, dataInicio, dataFim])

  useEffect(() => {
    fetchBloqueios()
  }, [fetchBloqueios])

  /* ── filtros rápidos ── */
  const aplicarFiltroRapido = (filtro: FiltroRapido) => {
    setFiltroRapido(filtro)
    if (filtro === 'SEMANA') {
      setDataInicio(inicioDaSemana())
      setDataFim(fimDaSemana())
    }
    if (filtro === 'MES') {
      setDataInicio(inicioDoMes())
      setDataFim(fimDoMes())
    }
    if (filtro === '30DIAS') {
      setDataInicio(hoje())
      setDataFim(proximos30())
    }
    if (filtro === 'PERSONALIZADO') setFiltroRapido('PERSONALIZADO')
  }

  /* ── criar bloqueio único ── */
  const handleSubmitUnico = async (e: React.FormEvent) => {
    e.preventDefault()

    if (!profissionalUuid) {
      exibirNotificacao(MENSAGENS.erro.identificarProfissional, 'error', 6000)
      return
    }

    const inicio = new Date(form.inicioEm)
    const fim = new Date(form.fimEm)

    if (fim <= inicio) {
      exibirNotificacao(
        MENSAGENS.validacao.horarioTerminoInvalido,
        'error',
        6000,
      )
      return
    }

    setSalvando(true)
    try {
      const requisicao: BloqueioHorarioRequisicao = {
        profissionalUuid,
        inicioEm:
          form.inicioEm.length === 16 ? form.inicioEm + ':00' : form.inicioEm,
        fimEm: form.fimEm.length === 16 ? form.fimEm + ':00' : form.fimEm,
        tipo: form.tipo,
        motivo: form.motivo.trim() || undefined,
      }
      const criado = await bloqueioAPI.criar(requisicao)
      setBloqueios(prev =>
        [...prev, criado].sort(
          (a, b) =>
            new Date(a.inicioEm).getTime() - new Date(b.inicioEm).getTime(),
        ),
      )
      fecharModal()
      exibirNotificacao(MENSAGENS.sucesso.horarioRegistrado, 'success', 4000)
    } catch (err: any) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.registrarHorario),
        'error',
        6000,
      )
    } finally {
      setSalvando(false)
    }
  }

  /* ── excluir indisponibilidade ── */
  const handleExcluir = (bloqueio: BloqueioHorario) => {
    if (bloqueio.profissionalUuid !== profissionalUuid) return

    setConfirmacao({
      mensagem:
        'Remover esta indisponibilidade? O horário volta a ficar livre para agendamento.',
      titulo: 'Remover indisponibilidade',
      textoBotao: 'Remover',
      acao: async () => {
        setConfirmacao(null)
        try {
          await bloqueioAPI.remover(bloqueio.id)
          setBloqueios(prev => prev.filter(b => b.uuid !== bloqueio.uuid))
          exibirNotificacao(MENSAGENS.sucesso.bloqueioRemovido, 'success', 4000)
        } catch (err: any) {
          exibirNotificacao(
            mensagemErro(err, MENSAGENS.erro.removerBloqueio),
            'error',
            6000,
          )
        }
      },
    })
  }

  const abrirModal = () => {
    const agora = new Date()
    agora.setMinutes(0, 0, 0)
    const depois = new Date(agora)
    depois.setHours(depois.getHours() + 1)
    const toLocal = (d: Date) =>
      `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
    setForm({
      inicioEm: toLocal(agora),
      fimEm: toLocal(depois),
      tipo: 'INDISPONIVEL',
      motivo: '',
    })
    setModalAberto(true)
  }

  const fecharModal = () => {
    setModalAberto(false)
  }

  /* ── lista filtrada ── */
  const bloqueiosFiltrados = filtroTipo
    ? bloqueios.filter(b => b.tipo === filtroTipo)
    : bloqueios

  /* ── contagens por tipo ── */
  const contagens = (tipo: TipoBloqueio) =>
    bloqueios.filter(b => b.tipo === tipo).length

  return (
    <Layout perfil="ROLE_PROFISSIONAL">
      <RotaProtegida perfisNecessarios={['ROLE_PROFISSIONAL']}>
        <div className="bloqueios-page">
          {/* ── Header ── */}
          <div className="bloqueios-header">
            <div className="bloqueios-header-texto">
              <h1>Minha disponibilidade</h1>
              <p>
                Seu expediente semanal e as indisponibilidades com data (férias,
                folgas, urgências)
              </p>
            </div>
            <button
              className="btn-novo-bloqueio"
              onClick={abrirModal}
              title="Registrar indisponibilidade"
            >
              <Plus
                size={20}
                strokeWidth={2.5}
                className="btn-novo-bloqueio-icon"
              />
              <span className="btn-novo-bloqueio-label">
                Registrar indisponibilidade
              </span>
            </button>
          </div>

          {/* ── Horários de trabalho (RF05) ── */}
          <HorariosTrabalho profissionalUuid={profissionalUuid} />

          {/* ── Indisponibilidades (RF11) ── */}
          <div className="indisponibilidades-titulo">
            <h2>Indisponibilidades</h2>
            <p>
              Exceções com data ao expediente acima. Intervalos que se repetem
              toda semana, como o almoço, ficam no horário de trabalho.
            </p>
          </div>

          {/* ── Resumo por tipo ── */}
          <div className="bloqueios-resumo">
            {TIPOS.map(({ valor, icone: Icone }) => (
              <div
                key={valor}
                className={`resumo-card resumo-card--${valor}`}
                onClick={() =>
                  setFiltroTipo(prev => (prev === valor ? '' : valor))
                }
                style={{ cursor: 'pointer' }}
                title={`Filtrar por ${TIPO_BLOQUEIO_LABELS[valor]}`}
              >
                <div className="resumo-icone">
                  <Icone size={20} strokeWidth={1.75} />
                </div>
                <div className="resumo-info">
                  <span className="resumo-numero">{contagens(valor)}</span>
                  <span className="resumo-rotulo">
                    {TIPO_BLOQUEIO_LABELS[valor]}
                  </span>
                </div>
              </div>
            ))}
          </div>

          {/* ── Filtros ── */}
          <div className="bloqueios-filtros">
            <div className="filtro-grupo">
              <label>De</label>
              <input
                type="date"
                className="filtro-input"
                value={dataInicio}
                onChange={e => {
                  setDataInicio(e.target.value)
                  setFiltroRapido('PERSONALIZADO')
                }}
              />
            </div>
            <div className="filtro-grupo">
              <label>Até</label>
              <input
                type="date"
                className="filtro-input"
                value={dataFim}
                onChange={e => {
                  setDataFim(e.target.value)
                  setFiltroRapido('PERSONALIZADO')
                }}
              />
            </div>
            <div className="filtros-rapidos">
              {(
                [
                  ['SEMANA', 'Esta semana'],
                  ['MES', 'Este mês'],
                  ['30DIAS', 'Próx. 30 dias'],
                ] as [FiltroRapido, string][]
              ).map(([val, label]) => (
                <button
                  key={val}
                  className={`btn-filtro-rapido${filtroRapido === val ? ' ativo' : ''}`}
                  onClick={() => aplicarFiltroRapido(val)}
                >
                  {label}
                </button>
              ))}
            </div>
            <div className="filtro-grupo" style={{ minWidth: 160 }}>
              <label>Tipo</label>
              <select
                className="filtro-tipo-select filtro-input"
                value={filtroTipo}
                onChange={e =>
                  setFiltroTipo(e.target.value as TipoBloqueio | '')
                }
              >
                <option value="">Todos</option>
                {TIPOS.map(({ valor }) => (
                  <option key={valor} value={valor}>
                    {TIPO_BLOQUEIO_LABELS[valor]}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* ── Lista ── */}
          {loading ? (
            <div className="bloqueios-loading">
              <div className="spinner" />
              Carregando…
            </div>
          ) : bloqueiosFiltrados.length === 0 ? (
            <div className="bloqueios-vazio">
              <div className="bloqueios-vazio-icone">
                <Calendar size={32} strokeWidth={1.5} />
              </div>
              <h3>Nenhuma indisponibilidade no período</h3>
              <p>
                {filtroTipo
                  ? `Não há indisponibilidades do tipo "${TIPO_BLOQUEIO_LABELS[filtroTipo]}" no período selecionado.`
                  : 'Você não registrou férias, folgas ou outras indisponibilidades neste período.'}
              </p>
            </div>
          ) : (
            <div className="bloqueios-lista">
              {bloqueiosFiltrados.map((bloqueio, i) => {
                const ini = formatarDataHora(bloqueio.inicioEm)
                const fim = formatarDataHora(bloqueio.fimEm)
                const duracao = calcularDuracao(
                  bloqueio.inicioEm,
                  bloqueio.fimEm,
                )
                const tipoInfo = TIPOS.find(t => t.valor === bloqueio.tipo)

                const TipoIcone = tipoInfo?.icone
                return (
                  <div
                    key={bloqueio.uuid ?? bloqueio.id ?? i}
                    className={`bloqueio-card bloqueio-card--${bloqueio.tipo}`}
                  >
                    <span
                      className={`bloqueio-tipo-badge badge--${bloqueio.tipo}`}
                    >
                      {TipoIcone && <TipoIcone size={12} strokeWidth={2} />}
                      {TIPO_BLOQUEIO_LABELS[bloqueio.tipo]}
                    </span>

                    <div className="bloqueio-info">
                      <div className="bloqueio-datas">
                        <span className="bloqueio-data-inicio">
                          {ini.data} {ini.hora}
                        </span>
                        <span className="bloqueio-seta">→</span>
                        <span className="bloqueio-data-fim">
                          {ini.data === fim.data
                            ? fim.hora
                            : `${fim.data} ${fim.hora}`}
                        </span>
                      </div>
                      <div className="bloqueio-motivo">
                        {bloqueio.motivo ? (
                          `"${bloqueio.motivo}"`
                        ) : (
                          <span className="bloqueio-motivo-vazio">
                            Sem motivo informado
                          </span>
                        )}
                      </div>
                      <div className="bloqueio-duracao">
                        <Clock size={11} strokeWidth={2} />
                        {duracao}
                      </div>
                    </div>

                    {bloqueio.profissionalUuid === profissionalUuid && (
                      <button
                        className="btn-excluir-bloqueio"
                        onClick={() => handleExcluir(bloqueio)}
                        title="Remover indisponibilidade"
                      >
                        <Trash2 size={16} strokeWidth={1.75} />
                      </button>
                    )}
                  </div>
                )
              })}
            </div>
          )}
        </div>

        {/* ── Modal de confirmação ── */}
        {confirmacao && (
          <ModalConfirmacao
            mensagem={confirmacao.mensagem}
            titulo={confirmacao.titulo}
            textoBotaoConfirmar={confirmacao.textoBotao}
            onConfirmar={confirmacao.acao}
            onCancelar={() => setConfirmacao(null)}
          />
        )}

        {/* ── Modal ── */}
        {modalAberto && (
          <Modal
            titulo={
              <>
                <Ban size={18} strokeWidth={2} /> Registrar indisponibilidade
              </>
            }
            onClose={fecharModal}
            semPaddingCorpo
          >
            <form onSubmit={handleSubmitUnico}>
              <div className="modal-corpo">
                <div className="campo-linha">
                  <div className="campo">
                    <label>Início</label>
                    <CampoValidado>
                      <input
                        type="datetime-local"
                        className="campo-input"
                        value={form.inicioEm}
                        onChange={e =>
                          setForm(f => ({ ...f, inicioEm: e.target.value }))
                        }
                        required
                      />
                    </CampoValidado>
                  </div>
                  <div className="campo">
                    <label>Término</label>
                    <CampoValidado
                      mensagens={{
                        rangeUnderflow:
                          MENSAGENS.validacao.horarioTerminoInvalido,
                      }}
                    >
                      <input
                        type="datetime-local"
                        className="campo-input"
                        value={form.fimEm}
                        min={form.inicioEm}
                        onChange={e =>
                          setForm(f => ({ ...f, fimEm: e.target.value }))
                        }
                        required
                      />
                    </CampoValidado>
                  </div>
                </div>

                <div className="campo">
                  <label>Tipo</label>
                  <div className="tipo-opcoes">
                    {TIPOS.map(({ valor, icone: Icone }) => (
                      <div
                        key={valor}
                        className={`tipo-opcao tipo-opcao--${valor}`}
                      >
                        <input
                          type="radio"
                          id={`tipo-${valor}`}
                          name="tipo"
                          value={valor}
                          checked={form.tipo === valor}
                          onChange={() => setForm(f => ({ ...f, tipo: valor }))}
                        />
                        <label
                          htmlFor={`tipo-${valor}`}
                          className="tipo-opcao-label"
                        >
                          <span className={`tipo-dot tipo-dot--${valor}`} />
                          <Icone size={14} strokeWidth={2} />
                          {TIPO_BLOQUEIO_LABELS[valor]}
                        </label>
                      </div>
                    ))}
                  </div>
                </div>

                <div className="campo">
                  <label>
                    Motivo <span>(opcional)</span>
                  </label>
                  <textarea
                    className="campo-textarea"
                    placeholder="Descreva o motivo da indisponibilidade…"
                    value={form.motivo}
                    onChange={e =>
                      setForm(f => ({ ...f, motivo: e.target.value }))
                    }
                    maxLength={255}
                  />
                </div>
              </div>

              <div className="modal-rodape">
                <button
                  type="button"
                  className="btn-cancelar"
                  onClick={fecharModal}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="btn-salvar"
                  disabled={salvando}
                >
                  {salvando ? 'Salvando…' : 'Registrar'}
                </button>
              </div>
            </form>
          </Modal>
        )}
      </RotaProtegida>
    </Layout>
  )
}
