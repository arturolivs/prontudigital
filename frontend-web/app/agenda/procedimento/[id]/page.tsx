'use client'

import { useState, useEffect, use } from 'react'
import { useRouter } from 'next/navigation'
import { useAuth } from '@/contexts/AuthContext'
import { useNotificacao } from '@/contexts/ToastContext'
import { agendamentoAPI } from '@/lib/agendamento.service'
import { anamneseAPI } from '@/lib/anamnese.service'
import { usuariosAPI } from '@/lib/usuario.service'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import { mascaraCEP, mascaraCPF, mascaraTelefone } from '@/lib/mascaras'
import {
  Agendamento,
  EvolucaoCurativo,
  EvolucaoCurativoRequisicao,
  TecidoLeito,
  InfeccaoInflamacaoCurativo,
  ExsudatoTime,
  BordasFerida,
  TipoDesbridamento,
  AvaliacaoEvolucao,
} from '@/tipos/agendamento'
import { nomeProcedimento } from '@/tipos/TipoProcedimento'
import { ROTULO_LOCAL_ATENDIMENTO } from '@/tipos/LocalAtendimento'
import { RotaProtegida } from '@/components/RotaProtegida'
import Layout from '@/components/Layout/Layout'
import Modal from '@/components/Modal'
import {
  ArrowLeft,
  Calendar,
  Clock,
  User,
  Tag,
  Stethoscope,
  MapPin,
  Circle,
  CheckCircle,
  FileText,
  History,
  Activity,
  Pill,
  Play,
  CalendarPlus,
  Eye,
  Scissors,
  MessageSquare,
  BookOpen,
  Paperclip,
  FileSignature,
  ChevronRight,
  ExternalLink,
} from 'lucide-react'
import PainelAnexos from '@/components/PainelProntuario/PainelAnexos'
import PainelPrescricoes from '@/components/PainelProntuario/PainelPrescricoes'
import PainelAtestados from '@/components/PainelProntuario/PainelAtestados'
import {
  abrirCardsComPendencia,
  BloqueadoTag,
  CardRecolhivel,
  Campo,
  CampoEscala,
  CampoSelect,
  CheckItem,
  LinhaObservacao,
  MudancaCampo,
  ValidacaoFicha,
} from './campos'
import FichaAnamnese, {
  AnamneseForm,
  ANAMNESE_INICIAL,
  anamneseParaApi,
  anamneseParaFormulario,
} from './FichaAnamnese'
import FichaEnfermagem, {
  EnfermagemForm,
  ENFERMAGEM_INICIAL,
  enfermagemParaApi,
  enfermagemParaFormulario,
} from './FichaEnfermagem'
import CadastroPaciente, {
  CadastroPacienteForm,
  CADASTRO_PACIENTE_INICIAL,
  cadastroPacienteParaApi,
  cadastroPacienteParaFormulario,
} from './CadastroPaciente'
import {
  estadoValidacao,
  mensagemCamposObrigatorios,
  regrasAnamnese,
  regrasCurativo,
  regrasEnfermagem,
  validarAnamnese,
  validarCurativo,
  validarEnfermagem,
} from './validacao'
import './procedimento.css'

// ── Ficha de Evolução Diária – Curativos ─────────────────────────
// Preenchida apenas em agendamentos do tipo TRATAMENTO.

type EvolucaoForm = {
  // 1. Avaliação diária da ferida
  comprimento: string
  largura: string
  profundidade: string
  tecido: string
  infeccaoInflamacao: string
  exsudato: string
  bordas: string
  odorPresente: boolean
  dorEscala: string
  pelePerilesional: string
  // 2. Intervenções realizadas
  limpezaIrrigacao: string
  desbridamento: string
  desbridamentoObs: string
  coberturaPrimaria: string
  orientacoesPaciente: string
  // 3. Avaliação da evolução
  evolucao: string
  observacoes: string
  // 4. Plano / ações futuras
  planoManterConduta: string
  planoAlterarCobertura: string
  planoSolicitarExames: string
  planoEncaminhamento: string
  retornoPrevisto: string
}

const EVOLUCAO_INICIAL: EvolucaoForm = {
  comprimento: '',
  largura: '',
  profundidade: '',
  tecido: '',
  infeccaoInflamacao: '',
  exsudato: '',
  bordas: '',
  odorPresente: false,
  dorEscala: '',
  pelePerilesional: '',
  limpezaIrrigacao: '',
  desbridamento: '',
  desbridamentoObs: '',
  coberturaPrimaria: '',
  orientacoesPaciente: '',
  evolucao: '',
  observacoes: '',
  planoManterConduta: '',
  planoAlterarCobertura: '',
  planoSolicitarExames: '',
  planoEncaminhamento: '',
  retornoPrevisto: '',
}

// ── Opções (legenda TIME do modelo) ──────────────────────────────

const OPCOES_TECIDO: { value: TecidoLeito; label: string }[] = [
  { value: 'GRANULACAO', label: 'G — Granulação' },
  { value: 'ESFACELO', label: 'E — Esfacelo' },
  { value: 'NECROSE', label: 'N — Necrose' },
  { value: 'EPITELIZACAO', label: 'EP — Epitelização' },
]

const OPCOES_INFECCAO: {
  value: InfeccaoInflamacaoCurativo
  label: string
}[] = [
  { value: 'AUSENTE', label: '0 — Ausente' },
  { value: 'LOCAL', label: '1 — Local' },
  { value: 'SISTEMICA', label: '2 — Sistêmica' },
]

const OPCOES_EXSUDATO: { value: ExsudatoTime; label: string }[] = [
  { value: 'AUSENTE', label: '0 — Ausente' },
  { value: 'PEQUENO', label: '1 — Pequeno' },
  { value: 'MODERADO', label: '2 — Moderado' },
  { value: 'INTENSO', label: '3 — Intenso' },
]

const OPCOES_BORDAS: { value: BordasFerida; label: string }[] = [
  { value: 'INTEGRAS', label: 'I — Íntegras' },
  { value: 'MACERADAS', label: 'M — Maceradas' },
  { value: 'DESCOLADAS', label: 'D — Descoladas' },
  { value: 'EPITELIZANDO', label: 'EP — Epitelizando' },
]

const OPCOES_DESBRIDAMENTO: { value: TipoDesbridamento; label: string }[] = [
  { value: 'NAO', label: 'Não' },
  { value: 'AUTOLITICO', label: 'Autolítico' },
  { value: 'INSTRUMENTAL', label: 'Instrumental' },
  { value: 'ENZIMATICO', label: 'Enzimático' },
]

const OPCOES_EVOLUCAO: { value: AvaliacaoEvolucao; label: string }[] = [
  { value: 'MELHORA', label: 'Melhora' },
  { value: 'ESTAVEL', label: 'Estável' },
  { value: 'PIORA', label: 'Piora' },
]

// ── Limites da ficha ─────────────────────────────────────────────
//
// Espelham as restrições de EvolucaoCurativoRequestDTO no backend. Se
// divergirem, o usuário preenche a ficha inteira e só descobre o problema
// no 422 devolvido ao finalizar a consulta.

/** `@Size(max = 5000)` — campos descritivos longos. */
const LIMITE_TEXTO_LONGO = 5000
/** `@Size(max = 1000)` — cobertura, plano de ações e retorno. */
const LIMITE_TEXTO_CURTO = 1000
/** `@Min(0) @Max(10)` — escala de dor. */
const DOR_MIN = 0
const DOR_MAX = 10

