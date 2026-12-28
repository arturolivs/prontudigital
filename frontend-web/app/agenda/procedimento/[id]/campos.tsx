'use client'

import {
  createContext,
  useContext,
  useEffect,
  useId,
  useRef,
  useState,
} from 'react'
import { AlertCircle, ChevronDown } from 'lucide-react'
import { MENSAGENS } from '@/lib/mensagens'
import { EstadoValidacao } from './validacao'

// Campos reutilizados pelas fichas preenchidas durante a consulta
// (Anamnese, Evolução de Enfermagem e Evolução Diária – Curativos).

export type MudancaCampo = React.ChangeEvent<
  HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement
>

export function BloqueadoTag() {
  return (
    <span className="proc-obs-bloqueado-tag">
      Bloqueado — clique em Iniciar
    </span>
  )
}

// ── Card recolhível ──────────────────────────────────────────────
//
// Grupo do formulário (Cadastro, Anamnese, seções das fichas…) que abre e
// fecha pelo cabeçalho, como o card de paciente da tela de Pacientes.
// Fechado, o conteúdo continua montado (só fica oculto): o que foi digitado
// não se perde e os painéis (anexos, prescrições…) não recarregam.

const EVENTO_ABRIR_PENDENTES = 'proc:abrir-cards-com-pendencia'

/**
 * Abre os cards fechados que escondem um campo pendente. Chamar dentro de um
 * efeito e rolar até o erro só no render seguinte: a abertura é um setState
 * de cada card, aplicado no mesmo lote do setState de quem chamou.
 */
export function abrirCardsComPendencia() {
  window.dispatchEvent(new Event(EVENTO_ABRIR_PENDENTES))
}

export function CardRecolhivel({
  icone,
  titulo,
  extra,
  children,
}: {
  icone: React.ReactNode
  titulo: React.ReactNode
  /** Etiquetas no cabeçalho, à direita do título (bloqueado, pendências…). */
  extra?: React.ReactNode
  children: React.ReactNode
}) {
  const [aberto, setAberto] = useState(true)
  const idCorpo = useId()
  const corpoRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const aoPedirAbertura = () => {
      if (corpoRef.current?.querySelector('.proc-campo--erro')) {
        setAberto(true)
      }
    }
    window.addEventListener(EVENTO_ABRIR_PENDENTES, aoPedirAbertura)
    return () =>
      window.removeEventListener(EVENTO_ABRIR_PENDENTES, aoPedirAbertura)
  }, [])

  return (
    <div
      className={`proc-card proc-full${aberto ? '' : ' proc-card--fechado'}`}
    >
      <button
        type="button"
        className="proc-card-header proc-card-header--recolhivel"
        onClick={() => setAberto(v => !v)}
        aria-expanded={aberto}
        aria-controls={idCorpo}
      >
        {icone}
        <span className="proc-card-titulo">{titulo}</span>
        {extra}
        <ChevronDown
          size={16}
          className="proc-card-chevron"
          aria-hidden="true"
        />
      </button>
      <div id={idCorpo} ref={corpoRef} hidden={!aberto}>
        {children}
      </div>
    </div>
  )
}

// ── Obrigatoriedade ──────────────────────────────────────────────
//
// Cada ficha envolve seus campos em <ValidacaoFicha> com o estado
// calculado a partir das regras de validacao.ts. O campo se identifica
// pela prop `campo` (a chave do formulário) e, a partir dela, mostra o
// asterisco de obrigatório e o erro de pendência — sem que cada ficha
// precise repassar `obrigatorio`/`erro` campo a campo.

const SEM_VALIDACAO: EstadoValidacao = {
  obrigatorios: new Set(),
  pendentes: new Set(),
}

const ContextoValidacao = createContext<EstadoValidacao>(SEM_VALIDACAO)

export function ValidacaoFicha({
  estado,
  children,
}: {
  estado: EstadoValidacao
  children: React.ReactNode
}) {
  return (
    <ContextoValidacao.Provider value={estado}>
      {children}
    </ContextoValidacao.Provider>
  )
}

