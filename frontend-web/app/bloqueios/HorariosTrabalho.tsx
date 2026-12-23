'use client'

import { useCallback, useEffect, useMemo, useState } from 'react'
import { CalendarClock, Clock, Plus, X } from 'lucide-react'
import { horarioTrabalhoAPI } from '@/lib/horarioTrabalho.service'
import { DIAS_SEMANA_TRABALHO, HorarioTrabalho } from '@/tipos/horarioTrabalho'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import { useNotificacao } from '@/contexts/ToastContext'

// RF05 — a semana-padrão do profissional, e a ÚNICA regra semanal da agenda.
// Cada dia aceita várias faixas; o que fica entre elas (o almoço, por
// exemplo) é tempo sem atendimento. Exceções com data — férias, folga num
// dia, urgência — são as indisponibilidades, na mesma tela, logo abaixo.
// Sem nenhuma faixa cadastrada o backend não restringe os agendamentos.

const formatarHora = (hora: string) => hora.slice(0, 5)

interface HorariosTrabalhoProps {
  profissionalUuid: string | null
}

export default function HorariosTrabalho({
  profissionalUuid,
}: HorariosTrabalhoProps) {
  const { exibirNotificacao } = useNotificacao()

  const [horarios, setHorarios] = useState<HorarioTrabalho[]>([])
  const [carregando, setCarregando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const [formAberto, setFormAberto] = useState(false)
  const [diasSemana, setDiasSemana] = useState<number[]>([])
  const [horaInicio, setHoraInicio] = useState('08:00')
  const [horaFim, setHoraFim] = useState('12:00')

  const carregar = useCallback(async () => {
    if (!profissionalUuid) return
    setCarregando(true)
    try {
      setHorarios(await horarioTrabalhoAPI.listar(profissionalUuid))
    } catch {
      exibirNotificacao(MENSAGENS.erro.carregarHorariosTrabalho, 'error')
    } finally {
      setCarregando(false)
    }
  }, [profissionalUuid, exibirNotificacao])

  useEffect(() => {
    carregar()
  }, [carregar])

  // Uma linha por dia da semana, com as faixas em ordem de horário.
  const porDia = useMemo(
    () =>
      DIAS_SEMANA_TRABALHO.map(dia => ({
        ...dia,
        janelas: horarios
          .filter(h => h.diaSemana === dia.valor)
          .sort((a, b) => a.horaInicio.localeCompare(b.horaInicio)),
      })).filter(dia => dia.janelas.length > 0),
    [horarios],
  )

  const alternarDia = (dia: number) =>
    setDiasSemana(prev =>
      prev.includes(dia) ? prev.filter(d => d !== dia) : [...prev, dia],
    )

  const handleCriar = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!profissionalUuid) return

    if (diasSemana.length === 0) {
      exibirNotificacao(MENSAGENS.validacao.selecioneDiaSemana, 'error')
      return
    }
    if (horaFim <= horaInicio) {
      exibirNotificacao(MENSAGENS.validacao.horarioTerminoInvalido, 'error')
      return
    }

    setSalvando(true)
    // Um POST por dia: o endpoint cadastra uma faixa por vez. allSettled
    // para não perder as que deram certo quando um dos dias é recusado
    // (faixa sobreposta a outra já cadastrada, por exemplo).
    const resultados = await Promise.allSettled(
      diasSemana.map(dia =>
        horarioTrabalhoAPI.criar({
          profissionalUuid,
          diaSemana: dia,
          horaInicio: `${horaInicio}:00`,
          horaFim: `${horaFim}:00`,
        }),
      ),
    )
    const criadas = resultados
      .filter(
        (r): r is PromiseFulfilledResult<HorarioTrabalho> =>
          r.status === 'fulfilled',
      )
      .map(r => r.value)
    const falha = resultados.find(
      (r): r is PromiseRejectedResult => r.status === 'rejected',
    )

    setHorarios(prev => [...prev, ...criadas])
    if (falha) {
      exibirNotificacao(
        mensagemErro(falha.reason, MENSAGENS.erro.criarHorarioTrabalho),
        'error',
      )
    } else {
      setDiasSemana([])
      setFormAberto(false)
      exibirNotificacao(MENSAGENS.sucesso.horarioTrabalhoCriado, 'success')
    }
    setSalvando(false)
  }

  const handleExcluir = async (horario: HorarioTrabalho) => {
    try {
      await horarioTrabalhoAPI.remover(horario.id)
      setHorarios(prev => prev.filter(h => h.id !== horario.id))
      exibirNotificacao(MENSAGENS.sucesso.horarioTrabalhoRemovido, 'success')
    } catch (err) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.removerHorarioTrabalho),
        'error',
      )
    }
  }

  if (!profissionalUuid) return null

  return (
    <section className="ht-secao">
      <div className="ht-titulo">
        <h2>
          <CalendarClock size={18} strokeWidth={2} />
          Horário de trabalho
        </h2>
        <button
          type="button"
          className="ht-btn-adicionar"
          onClick={() => setFormAberto(aberto => !aberto)}
          aria-expanded={formAberto}
        >
          <Plus size={14} strokeWidth={2} />
          {formAberto ? 'Cancelar' : 'Adicionar faixa'}
        </button>
      </div>
      <p className="ht-ajuda">
        As faixas em que você atende, toda semana. Para o intervalo de almoço,
        cadastre duas faixas no mesmo dia — por exemplo, 08:00–12:00 e
        13:00–18:00.
      </p>

      {formAberto && (
        <form className="ht-form" onSubmit={handleCriar}>
          <div className="ht-dias">
            {DIAS_SEMANA_TRABALHO.map(dia => (
              <button
                key={dia.valor}
                type="button"
                className={`ht-dia${
                  diasSemana.includes(dia.valor) ? ' ht-dia--ativo' : ''
                }`}
                onClick={() => alternarDia(dia.valor)}
                aria-pressed={diasSemana.includes(dia.valor)}
                title={dia.label}
              >
                {dia.abrev}
              </button>
            ))}
          </div>
          <div className="ht-horas">
            <label>
              Das
              <input
                type="time"
                value={horaInicio}
                onChange={e => setHoraInicio(e.target.value)}
                className="filtro-input"
              />
            </label>
            <label>
              às
              <input
                type="time"
                value={horaFim}
                onChange={e => setHoraFim(e.target.value)}
                className="filtro-input"
              />
            </label>
            <button type="submit" className="ht-btn-salvar" disabled={salvando}>
              {salvando ? 'Salvando...' : 'Salvar'}
            </button>
          </div>
        </form>
      )}

      {carregando ? (
        <p className="ht-vazio">Carregando...</p>
      ) : porDia.length === 0 ? (
        <p className="ht-vazio">
          Nenhum horário definido — você pode ser agendado a qualquer hora.
        </p>
      ) : (
        <div className="ht-lista">
          {porDia.map(dia => (
            <div key={dia.valor} className="ht-linha">
              <span className="ht-dia-nome">{dia.label}</span>
              <div className="ht-janelas">
                {dia.janelas.map(janela => (
                  <span key={janela.id} className="ht-janela">
                    <Clock size={12} strokeWidth={2} />
                    {formatarHora(janela.horaInicio)}–
                    {formatarHora(janela.horaFim)}
                    <button
                      type="button"
                      className="ht-janela-remover"
                      onClick={() => handleExcluir(janela)}
                      aria-label={`Remover ${dia.label} ${formatarHora(
                        janela.horaInicio,
                      )}–${formatarHora(janela.horaFim)}`}
                      title="Remover faixa"
                    >
                      <X size={13} strokeWidth={2.25} />
                    </button>
                  </span>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