/**
 * Teto das medidas da ferida, em cm.
 *
 * O DTO não valida as dimensões: elas seguem direto para colunas
 * `NUMERIC(6,2)` e estouram no Postgres como erro 500. O limite é 999,99 e
 * não 9999,99 (o teto da coluna) porque `areaAproximada` = C × L vai para uma
 * `NUMERIC(8,2)`: com 999,99 a área máxima é 999.980, que ainda cabe.
 */
const DIMENSAO_MAX = 999.99

/**
 * Valida o que o navegador não consegue impedir sozinho.
 *
 * Os `maxLength` dos campos já barram o `@Size` na digitação, mas `min`/`max`
 * de um input `type="number"` limitam apenas as setas — não impedem digitar
 * ou colar 15. O backend também aceitaria 4.5 arredondando para 4
 * (ACCEPT_FLOAT_AS_INT do Jackson), o que falsearia a escala em silêncio.
 *
 * Retorna a mensagem do primeiro problema encontrado, ou `null` se estiver ok.
 */
function validarEvolucao(form: EvolucaoForm): string | null {
  const dimensoes = [form.comprimento, form.largura, form.profundidade]
  for (const bruto of dimensoes) {
    const texto = bruto.trim()
    if (!texto) continue
    const medida = Number(texto)
    if (!Number.isFinite(medida) || medida < 0 || medida > DIMENSAO_MAX) {
      return MENSAGENS.validacao.medidaForaDaFaixa
    }
  }

  const dor = form.dorEscala.trim()
  if (!dor) return null

  const valor = Number(dor)
  if (!Number.isInteger(valor) || valor < DOR_MIN || valor > DOR_MAX) {
    return MENSAGENS.validacao.dorForaDaEscala
  }
  return null
}

// ── Conversões formulário ↔ API ──────────────────────────────────

function numParaTexto(n?: number): string {
  return n == null ? '' : n.toString()
}

function txt(valor: string): string | undefined {
  return valor.trim() ? valor : undefined
}

function num(valor: string): number | undefined {
  return valor.trim() ? Number(valor) : undefined
}

/** Área aproximada da ferida (C × L), arredondada a 2 casas. */
function calcularArea(
  comprimento?: number,
  largura?: number,
): number | undefined {
  if (comprimento == null || largura == null) return undefined
  return Math.round(comprimento * largura * 100) / 100
}

function evolucaoFromAgendamento(ag: Agendamento): EvolucaoForm {
  const ec = ag.evolucaoCurativo
  return {
    comprimento: numParaTexto(ec?.comprimento),
    largura: numParaTexto(ec?.largura),
    profundidade: numParaTexto(ec?.profundidade),
    tecido: ec?.tecido ?? '',
    infeccaoInflamacao: ec?.infeccaoInflamacao ?? '',
    exsudato: ec?.exsudato ?? '',
    bordas: ec?.bordas ?? '',
    odorPresente: ec?.odorPresente ?? false,
    dorEscala: numParaTexto(ec?.dorEscala),
    pelePerilesional: ec?.pelePerilesional ?? '',
    limpezaIrrigacao: ec?.limpezaIrrigacao ?? '',
    desbridamento: ec?.desbridamento ?? '',
    desbridamentoObs: ec?.desbridamentoObs ?? '',
    coberturaPrimaria: ec?.coberturaPrimaria ?? '',
    orientacoesPaciente: ec?.orientacoesPaciente ?? '',
    evolucao: ec?.evolucao ?? '',
    observacoes: ec?.observacoes ?? '',
    planoManterConduta: ec?.planoManterConduta ?? '',
    planoAlterarCobertura: ec?.planoAlterarCobertura ?? '',
    planoSolicitarExames: ec?.planoSolicitarExames ?? '',
    planoEncaminhamento: ec?.planoEncaminhamento ?? '',
    retornoPrevisto: ec?.retornoPrevisto ?? '',
  }
}

function evolucaoParaApi(form: EvolucaoForm): EvolucaoCurativoRequisicao {
  const comprimento = num(form.comprimento)
  const largura = num(form.largura)

  return {
    comprimento,
    largura,
    profundidade: num(form.profundidade),
    areaAproximada: calcularArea(comprimento, largura),
    tecido: (form.tecido as TecidoLeito) || undefined,
    infeccaoInflamacao:
      (form.infeccaoInflamacao as InfeccaoInflamacaoCurativo) || undefined,
    exsudato: (form.exsudato as ExsudatoTime) || undefined,
    bordas: (form.bordas as BordasFerida) || undefined,
    odorPresente: form.odorPresente,
    dorEscala: num(form.dorEscala),
    pelePerilesional: txt(form.pelePerilesional),
    limpezaIrrigacao: txt(form.limpezaIrrigacao),
    desbridamento: (form.desbridamento as TipoDesbridamento) || undefined,
    desbridamentoObs: txt(form.desbridamentoObs),
    coberturaPrimaria: txt(form.coberturaPrimaria),
    orientacoesPaciente: txt(form.orientacoesPaciente),
    evolucao: (form.evolucao as AvaliacaoEvolucao) || undefined,
    observacoes: txt(form.observacoes),
    planoManterConduta: txt(form.planoManterConduta),
    planoAlterarCobertura: txt(form.planoAlterarCobertura),
    planoSolicitarExames: txt(form.planoSolicitarExames),
    planoEncaminhamento: txt(form.planoEncaminhamento),
    retornoPrevisto: txt(form.retornoPrevisto),
  }
}

// ── Helpers ──────────────────────────────────────────────────────

const fmt = {
  hora: (iso: string) =>
    new Date(iso).toLocaleTimeString('pt-BR', {
      hour: '2-digit',
      minute: '2-digit',
    }),

  data: (iso: string) =>
    new Date(iso).toLocaleDateString('pt-BR', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }),

  dataCurta: (iso: string) =>
    new Date(iso).toLocaleDateString('pt-BR', {
      day: '2-digit',
      month: 'short',
    }),

  duracao: (inicio: string, fim: string): string => {
    const min = Math.floor(
      (new Date(fim).getTime() - new Date(inicio).getTime()) / 60000,
    )
    if (min < 60) return `${min} min`
    const h = Math.floor(min / 60)
    const m = min % 60
    return m > 0 ? `${h}h${m}min` : `${h}h`
  },
}

const ROTULO_STATUS: Record<string, string> = {
  AGENDADO: 'Agendado',
  CONFIRMADO: 'Confirmado',
  REALIZADO: 'Realizado',
  CANCELADO: 'Cancelado',
  REMARCADO: 'Remarcado',
  NAO_COMPARECEU: 'Não compareceu',
}

const ROTULO_TIPO: Record<string, string> = {
  AVALIACAO: 'Avaliação',
  TRATAMENTO: 'Tratamento',
}

// ── Sub-componentes ───────────────────────────────────────────────

function StatusBadge({ status }: { status: string }) {
  return (
    <span className={`proc-status proc-status--${status}`}>
      {ROTULO_STATUS[status] ?? status}
    </span>
  )
}

function TipoBadge({ tipo }: { tipo: string }) {
  const classe =
    tipo === 'AVALIACAO' ? 'proc-tipo-avaliacao' : 'proc-tipo-tratamento'
  const Icon = tipo === 'AVALIACAO' ? Activity : Pill
  return (
    <span className={`proc-tipo-badge ${classe}`}>
      <Icon size={12} strokeWidth={2.5} />
      {ROTULO_TIPO[tipo] ?? tipo}
    </span>
  )
}

// ── Detalhe de uma consulta anterior ─────────────────────────────
//
// A linha do tempo do histórico vem de `getTratamentosPorAvaliacao`, que
// devolve AgendamentoViewDTO — sem as fichas clínicas. Por isso o modal busca
// a consulta por id ao abrir: só `GET /api/agendamentos/{id}` traz
// evolucaoCurativo/evolucaoEnfermagem.