export function Campo({
  label,
  children,
  className = '',
  campo,
}: {
  label: string
  children: React.ReactNode
  className?: string
  /** Chave do formulário; liga o campo às regras de obrigatoriedade. */
  campo?: string
}) {
  const { obrigatorios, pendentes } = useContext(ContextoValidacao)
  const obrigatorio = campo !== undefined && obrigatorios.has(campo)
  const pendente = campo !== undefined && pendentes.has(campo)

  return (
    <div
      className={`proc-campo${pendente ? ' proc-campo--erro' : ''} ${className}`}
    >
      <label className="proc-campo-label">
        {label}
        {obrigatorio && (
          <span className="proc-campo-obrigatorio" title="Obrigatório">
            {' '}
            *<span className="sr-only">(obrigatório)</span>
          </span>
        )}
      </label>
      {pendente && (
        <p className="proc-campo-erro">
          <AlertCircle size={13} aria-hidden="true" />
          {MENSAGENS.validacao.campoObrigatorio}
        </p>
      )}
      {children}
    </div>
  )
}

export function CheckItem({
  label,
  checked,
  onChange,
  disabled,
}: {
  label: string
  checked: boolean
  onChange: (valor: boolean) => void
  disabled?: boolean
}) {
  return (
    <label className="proc-check">
      <input
        type="checkbox"
        checked={checked}
        onChange={e => onChange(e.target.checked)}
        disabled={disabled}
      />
      <span>{label}</span>
    </label>
  )
}

/** Select de escolha única a partir de uma lista de opções da ficha. */
export function CampoSelect<T extends string>({
  label,
  opcoes,
  valor,
  onChange,
  disabled,
  campo,
}: {
  label: string
  opcoes: { value: T; label: string }[]
  valor: string
  onChange: (e: MudancaCampo) => void
  disabled?: boolean
  campo?: string
}) {
  return (
    <Campo label={label} campo={campo}>
      <select
        className="proc-campo-select"
        value={valor}
        onChange={onChange}
        disabled={disabled}
      >
        <option value="">Não informado</option>
        {opcoes.map(op => (
          <option key={op.value} value={op.value}>
            {op.label}
          </option>
        ))}
      </select>
    </Campo>
  )
}

/**
 * Campo de texto de uma linha.
 *
 * `maxLength` deve espelhar o `@Size` do DTO correspondente: sem ele o
 * usuário só descobre que passou do limite quando o backend recusa a ficha
 * inteira com 422, depois de já ter preenchido tudo.
 */
export function CampoTexto({
  label,
  valor,
  onChange,
  disabled,
  placeholder,
  tipo = 'text',
  maxLength,
  max,
  campo,
}: {
  label: string
  valor: string
  onChange: (e: MudancaCampo) => void
  disabled?: boolean
  placeholder?: string
  tipo?: 'text' | 'date' | 'time'
  maxLength?: number
  /** Limite superior; em `tipo="date"` use `hojeISO()` para barrar datas futuras. */
  max?: string
  campo?: string
}) {
  return (
    <Campo label={label} campo={campo}>
      <input
        className="proc-campo-input"
        type={tipo}
        value={valor}
        onChange={onChange}
        disabled={disabled}
        placeholder={placeholder}
        maxLength={maxLength}
        max={max}
      />
    </Campo>
  )
}

/**
 * Data de hoje no formato `yyyy-MM-dd` que `<input type="date">` exige.
 *
 * Usa o fuso local em vez de `toISOString()` direto: no Brasil (UTC-3) o UTC
 * já virou o dia seguinte a partir das 21h, e o campo passaria a aceitar
 * "amanhã" como se fosse hoje.
 */
export function hojeISO(): string {
  const agora = new Date()
  const local = new Date(agora.getTime() - agora.getTimezoneOffset() * 60000)
  return local.toISOString().slice(0, 10)
}

/**
 * Escala de 0 a 10 em slider (dor, conforme os modelos das fichas).
 *
 * O valor vazio significa "não informado" e é gravado como null — diferente de
 * zero, que afirma ausência de dor. Como um slider não representa ausência de
 * valor, o estado vazio mostra o rótulo "Não informado" e a marca fica em 0
 * até a primeira interação; o botão limpar devolve ao não informado.
 */
