import { HorarioTrabalho } from '@/tipos/horarioTrabalho'
import { BloqueioHorario } from '@/tipos/bloqueio'
import { Agendamento } from '@/tipos/agendamento'

/**
 * Grade de horários livres do profissional para o modal de novo agendamento.
 * Espelha o que o backend valida ao criar (AgendamentoServiceImpl:
 * validarPeriodo, validarHorarioTrabalho, validarBloqueioHorario e o conflito
 * com a agenda do profissional). A palavra final continua sendo do backend —
 * o conflito com outro agendamento do *paciente*, por exemplo, só ele vê.
 */

/** Intervalo entre os inícios oferecidos na grade. */
export const PASSO_MINUTOS = 30
export const DURACAO_PADRAO_MINUTOS = 60
/** Limites do backend (DURACAO_MIN_MINUTOS / DURACAO_MAX_MINUTOS). */
export const DURACAO_MIN_MINUTOS = 15
export const DURACAO_MAX_MINUTOS = 480
export const OPCOES_DURACAO = [30, 45, 60, 90, 120]

/**
 * Sem expediente cadastrado o backend não restringe horário (RF05); a grade
 * oferece então este intervalo comercial.
 */
const JANELA_SEM_EXPEDIENTE = { inicio: 8 * 60, fim: 18 * 60 }

/** Minutos desde a meia-noite. Aceita "HH:mm" e o "HH:mm:ss" da API. */
export const emMinutos = (hora: string): number => {
  const [h, m] = hora.split(':').map(Number)
  return h * 60 + m
}

/** 510 → "08:30". */
export const paraHora = (minutos: number): string =>
  `${String(Math.floor(minutos / 60)).padStart(2, '0')}:${String(
    minutos % 60,
  ).padStart(2, '0')}`

/** ISO-8601: 1=Segunda … 7=Domingo. `Date.getDay()` devolve 0 para domingo. */
export const diaSemanaISO = (data: string): number => {
  const dia = new Date(`${data}T00:00:00`).getDay()
  return dia === 0 ? 7 : dia
}

/** Data local em "yyyy-MM-dd" (toISOString usaria UTC e viraria o dia à noite). */
export const dataLocalISO = (d: Date): string =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(
    d.getDate(),
  ).padStart(2, '0')}`

export const expedienteDoDia = (
  data: string,
  horarios: HorarioTrabalho[],
): HorarioTrabalho[] =>
  horarios
    .filter(h => h.diaSemana === diaSemanaISO(data))
    .sort((a, b) => emMinutos(a.horaInicio) - emMinutos(b.horaInicio))

export const descreverExpediente = (janelas: HorarioTrabalho[]): string =>
  janelas
    .map(j => `${j.horaInicio.slice(0, 5)}–${j.horaFim.slice(0, 5)}`)
    .join(' · ')

/**
 * Próxima data (a partir de `data`, exclusive) em que o profissional tem
 * expediente. Procura até duas semanas — se não houver, devolve null.
 */
export const proximoDiaDeAtendimento = (
  data: string,
  horarios: HorarioTrabalho[],
): string | null => {
  if (horarios.length === 0) return null
  const d = new Date(`${data}T00:00:00`)
  for (let i = 0; i < 14; i++) {
    d.setDate(d.getDate() + 1)
    const candidata = dataLocalISO(d)
    if (expedienteDoDia(candidata, horarios).length > 0) return candidata
  }
  return null
}

export interface SlotHorario {
  /** "HH:mm" */
  inicio: string
  fim: string
  livre: boolean
  /** Por que não está livre (vira o title do botão). */
  motivo?: string
}

interface ParametrosGrade {
  data: string
  duracaoMinutos: number
  horarios: HorarioTrabalho[]
  bloqueios: BloqueioHorario[]
  agendamentos: Agendamento[]
  agora: Date
}

/** "yyyy-MM-ddTHH:mm" de um LocalDateTime da API (com ou sem segundos). */
const minutoISO = (iso: string): string => iso.slice(0, 16)

const sobrepoe = (
  ini: string,
  fim: string,
  outroIni: string,
  outroFim: string,
) => ini < minutoISO(outroFim) && fim > minutoISO(outroIni)

/**
 * Inícios possíveis no dia, de PASSO em PASSO, em que o atendimento inteiro
 * (início + duração) cabe numa janela de expediente. Cada um vem marcado como
 * livre ou com o motivo da indisponibilidade.
 */
export const gerarSlots = ({
  data,
  duracaoMinutos,
  horarios,
  bloqueios,
  agendamentos,
  agora,
}: ParametrosGrade): SlotHorario[] => {
  if (!data || duracaoMinutos <= 0) return []

  const janelas =
    horarios.length === 0
      ? [JANELA_SEM_EXPEDIENTE]
      : expedienteDoDia(data, horarios).map(h => ({
          inicio: emMinutos(h.horaInicio),
          fim: emMinutos(h.horaFim),
        }))

  const hoje = dataLocalISO(agora)
  const agoraMin = agora.getHours() * 60 + agora.getMinutes()
  const ocupados = agendamentos.filter(a => a.status !== 'CANCELADO')

  const slots: SlotHorario[] = []
  for (const janela of janelas) {
    for (
      let t = janela.inicio;
      t + duracaoMinutos <= janela.fim;
      t += PASSO_MINUTOS
    ) {
      const inicio = paraHora(t)
      const fim = paraHora(t + duracaoMinutos)
      const ini = `${data}T${inicio}`
      const fimIso = `${data}T${fim}`

      let motivo: string | undefined
      if (data < hoje || (data === hoje && t <= agoraMin)) {
        motivo = 'Horário já passou'
      } else {
        const bloqueio = bloqueios.find(b =>
          sobrepoe(ini, fimIso, b.inicioEm, b.fimEm),
        )
        const ocupado = ocupados.find(a =>
          sobrepoe(ini, fimIso, a.inicioEm, a.fimEm),
        )
        if (bloqueio) {
          motivo = bloqueio.motivo
            ? `Indisponível: ${bloqueio.motivo}`
            : 'Profissional indisponível'
        } else if (ocupado) {
          motivo = ocupado.nomePaciente
            ? `Ocupado: ${ocupado.nomePaciente}`
            : 'Já existe agendamento neste horário'
        }
      }
      slots.push({ inicio, fim, livre: !motivo, motivo })
    }
  }
  return slots
}