type LinhaFicha = { rotulo: string; valor: string }

/** Converte o valor do enum no rótulo que a ficha exibe. */
function rotuloOpcao<T extends string>(
  opcoes: { value: T; label: string }[],
  valor?: T,
): string | undefined {
  if (!valor) return undefined
  return opcoes.find(o => o.value === valor)?.label ?? valor
}

/**
 * Campos preenchidos da Ficha de Evolução Diária – Curativos.
 *
 * Quase tudo na ficha é opcional, então os vazios são descartados: listar
 * "não informado" vinte vezes esconderia o que de fato foi registrado.
 */
function linhasCurativo(ec: EvolucaoCurativo): LinhaFicha[] {
  const medida = (n?: number) => (n == null ? undefined : `${n} cm`)

  const campos: [string, string | undefined][] = [
    ['Comprimento', medida(ec.comprimento)],
    ['Largura', medida(ec.largura)],
    ['Profundidade', medida(ec.profundidade)],
    [
      'Área aproximada',
      ec.areaAproximada == null ? undefined : `${ec.areaAproximada} cm²`,
    ],
    ['Tecido (T)', rotuloOpcao(OPCOES_TECIDO, ec.tecido)],
    [
      'Infecção/Inflamação (I)',
      rotuloOpcao(OPCOES_INFECCAO, ec.infeccaoInflamacao),
    ],
    ['Exsudato (M)', rotuloOpcao(OPCOES_EXSUDATO, ec.exsudato)],
    ['Bordas (E)', rotuloOpcao(OPCOES_BORDAS, ec.bordas)],
    ['Odor', ec.odorPresente ? 'Presente' : 'Ausente'],
    ['Dor', ec.dorEscala == null ? undefined : `${ec.dorEscala}/10`],
    ['Pele perilesional', ec.pelePerilesional],
    ['Limpeza/Irrigação', ec.limpezaIrrigacao],
    ['Desbridamento', rotuloOpcao(OPCOES_DESBRIDAMENTO, ec.desbridamento)],
    ['Observação do desbridamento', ec.desbridamentoObs],
    ['Cobertura primária', ec.coberturaPrimaria],
    ['Orientações ao paciente', ec.orientacoesPaciente],
    ['Evolução', rotuloOpcao(OPCOES_EVOLUCAO, ec.evolucao)],
    ['Observações', ec.observacoes],
    ['Manter conduta', ec.planoManterConduta],
    ['Alterar cobertura', ec.planoAlterarCobertura],
    ['Solicitar exames', ec.planoSolicitarExames],
    ['Encaminhamento', ec.planoEncaminhamento],
    ['Retorno previsto', ec.retornoPrevisto],
  ]

  return campos
    .filter((par): par is [string, string] => !!par[1]?.trim())
    .map(([rotulo, valor]) => ({ rotulo, valor }))
}

function HistoricoItem({
  item,
  isAtual,
  index,
  onAbrir,
}: {
  item: Agendamento
  isAtual: boolean
  index: number
  onAbrir: () => void
}) {
  const isRealizado = item.status === 'REALIZADO'
  const dotClasse = isAtual
    ? 'proc-hist-dot--atual'
    : isRealizado
      ? 'proc-hist-dot--realizado'
      : item.tipo === 'AVALIACAO'
        ? 'proc-hist-dot--avaliacao'
        : 'proc-hist-dot--tratamento'

  const conteudo = (
    <>
      <div className={`proc-hist-dot ${dotClasse}`}>
        {isRealizado && !isAtual ? <CheckCircle size={14} /> : index + 1}
      </div>
      <div className="proc-hist-info">
        <div className="proc-hist-esq">
          <span className="proc-hist-data">{fmt.dataCurta(item.inicioEm)}</span>
          <span className="proc-hist-tipo">
            {ROTULO_TIPO[item.tipo] ?? item.tipo}
            {item.tipo === 'TRATAMENTO' && !isAtual && ` #${index}`}
          </span>
        </div>
        {isAtual ? (
          <span className="proc-hist-atual-tag">Consulta atual</span>
        ) : (
          <StatusBadge status={item.status} />
        )}
      </div>
    </>
  )

  // A consulta atual não abre modal: ela já é a tela que está sendo exibida.
  if (isAtual) {
    return (
      <div className="proc-hist-item proc-hist-item--atual">{conteudo}</div>
    )
  }

  return (
    <button
      type="button"
      className="proc-hist-item proc-hist-item--clicavel"
      onClick={onAbrir}
      title={`Ver ${ROTULO_TIPO[item.tipo] ?? item.tipo} de ${fmt.dataCurta(item.inicioEm)}`}
    >
      {conteudo}
      <ChevronRight size={15} className="proc-hist-seta" />
    </button>
  )
}

function ModalConsultaAnterior({
  consulta,
  carregando,
  onFechar,
  onAbrirCompleta,
}: {
  consulta: Agendamento | null
  carregando: boolean
  onFechar: () => void
  onAbrirCompleta: () => void
}) {
  const linhas = consulta?.evolucaoCurativo
    ? linhasCurativo(consulta.evolucaoCurativo)
    : []

  return (
    <Modal
      titulo={
        consulta
          ? `${ROTULO_TIPO[consulta.tipo] ?? consulta.tipo} — ${fmt.data(consulta.inicioEm)}`
          : 'Consulta anterior'
      }
      tamanho="lg"
      onClose={onFechar}
      rodape={
        <>
          <button className="proc-modal-btn-secundario" onClick={onFechar}>
            Fechar
          </button>
          <button
            className="proc-modal-btn-primario"
            onClick={onAbrirCompleta}
            disabled={!consulta}
          >
            <ExternalLink size={15} />
            Abrir consulta completa
          </button>
        </>
      }
    >
      {carregando && (
        <div className="proc-estado">
          <div className="proc-spinner" />
          <p>Carregando consulta…</p>
        </div>
      )}

      {!carregando && !consulta && (
        <p className="proc-detalhe-vazio">
          Não foi possível carregar esta consulta.
        </p>
      )}

      {!carregando && consulta && (
        <div className="proc-detalhe">
          <div className="proc-detalhe-resumo">
            <div className="proc-detalhe-par">
              <span className="proc-detalhe-rotulo">Horário</span>
              <span className="proc-detalhe-valor">
                {fmt.hora(consulta.inicioEm)} – {fmt.hora(consulta.fimEm)}
              </span>
            </div>
            <div className="proc-detalhe-par">
              <span className="proc-detalhe-rotulo">Status</span>
              <StatusBadge status={consulta.status} />
            </div>
            {consulta.nomeProfissional && (
              <div className="proc-detalhe-par">
                <span className="proc-detalhe-rotulo">Profissional</span>
                <span className="proc-detalhe-valor">
                  {consulta.nomeProfissional}
                </span>
              </div>
            )}
            {nomeProcedimento(consulta) && (
              <div className="proc-detalhe-par">
                <span className="proc-detalhe-rotulo">Procedimento</span>
                <span className="proc-detalhe-valor">
                  {nomeProcedimento(consulta)}
                </span>
              </div>
            )}
            {consulta.localAtendimento && (
              <div className="proc-detalhe-par">
                <span className="proc-detalhe-rotulo">Local</span>
                <span className="proc-detalhe-valor">
                  {ROTULO_LOCAL_ATENDIMENTO[consulta.localAtendimento]}
                </span>
              </div>
            )}
            {consulta.concluidoEm && (
              <div className="proc-detalhe-par">
                <span className="proc-detalhe-rotulo">Concluída em</span>
                <span className="proc-detalhe-valor">
                  {fmt.data(consulta.concluidoEm)}
                </span>
              </div>
            )}
          </div>

          {/* A avaliação reaproveita a própria ficha em modo leitura: ela já
              conhece os 60+ rótulos, que não vale a pena duplicar aqui. */}
          {consulta.tipo === 'AVALIACAO' && consulta.evolucaoEnfermagem && (
            <FichaEnfermagem
              valor={enfermagemParaFormulario(
                consulta.evolucaoEnfermagem,
                consulta.inicioEm,
              )}
              aoAlterar={() => {}}
              desabilitado
              mostrarBloqueio={false}
            />
          )}

          {consulta.tipo === 'TRATAMENTO' && linhas.length > 0 && (
            <div className="proc-detalhe-ficha">
              <h3 className="proc-detalhe-titulo">
                Ficha de Evolução Diária – Curativos
              </h3>
              <dl className="proc-detalhe-lista">
                {linhas.map(({ rotulo, valor }) => (
                  <div key={rotulo} className="proc-detalhe-linha">
                    <dt>{rotulo}</dt>
                    <dd>{valor}</dd>
                  </div>
                ))}
              </dl>
            </div>
          )}

          {!consulta.evolucaoEnfermagem && !consulta.evolucaoCurativo && (
            <p className="proc-detalhe-vazio">
              Esta consulta não tem ficha clínica registrada.
            </p>
          )}
        </div>
      )}
    </Modal>
  )
}