export function CampoEscala({
  label,
  valor,
  onChange,
  onLimpar,
  disabled,
  min = 0,
  max = 10,
  campo,
}: {
  label: string
  valor: string
  onChange: (e: MudancaCampo) => void
  onLimpar: () => void
  disabled?: boolean
  min?: number
  max?: number
  campo?: string
}) {
  const informado = valor.trim() !== ''
  return (
    <Campo label={label} campo={campo}>
      <div className="proc-escala">
        <input
          className="proc-escala-slider"
          type="range"
          min={min}
          max={max}
          step={1}
          value={informado ? valor : String(min)}
          onChange={onChange}
          disabled={disabled}
          aria-label={label}
          aria-valuetext={informado ? valor : 'Não informado'}
        />
        <span
          className={`proc-escala-valor${informado ? '' : ' proc-escala-valor--vazio'}`}
        >
          {informado ? valor : 'Não informado'}
        </span>
        {informado && !disabled && (
          <button
            type="button"
            className="proc-escala-limpar"
            onClick={onLimpar}
            aria-label={`Limpar ${label}`}
          >
            ✕
          </button>
        )}
      </div>
    </Campo>
  )
}

/** Campo numérico (dimensões, escalas, contagens). */
export function CampoNumero({
  label,
  valor,
  onChange,
  disabled,
  min = '0',
  max,
  step = '0.1',
  placeholder = '0',
  campo,
}: {
  label: string
  valor: string
  onChange: (e: MudancaCampo) => void
  disabled?: boolean
  min?: string
  max?: string
  step?: string
  placeholder?: string
  campo?: string
}) {
  return (
    <Campo label={label} campo={campo}>
      <input
        className="proc-campo-input"
        type="number"
        min={min}
        max={max}
        step={step}
        value={valor}
        onChange={onChange}
        disabled={disabled}
        placeholder={placeholder}
      />
    </Campo>
  )
}

/** Campo de texto multilinha. */
export function CampoTextarea({
  label,
  valor,
  onChange,
  disabled,
  placeholder,
  rows = 3,
  maxLength,
  campo,
}: {
  label: string
  valor: string
  onChange: (e: MudancaCampo) => void
  disabled?: boolean
  placeholder?: string
  rows?: number
  maxLength?: number
  campo?: string
}) {
  return (
    <Campo label={label} campo={campo}>
      <textarea
        className="proc-campo-textarea"
        value={valor}
        onChange={onChange}
        disabled={disabled}
        placeholder={placeholder}
        rows={rows}
        maxLength={maxLength}
      />
    </Campo>
  )
}

/**
 * Pergunta Sim/Não dos modelos. Quando `onDetalheChange` é informado,
 * exibe a caixa de texto que o modelo traz logo abaixo da pergunta.
 * O valor `undefined` representa a pergunta ainda não respondida.
 */
export function CampoSimNao({
  label,
  valor,
  onChange,
  disabled,
  detalhe,
  onDetalheChange,
  detalhePlaceholder = 'Detalhe (opcional)',
  campo,
}: {
  label: string
  valor?: boolean
  onChange: (valor: boolean) => void
  disabled?: boolean
  detalhe?: string
  onDetalheChange?: (e: MudancaCampo) => void
  detalhePlaceholder?: string
  campo?: string
}) {
  const nome = useId()
  return (
    <Campo label={label} campo={campo}>
      <div className="proc-radio-grupo">
        <label className="proc-radio">
          <input
            type="radio"
            name={nome}
            checked={valor === true}
            onChange={() => onChange(true)}
            disabled={disabled}
          />
          <span>Sim</span>
        </label>
        <label className="proc-radio">
          <input
            type="radio"
            name={nome}
            checked={valor === false}
            onChange={() => onChange(false)}
            disabled={disabled}
          />
          <span>Não</span>
        </label>
      </div>
      {onDetalheChange && (
        <input
          className="proc-campo-input proc-campo-detalhe"
          value={detalhe ?? ''}
          onChange={onDetalheChange}
          disabled={disabled}
          placeholder={detalhePlaceholder}
        />
      )}
    </Campo>
  )
}

/** Linha da tabela "Intervenção × Observação" / "Ação × Observações" do modelo. */
export function LinhaObservacao({
  rotulo,
  valor,
  onChange,
  disabled,
  placeholder,
  maxLength,
  campo,
}: {
  rotulo: string
  valor: string
  onChange: (e: MudancaCampo) => void
  disabled?: boolean
  placeholder?: string
  maxLength?: number
  campo?: string
}) {
  return (
    <Campo label={rotulo} campo={campo}>
      <input
        className="proc-campo-input"
        value={valor}
        onChange={onChange}
        disabled={disabled}
        placeholder={placeholder}
        maxLength={maxLength}
      />
    </Campo>
  )
}

/** Subtítulo de bloco dentro de uma seção da ficha. */
export function SubSecao({ titulo }: { titulo: string }) {
  return <h3 className="proc-subsecao">{titulo}</h3>
}