// ── Página principal ─────────────────────────────────────────────

export default function ProcedimentoPage({
  params,
}: {
  params: Promise<{ id: string }>
}) {
  const { id } = use(params)
  const router = useRouter()
  const { temPerfil } = useAuth()
  const { exibirNotificacao } = useNotificacao()

  const [agendamento, setAgendamento] = useState<Agendamento | null>(null)
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState<string | null>(null)

  const [historico, setHistorico] = useState<Agendamento[]>([])
  const [carregandoHist, setCarregandoHist] = useState(false)

  // Consulta anterior aberta a partir da linha do tempo. `detalheAberto`
  // controla o modal separadamente de `detalhe` para que ele já apareça com o
  // spinner enquanto a busca por id acontece.
  const [detalheAberto, setDetalheAberto] = useState(false)
  const [detalhe, setDetalhe] = useState<Agendamento | null>(null)
  const [carregandoDetalhe, setCarregandoDetalhe] = useState(false)

  const [evolucao, setEvolucao] = useState<EvolucaoForm>(EVOLUCAO_INICIAL)
  // Fichas da Avaliação: anamnese (1:1 com o paciente) + evolução de enfermagem
  const [anamnese, setAnamnese] = useState<AnamneseForm>(ANAMNESE_INICIAL)
  const [anamneseExistente, setAnamneseExistente] = useState(false)
  const [enfermagem, setEnfermagem] =
    useState<EnfermagemForm>(ENFERMAGEM_INICIAL)
  const [iniciado, setIniciado] = useState(false)
  const [finalizando, setFinalizando] = useState(false)
  // Conta as tentativas de finalizar com pendências: a partir da primeira,
  // os campos faltantes ficam marcados; cada nova tentativa rola até o
  // primeiro deles de novo.
  const [tentativasFinalizar, setTentativasFinalizar] = useState(0)
  // Rolar até o pendente é um passo à parte: antes, os cards recolhidos que o
  // escondem precisam abrir — num elemento oculto, scrollIntoView não faz nada.
  const [rolagensAtePendente, setRolagensAtePendente] = useState(0)

  useEffect(() => {
    if (tentativasFinalizar === 0) return
    // A abertura dos cards e este setState saem no mesmo lote: no render
    // seguinte, quando o efeito abaixo roda, os cards já estão abertos.
    abrirCardsComPendencia()
    setRolagensAtePendente(n => n + 1)
  }, [tentativasFinalizar])

  useEffect(() => {
    if (rolagensAtePendente === 0) return
    const primeiro = document.querySelector('.proc-campo--erro')
    primeiro?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    primeiro
      ?.querySelector<HTMLElement>('input, select, textarea')
      ?.focus({ preventScroll: true })
  }, [rolagensAtePendente])
  const [modalAberto, setModalAberto] = useState(false)

  // Cadastro do paciente (RF04). Guarda o id numérico porque o agendamento só
  // traz o uuid, e `PATCH /api/usuarios/{id}/perfil` exige o id.
  const [pacienteId, setPacienteId] = useState<number | null>(null)
  const [cadastro, setCadastro] = useState<CadastroPacienteForm>(
    CADASTRO_PACIENTE_INICIAL,
  )
  const [carregandoCadastro, setCarregandoCadastro] = useState(true)
  const [salvandoCadastro, setSalvandoCadastro] = useState(false)

  const isAdmin = temPerfil('ROLE_ADMIN')
  const perfilLayout = isAdmin ? 'ROLE_ADMIN' : 'ROLE_PROFISSIONAL'

  useEffect(() => {
    // O modal do histórico navega para outra consulta pela mesma rota, trocando
    // só o `[id]`. O App Router reaproveita o componente nesse caso — ele não
    // remonta —, então o estado da consulta anterior sobreviveria à navegação:
    // a nova abriria já "iniciada" e com o modal aberto por cima.
    setCarregando(true)
    setErro(null)
    setIniciado(false)
    setModalAberto(false)
    setDetalheAberto(false)
    setDetalhe(null)
    setAnamnese(ANAMNESE_INICIAL)
    setAnamneseExistente(false)
    setHistorico([])

    agendamentoAPI
      .buscarPorId(Number(id))
      .then(data => {
        setAgendamento(data)
        setEvolucao(evolucaoFromAgendamento(data))
        setEnfermagem(
          enfermagemParaFormulario(data.evolucaoEnfermagem, data.inicioEm),
        )
      })
      .catch(() => setErro(MENSAGENS.erro.carregarAgendamento))
      .finally(() => setCarregando(false))
  }, [id])

  // A anamnese acompanha o paciente: carrega a existente para edição na avaliação.
  const ehAvaliacao = agendamento?.tipo === 'AVALIACAO'
  const pacienteUuid = agendamento?.pacienteUuid

  useEffect(() => {
    if (!ehAvaliacao || !pacienteUuid) return
    anamneseAPI
      .buscar(pacienteUuid)
      .then(dados => {
        setAnamnese(anamneseParaFormulario(dados))
        setAnamneseExistente(dados !== null)
      })
      .catch(() =>
        exibirNotificacao(MENSAGENS.erro.carregarAnamnese, 'error', 5000),
      )
  }, [ehAvaliacao, pacienteUuid, exibirNotificacao])

  // Cadastro do paciente: independe do tipo do agendamento — completar CPF,
  // nascimento e endereço faz sentido tanto na avaliação quanto no tratamento.
  useEffect(() => {
    if (!pacienteUuid) return
    setCarregandoCadastro(true)
    usuariosAPI
      .buscarUsuarioPorUuid(pacienteUuid)
      .then(usuario => {
        setPacienteId(usuario.id)
        setCadastro(cadastroPacienteParaFormulario(usuario))
      })
      .catch(err =>
        exibirNotificacao(
          mensagemErro(err, MENSAGENS.erro.carregarPerfil),
          'error',
          5000,
        ),
      )
      .finally(() => setCarregandoCadastro(false))
  }, [pacienteUuid, exibirNotificacao])

  useEffect(() => {
    if (!agendamento?.avaliacaoId || agendamento.tipo !== 'TRATAMENTO') return
    setCarregandoHist(true)
    agendamentoAPI
      .getTratamentosPorAvaliacao(agendamento.avaliacaoId)
      .then(dados =>
        setHistorico(
          [...dados].sort(
            (a, b) =>
              new Date(a.inicioEm).getTime() - new Date(b.inicioEm).getTime(),
          ),
        ),
      )
      .catch(() => {})
      .finally(() => setCarregandoHist(false))
  }, [agendamento])

  const abrirDetalhe = async (consultaId: number) => {
    setDetalheAberto(true)
    setDetalhe(null)
    setCarregandoDetalhe(true)
    try {
      setDetalhe(await agendamentoAPI.buscarPorId(consultaId))
    } catch (err) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.carregarAgendamento),
        'error',
        6000,
      )
    } finally {
      setCarregandoDetalhe(false)
    }
  }

  const fecharDetalhe = () => {
    setDetalheAberto(false)
    setDetalhe(null)
  }

  const setEv =
    (campo: keyof EvolucaoForm) =>
    (
      e: React.ChangeEvent<
        HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement
      >,
    ) =>
      setEvolucao(prev => ({ ...prev, [campo]: e.target.value }))

  const setBool = (campo: keyof EvolucaoForm) => (valor: boolean) =>
    setEvolucao(prev => ({ ...prev, [campo]: valor }))

  /**
   * Máscara aplicada na digitação, por campo. O backend guarda só dígitos —
   * a conversão de volta acontece em `cadastroPacienteParaApi`.
   */
  const MASCARAS: Partial<
    Record<keyof CadastroPacienteForm, (v: string) => string>
  > = {
    cpf: mascaraCPF,
    telefone: mascaraTelefone,
    cep: mascaraCEP,
    uf: v =>
      v
        .replace(/[^A-Za-z]/g, '')
        .slice(0, 2)
        .toUpperCase(),
  }

  const setCad = (campo: keyof CadastroPacienteForm) => (e: MudancaCampo) => {
    const mascara = MASCARAS[campo]
    const valor = mascara ? mascara(e.target.value) : e.target.value
    setCadastro(prev => ({ ...prev, [campo]: valor }))
  }

  const salvarCadastro = async () => {
    if (!pacienteId) return
    if (!cadastro.nomeCompleto.trim()) {
      exibirNotificacao(MENSAGENS.validacao.nomeObrigatorio, 'error', 5000)
      return
    }
    try {
      setSalvandoCadastro(true)
      const atualizado = await usuariosAPI.atualizarPerfil(
        pacienteId,
        cadastroPacienteParaApi(cadastro),
      )
      // Recarrega do retorno: o backend normaliza CPF/CEP e pode ter recusado
      // algum valor, então a tela passa a refletir o que ficou gravado.
      setCadastro(cadastroPacienteParaFormulario(atualizado))
      exibirNotificacao(MENSAGENS.sucesso.cadastroPacienteSalvo, 'success')
    } catch (err) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.salvarCadastroPaciente),
        'error',
        8000,
      )
    } finally {
      setSalvandoCadastro(false)
    }
  }

  const alterarAnamnese = (mudanca: Partial<AnamneseForm>) =>
    setAnamnese(prev => ({ ...prev, ...mudanca }))

  const alterarEnfermagem = (mudanca: Partial<EnfermagemForm>) =>
    setEnfermagem(prev => ({ ...prev, ...mudanca }))

  const finalizarConsulta = async () => {
    if (!agendamento) return

    // Toda a validação acontece antes de qualquer chamada: o fluxo grava a
    // ficha e só depois conclui o agendamento, então falhar no meio deixaria
    // a consulta pela metade.

    // 1. Campos obrigatórios da(s) ficha(s) do tipo. Ver validacao.ts para a
    //    regra de quem é obrigatório e quem é isento.
    const pendentes =
      agendamento.tipo === 'AVALIACAO'
        ? [...validarAnamnese(anamnese), ...validarEnfermagem(enfermagem)]
        : validarCurativo(evolucao)

    if (pendentes.length > 0) {
      exibirNotificacao(mensagemCamposObrigatorios(pendentes), 'error', 10000)
      setTentativasFinalizar(n => n + 1)
      return
    }

    // 2. Faixas e formatos, que o backend recusaria com 422 ou 500.
    if (agendamento.tipo === 'TRATAMENTO') {
      const invalido = validarEvolucao(evolucao)
      if (invalido) {
        exibirNotificacao(invalido, 'error', 5000)
        return
      }
    }

    setFinalizando(true)
    try {
      // Cada tipo grava a ficha do seu modelo — o backend recusa a ficha
      // que não corresponde ao tipo do agendamento.
      if (agendamento.tipo === 'AVALIACAO') {
        const dadosAnamnese = anamneseParaApi(anamnese)
        if (anamneseExistente) {
          await anamneseAPI.atualizar(agendamento.pacienteUuid, dadosAnamnese)
        } else {
          await anamneseAPI.registrar(agendamento.pacienteUuid, dadosAnamnese)
          setAnamneseExistente(true)
        }
        await agendamentoAPI.registrarEvolucaoEnfermagem(
          agendamento.id,
          enfermagemParaApi(enfermagem),
        )
      } else if (agendamento.tipo === 'TRATAMENTO') {
        await agendamentoAPI.registrarEvolucaoCurativo(
          agendamento.id,
          evolucaoParaApi(evolucao),
        )
      }
      await agendamentoAPI.concluirAgendamento(agendamento.id)
      setAgendamento(prev => (prev ? { ...prev, status: 'REALIZADO' } : prev))
      setIniciado(false)
      setModalAberto(true)
    } catch (erro) {
      // O backend recusa a ficha campo a campo (422 + `detalhes`). Descartar o
      // erro aqui deixava o usuário sem saber o que corrigir.
      exibirNotificacao(
        mensagemErro(erro, MENSAGENS.erro.finalizarConsulta),
        'error',
        8000,
      )
    } finally {
      setFinalizando(false)
    }
  }

  const jaRealizado = agendamento?.status === 'REALIZADO'
  const ehTratamento = agendamento?.tipo === 'TRATAMENTO'
  const podeEditar = iniciado && !jaRealizado

  // Asterisco nos obrigatórios sempre; pendências só após tentar finalizar.
  // Recalculado a cada render, então o erro some assim que o campo é
  // preenchido.
  const mostrarPendentes = tentativasFinalizar > 0
  const validacaoCurativo = estadoValidacao(
    regrasCurativo(evolucao),
    mostrarPendentes,
  )
  const validacaoAnamnese = estadoValidacao(
    regrasAnamnese(anamnese),
    mostrarPendentes,
  )
  const validacaoEnfermagem = estadoValidacao(
    regrasEnfermagem(enfermagem),
    mostrarPendentes,
  )

  // Área aproximada (C×L) — somente leitura, recalculada a cada digitação
  const areaAproximadaTexto = numParaTexto(
    calcularArea(num(evolucao.comprimento), num(evolucao.largura)),
  )

  const agendarProximo = () => {
    if (!agendamento) return
    const avaliacaoId =
      agendamento.tipo === 'AVALIACAO'
        ? agendamento.id
        : agendamento.avaliacaoId
    const params = new URLSearchParams({
      novoTratamento: '1',
      tipo: 'TRATAMENTO',
    })
    params.set('pacienteUuid', agendamento.pacienteUuid)
    params.set('profissionalUuid', agendamento.profissionalUuid)
    if (avaliacaoId) params.set('avaliacaoId', String(avaliacaoId))
    if (agendamento.procedimentoId)
      params.set('procedimentoId', String(agendamento.procedimentoId))
    if (agendamento.tipoProcedimento)
      params.set('tipoProcedimento', agendamento.tipoProcedimento)
    if (agendamento.localAtendimento)
      params.set('localAtendimento', agendamento.localAtendimento)
    if (agendamento.pacienteAcamado != null)
      params.set('pacienteAcamado', String(agendamento.pacienteAcamado))
    router.push(`/agenda?${params.toString()}`)
  }

  return (
    <Layout perfil={perfilLayout}>
      <RotaProtegida perfisNecessarios={['ROLE_PROFISSIONAL', 'ROLE_ADMIN']}>
        <div className="proc-page">
          {/* Barra superior */}
          <div className="proc-topbar">
            <button className="proc-back-btn" onClick={() => router.back()}>
              <ArrowLeft size={18} />
              Voltar
            </button>
            {agendamento && (
              // Sem badge de tipo: ela já aparece no hero e na linha "Tipo"
              // do card de informações, logo abaixo.
              <div className="proc-topbar-info">
                <span className="proc-topbar-nome">
                  {agendamento.nomePaciente}
                </span>
              </div>
            )}
            {agendamento && (
              <div className="proc-topbar-actions">
                <StatusBadge status={agendamento.status} />
              </div>
            )}
          </div>

          {carregando && (
            <div className="proc-estado">
              <div className="proc-spinner" />
              <p>Carregando consulta…</p>
            </div>
          )}

          {erro && (
            <div className="proc-estado">
              <p style={{ color: 'var(--color-error)' }}>{erro}</p>
              <button
                className="proc-btn-finalizar"
                onClick={() => router.back()}
              >
                Voltar para a agenda
              </button>
            </div>
          )}

          {agendamento && !carregando && (
            <>
              {/* Hero */}
              <div className="proc-hero">
                <div className="proc-hero-inner">
                  <div className="proc-hero-tipo">
                    {agendamento.tipo === 'AVALIACAO' ? (
                      <Activity size={14} />
                    ) : (
                      <Pill size={14} />
                    )}
                    {ROTULO_TIPO[agendamento.tipo]}
                    {/* Procedimento e local saíram daqui para o card de
                        informações — no hero repetiam visualmente o tipo. */}
                    {agendamento.pacienteAcamado && (
                      <span className="proc-hero-procedimento proc-hero-acamado">
                        Acamado
                      </span>
                    )}
                  </div>
                  <h1 className="proc-hero-nome">{agendamento.nomePaciente}</h1>
                  <div className="proc-hero-meta">
                    <span className="proc-hero-meta-item">
                      <Calendar size={14} />
                      <span style={{ textTransform: 'capitalize' }}>
                        {fmt.data(agendamento.inicioEm)}
                      </span>
                    </span>
                    <span className="proc-hero-meta-item">
                      <Clock size={14} />
                      {fmt.hora(agendamento.inicioEm)} –{' '}
                      {fmt.hora(agendamento.fimEm)}
                      <span className="proc-hero-duracao">
                        ({fmt.duracao(agendamento.inicioEm, agendamento.fimEm)})
                      </span>
                    </span>
                    {agendamento.nomeProfissional && (
                      <span className="proc-hero-meta-item">
                        <User size={14} />
                        {agendamento.nomeProfissional}
                      </span>
                    )}
                  </div>
                </div>
              </div>

              {/* Grade de conteúdo */}
              <div className="proc-content">
                {/* Informações */}
                <div className="proc-card proc-col-esq">
                  <div className="proc-card-header">
                    <FileText size={16} />
                    Informações da consulta
                  </div>
                  <div className="proc-info-lista">
                    <div className="proc-info-row">
                      <Calendar size={18} className="proc-info-icone" />
                      <div className="proc-info-texto">
                        <span className="proc-info-rotulo">Data</span>
                        <span
                          className="proc-info-valor"
                          style={{ textTransform: 'capitalize' }}
                        >
                          {fmt.data(agendamento.inicioEm)}
                        </span>
                      </div>
                    </div>
                    <div className="proc-info-row">
                      <Clock size={18} className="proc-info-icone" />
                      <div className="proc-info-texto">
                        <span className="proc-info-rotulo">Horário</span>
                        <span className="proc-info-valor">
                          {fmt.hora(agendamento.inicioEm)} –{' '}
                          {fmt.hora(agendamento.fimEm)}
                          <span className="proc-info-duracao">
                            (
                            {fmt.duracao(
                              agendamento.inicioEm,
                              agendamento.fimEm,
                            )}
                            )
                          </span>
                        </span>
                      </div>
                    </div>
                    {agendamento.nomeProfissional && (
                      <div className="proc-info-row">
                        <User size={18} className="proc-info-icone" />
                        <div className="proc-info-texto">
                          <span className="proc-info-rotulo">Profissional</span>
                          <span className="proc-info-valor">
                            {agendamento.nomeProfissional}
                          </span>
                        </div>
                      </div>
                    )}
                    <div className="proc-info-row">
                      <Tag size={18} className="proc-info-icone" />
                      <div className="proc-info-texto">
                        <span className="proc-info-rotulo">Tipo</span>
                        <TipoBadge tipo={agendamento.tipo} />
                      </div>
                    </div>
                    {nomeProcedimento(agendamento) && (
                      <div className="proc-info-row">
                        <Stethoscope size={18} className="proc-info-icone" />
                        <div className="proc-info-texto">
                          <span className="proc-info-rotulo">Procedimento</span>
                          <span className="proc-info-valor">
                            {nomeProcedimento(agendamento)}
                          </span>
                        </div>
                      </div>
                    )}
                    {agendamento.localAtendimento && (
                      <div className="proc-info-row">
                        <MapPin size={18} className="proc-info-icone" />
                        <div className="proc-info-texto">
                          <span className="proc-info-rotulo">Local</span>
                          <span className="proc-info-valor">
                            {
                              ROTULO_LOCAL_ATENDIMENTO[
                                agendamento.localAtendimento
                              ]
                            }
                          </span>
                        </div>
                      </div>
                    )}
                    <div className="proc-info-row">
                      <Circle size={18} className="proc-info-icone" />
                      <div className="proc-info-texto">
                        <span className="proc-info-rotulo">Status</span>
                        <StatusBadge status={agendamento.status} />
                      </div>
                    </div>
                    {agendamento.concluidoEm && (
                      <div className="proc-info-row">
                        <CheckCircle size={18} className="proc-info-icone" />
                        <div className="proc-info-texto">
                          <span className="proc-info-rotulo">Concluído em</span>
                          <span className="proc-info-valor">
                            {fmt.data(agendamento.concluidoEm)}
                          </span>
                        </div>
                      </div>
                    )}
                  </div>
                </div>

                {/* Histórico */}
                <div className="proc-card proc-col-dir">
                  <div className="proc-card-header">
                    <History size={16} />
                    Histórico
                  </div>
                  {!ehTratamento ? (
                    <div
                      className="proc-hist-loading"
                      style={{ color: 'var(--color-text-muted)' }}
                    >
                      Disponível apenas para consultas do tipo Tratamento.
                    </div>
                  ) : carregandoHist ? (
                    <div className="proc-hist-loading">
                      <div className="proc-hist-spinner" />
                      Carregando histórico…
                    </div>
                  ) : historico.length === 0 ? (
                    <div
                      className="proc-hist-loading"
                      style={{ color: 'var(--color-text-muted)' }}
                    >
                      Nenhum registro anterior encontrado.
                    </div>
                  ) : (
                    <div className="proc-historico-lista">
                      {historico.map((item, idx) => (
                        <HistoricoItem
                          key={item.id}
                          item={item}
                          isAtual={item.id === agendamento.id}
                          index={idx}
                          onAbrir={() => abrirDetalhe(item.id)}
                        />
                      ))}
                    </div>
                  )}
                </div>

                {/* Cadastro do paciente (RF04) — fora do bloqueio de "Iniciar"
                    e do jaRealizado: são dados cadastrais, não registro
                    clínico, e precisam poder ser corrigidos a qualquer
                    momento, inclusive depois da consulta concluída. */}
                <CadastroPaciente
                  form={cadastro}
                  onChange={setCad}
                  onSalvar={salvarCadastro}
                  salvando={salvandoCadastro}
                  carregando={carregandoCadastro}
                />

                {!jaRealizado && (
                  <p className="proc-aviso-obrigatorios proc-full">
                    Campos marcados com{' '}
                    <span className="proc-campo-obrigatorio">*</span> são
                    obrigatórios para finalizar a consulta.
                  </p>
                )}

                {ehTratamento ? (
                  <ValidacaoFicha estado={validacaoCurativo}>
                    {/* 1. Avaliação diária da ferida */}
                    <CardRecolhivel
                      icone={<Eye size={16} />}
                      titulo="1. Avaliação diária da ferida"
                      extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                    >
                      <div className="proc-form">
                        <p className="proc-legenda">
                          <strong>Legenda TIME</strong>
                          {' — '}
                          <strong>T</strong> (Tecido): G = Granulação · E =
                          Esfacelo · N = Necrose · EP = Epitelização
                          {' | '}
                          <strong>I</strong> (Infecção/Inflamação): 0 = Ausente
                          · 1 = Local · 2 = Sistêmica
                          {' | '}
                          <strong>M</strong> (Exsudato): 0 = Ausente · 1 =
                          Pequeno · 2 = Moderado · 3 = Intenso
                          {' | '}
                          <strong>E</strong> (Bordas): I = Íntegras · M =
                          Maceradas · D = Descoladas · EP = Epitelizando
                        </p>

                        <div className="proc-form-grid-3">
                          <Campo label="Comprimento (cm)" campo="comprimento">
                            <input
                              className="proc-campo-input"
                              type="number"
                              min="0"
                              max={DIMENSAO_MAX}
                              step="0.1"
                              value={evolucao.comprimento}
                              onChange={setEv('comprimento')}
                              disabled={!podeEditar}
                              placeholder="0.0"
                            />
                          </Campo>
                          <Campo label="Largura (cm)" campo="largura">
                            <input
                              className="proc-campo-input"
                              type="number"
                              min="0"
                              max={DIMENSAO_MAX}
                              step="0.1"
                              value={evolucao.largura}
                              onChange={setEv('largura')}
                              disabled={!podeEditar}
                              placeholder="0.0"
                            />
                          </Campo>
                          <Campo label="Profundidade (cm)" campo="profundidade">
                            <input
                              className="proc-campo-input"
                              type="number"
                              min="0"
                              max={DIMENSAO_MAX}
                              step="0.1"
                              value={evolucao.profundidade}
                              onChange={setEv('profundidade')}
                              disabled={!podeEditar}
                              placeholder="0.0"
                            />
                          </Campo>
                        </div>

                        <div className="proc-form-grid">
                          <Campo label="Área aproximada (C×L) em cm²">
                            <input
                              className="proc-campo-input"
                              value={areaAproximadaTexto}
                              readOnly
                              disabled
                              placeholder="Calculada automaticamente"
                            />
                          </Campo>
                          <CampoEscala
                            label="Dor (0–10)"
                            campo="dorEscala"
                            valor={evolucao.dorEscala}
                            onChange={setEv('dorEscala')}
                            onLimpar={() =>
                              setEvolucao(prev => ({ ...prev, dorEscala: '' }))
                            }
                            disabled={!podeEditar}
                          />
                        </div>

                        <div className="proc-form-grid">
                          <CampoSelect<TecidoLeito>
                            label="Tecido (T — TIME)"
                            opcoes={OPCOES_TECIDO}
                            campo="tecido"
                            valor={evolucao.tecido}
                            onChange={setEv('tecido')}
                            disabled={!podeEditar}
                          />
                          <CampoSelect<InfeccaoInflamacaoCurativo>
                            label="Infecção/Inflamação (I — TIME)"
                            opcoes={OPCOES_INFECCAO}
                            campo="infeccaoInflamacao"
                            valor={evolucao.infeccaoInflamacao}
                            onChange={setEv('infeccaoInflamacao')}
                            disabled={!podeEditar}
                          />
                          <CampoSelect<ExsudatoTime>
                            label="Exsudato (M — TIME)"
                            opcoes={OPCOES_EXSUDATO}
                            campo="exsudato"
                            valor={evolucao.exsudato}
                            onChange={setEv('exsudato')}
                            disabled={!podeEditar}
                          />
                          <CampoSelect<BordasFerida>
                            label="Bordas (E — TIME)"
                            opcoes={OPCOES_BORDAS}
                            campo="bordas"
                            valor={evolucao.bordas}
                            onChange={setEv('bordas')}
                            disabled={!podeEditar}
                          />
                        </div>

                        <div className="proc-check-grid">
                          <CheckItem
                            label="Odor presente"
                            checked={evolucao.odorPresente}
                            onChange={setBool('odorPresente')}
                            disabled={!podeEditar}
                          />
                        </div>

                        <Campo
                          label="Pele perilesional"
                          campo="pelePerilesional"
                        >
                          <input
                            className="proc-campo-input"
                            value={evolucao.pelePerilesional}
                            onChange={setEv('pelePerilesional')}
                            disabled={!podeEditar}
                            placeholder="Ex: íntegra, macerada, hiperemiada…"
                            maxLength={LIMITE_TEXTO_LONGO}
                          />
                        </Campo>
                      </div>
                    </CardRecolhivel>

                    {/* 2. Intervenções realizadas */}
                    <CardRecolhivel
                      icone={<Scissors size={16} />}
                      titulo="2. Intervenções realizadas"
                      extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                    >
                      <div className="proc-form">
                        <LinhaObservacao
                          rotulo="Limpeza/Irrigação"
                          campo="limpezaIrrigacao"
                          valor={evolucao.limpezaIrrigacao}
                          onChange={setEv('limpezaIrrigacao')}
                          disabled={!podeEditar}
                          placeholder="Ex: SF 0,9% morno em jato"
                          maxLength={LIMITE_TEXTO_LONGO}
                        />
                        <div className="proc-form-grid">
                          <CampoSelect<TipoDesbridamento>
                            label="Desbridamento"
                            opcoes={OPCOES_DESBRIDAMENTO}
                            campo="desbridamento"
                            valor={evolucao.desbridamento}
                            onChange={setEv('desbridamento')}
                            disabled={!podeEditar}
                          />
                          <LinhaObservacao
                            rotulo="Observação do desbridamento"
                            valor={evolucao.desbridamentoObs}
                            onChange={setEv('desbridamentoObs')}
                            disabled={!podeEditar}
                            placeholder="Detalhe do procedimento realizado"
                            maxLength={LIMITE_TEXTO_LONGO}
                          />
                        </div>
                        <LinhaObservacao
                          rotulo="Cobertura primária"
                          campo="coberturaPrimaria"
                          valor={evolucao.coberturaPrimaria}
                          onChange={setEv('coberturaPrimaria')}
                          disabled={!podeEditar}
                          placeholder="Qual cobertura foi aplicada?"
                          maxLength={LIMITE_TEXTO_CURTO}
                        />
                        <LinhaObservacao
                          rotulo="Orientações ao paciente"
                          campo="orientacoesPaciente"
                          valor={evolucao.orientacoesPaciente}
                          onChange={setEv('orientacoesPaciente')}
                          disabled={!podeEditar}
                          placeholder="Orientações fornecidas ao paciente/cuidador"
                          maxLength={LIMITE_TEXTO_LONGO}
                        />
                      </div>
                    </CardRecolhivel>

                    {/* 3. Avaliação da evolução */}
                    <CardRecolhivel
                      icone={<BookOpen size={16} />}
                      titulo="3. Avaliação da evolução"
                      extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                    >
                      <div className="proc-form">
                        <CampoSelect<AvaliacaoEvolucao>
                          label="Evolução"
                          opcoes={OPCOES_EVOLUCAO}
                          campo="evolucao"
                          valor={evolucao.evolucao}
                          onChange={setEv('evolucao')}
                          disabled={!podeEditar}
                        />
                        <Campo label="Observações">
                          <textarea
                            className="proc-campo-textarea"
                            value={evolucao.observacoes}
                            onChange={setEv('observacoes')}
                            disabled={!podeEditar}
                            placeholder="Observações sobre a evolução da ferida…"
                            rows={3}
                            maxLength={LIMITE_TEXTO_LONGO}
                          />
                        </Campo>
                      </div>
                    </CardRecolhivel>

                    {/* 4. Plano / ações futuras */}
                    <CardRecolhivel
                      icone={<MessageSquare size={16} />}
                      titulo="4. Plano / ações futuras"
                      extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                    >
                      <div className="proc-form">
                        <p className="proc-legenda">
                          Preencher a observação equivale a marcar a ação.
                        </p>
                        <LinhaObservacao
                          rotulo="Manter conduta"
                          valor={evolucao.planoManterConduta}
                          onChange={setEv('planoManterConduta')}
                          disabled={!podeEditar}
                          maxLength={LIMITE_TEXTO_CURTO}
                        />
                        <LinhaObservacao
                          rotulo="Alterar cobertura"
                          valor={evolucao.planoAlterarCobertura}
                          onChange={setEv('planoAlterarCobertura')}
                          disabled={!podeEditar}
                          maxLength={LIMITE_TEXTO_CURTO}
                        />
                        <LinhaObservacao
                          rotulo="Solicitar exames"
                          valor={evolucao.planoSolicitarExames}
                          onChange={setEv('planoSolicitarExames')}
                          disabled={!podeEditar}
                          maxLength={LIMITE_TEXTO_CURTO}
                        />
                        <LinhaObservacao
                          rotulo="Encaminhamento"
                          valor={evolucao.planoEncaminhamento}
                          onChange={setEv('planoEncaminhamento')}
                          disabled={!podeEditar}
                          maxLength={LIMITE_TEXTO_CURTO}
                        />
                        <LinhaObservacao
                          rotulo="Retorno previsto"
                          valor={evolucao.retornoPrevisto}
                          onChange={setEv('retornoPrevisto')}
                          disabled={!podeEditar}
                          placeholder="Ex: retorno em 7 dias"
                          maxLength={LIMITE_TEXTO_CURTO}
                        />
                      </div>
                    </CardRecolhivel>
                  </ValidacaoFicha>
                ) : (
                  /* Avaliação: Anamnese + Ficha de Evolução de Enfermagem */
                  <>
                    <ValidacaoFicha estado={validacaoAnamnese}>
                      <FichaAnamnese
                        valor={anamnese}
                        aoAlterar={alterarAnamnese}
                        desabilitado={!podeEditar}
                        mostrarBloqueio={!podeEditar && !jaRealizado}
                      />
                    </ValidacaoFicha>
                    <ValidacaoFicha estado={validacaoEnfermagem}>
                      <FichaEnfermagem
                        valor={enfermagem}
                        aoAlterar={alterarEnfermagem}
                        desabilitado={!podeEditar}
                        mostrarBloqueio={!podeEditar && !jaRealizado}
                      />
                    </ValidacaoFicha>
                  </>
                )}

                {/* Documentos do prontuário (RF15/RF16/RF17). Gravam na hora,
                    fora do "Finalizar consulta": cada painel fala direto com o
                    seu endpoint, por paciente e não por agendamento. Seguem o
                    bloqueio das fichas — só com a consulta iniciada — para que
                    o registro clínico continue amarrado ao atendimento. */}
                <CardRecolhivel
                  icone={<Paperclip size={16} />}
                  titulo="Anexos e exames"
                  extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                >
                  <PainelAnexos
                    pacienteUuid={agendamento.pacienteUuid}
                    desabilitado={!podeEditar}
                    variante="card"
                  />
                </CardRecolhivel>

                <CardRecolhivel
                  icone={<Pill size={16} />}
                  titulo="Prescrições"
                  extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                >
                  <PainelPrescricoes
                    pacienteUuid={agendamento.pacienteUuid}
                    desabilitado={!podeEditar}
                    variante="card"
                  />
                </CardRecolhivel>

                <CardRecolhivel
                  icone={<FileSignature size={16} />}
                  titulo="Atestados"
                  extra={!podeEditar && !jaRealizado && <BloqueadoTag />}
                >
                  <PainelAtestados
                    pacienteUuid={agendamento.pacienteUuid}
                    desabilitado={!podeEditar}
                    variante="card"
                  />
                </CardRecolhivel>
              </div>

              {/* Barra de ações */}
              <div className="proc-actions-bar">
                <div className="proc-actions-spacer" />

                {jaRealizado ? (
                  <>
                    <div className="proc-btn-realizado">
                      <CheckCircle size={16} />
                      Consulta realizada
                    </div>
                    <button
                      className="proc-btn-proximo"
                      onClick={agendarProximo}
                    >
                      <CalendarPlus size={16} />
                      Agendar próximo
                    </button>
                  </>
                ) : !iniciado ? (
                  <button
                    className="proc-btn-iniciar"
                    onClick={() => setIniciado(true)}
                  >
                    <Play size={16} />
                    Iniciar consulta
                  </button>
                ) : (
                  <button
                    className="proc-btn-finalizar"
                    onClick={finalizarConsulta}
                    disabled={finalizando}
                  >
                    <CheckCircle size={16} />
                    {finalizando ? 'Finalizando…' : 'Finalizar consulta'}
                  </button>
                )}
              </div>
            </>
          )}
        </div>

        {detalheAberto && (
          <ModalConsultaAnterior
            consulta={detalhe}
            carregando={carregandoDetalhe}
            onFechar={fecharDetalhe}
            onAbrirCompleta={() =>
              detalhe && router.push(`/agenda/procedimento/${detalhe.id}`)
            }
          />
        )}

        {modalAberto && (
          <Modal
            titulo="Consulta finalizada!"
            tamanho="sm"
            onClose={() => setModalAberto(false)}
            rodape={
              <>
                <button
                  className="proc-modal-btn-secundario"
                  onClick={() => setModalAberto(false)}
                >
                  Não, obrigado
                </button>
                <button
                  className="proc-modal-btn-primario"
                  onClick={agendarProximo}
                >
                  <CalendarPlus size={15} />
                  Agendar próximo tratamento
                </button>
              </>
            }
          >
            <p className="proc-modal-descricao">
              Deseja agendar o próximo tratamento para este paciente?
            </p>
          </Modal>
        )}
      </RotaProtegida>
    </Layout>
  )
}
