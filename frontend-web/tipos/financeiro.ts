import { PageResponse } from './paginacao'

export type TipoLancamento = 'ENTRADA' | 'SAIDA'

export type CategoriaLancamento =
  | 'ALUGUEL'
  | 'IMPOSTOS'
  | 'MATERIAL'
  | 'ATENDIMENTO'
  | 'OUTROS'

export type FormaPagamento =
  | 'DINHEIRO'
  | 'PIX'
  | 'CARTAO_CREDITO'
  | 'CARTAO_DEBITO'

export const ROTULO_TIPO_LANCAMENTO: Record<TipoLancamento, string> = {
  ENTRADA: 'Entrada',
  SAIDA: 'Saída',
}

export const ROTULO_CATEGORIA: Record<CategoriaLancamento, string> = {
  ALUGUEL: 'Aluguel',
  IMPOSTOS: 'Impostos',
  MATERIAL: 'Material',
  ATENDIMENTO: 'Atendimento',
  OUTROS: 'Outros',
}

export const ROTULO_FORMA_PAGAMENTO: Record<FormaPagamento, string> = {
  DINHEIRO: 'Dinheiro',
  PIX: 'PIX',
  CARTAO_CREDITO: 'Cartão de crédito',
  CARTAO_DEBITO: 'Cartão de débito',
}

/** Vínculo do filtro do ADMIN: todos, só a clínica, ou o uuid de um profissional. */
export const VINCULO_TODOS = 'TODOS'
export const VINCULO_CLINICA = 'CLINICA'

export interface LancamentoFinanceiro {
  uuid: string
  tipo: TipoLancamento
  categoria: CategoriaLancamento
  descricao: string
  /** Sempre positivo; o tipo define o sinal (RN06). */
  valor: number
  /** yyyy-MM-dd, data local da clínica. */
  dataLancamento: string
  formaPagamento: FormaPagamento
  /** Ausente quando o lançamento é da Clínica (geral). */
  profissionalUuid?: string | null
  nomeProfissional?: string | null
  criadoPor: string
  nomeCriadoPor?: string | null
  criadoEm: string
  atualizadoPor?: string | null
  nomeAtualizadoPor?: string | null
  atualizadoEm?: string | null
}

export interface LancamentoFinanceiroRequisicao {
  tipo: TipoLancamento
  categoria: CategoriaLancamento
  descricao: string
  valor: number
  dataLancamento: string
  formaPagamento: FormaPagamento
  /** Omitir para Clínica (geral). */
  profissionalUuid?: string
}

export interface TotaisFinanceiros {
  entradas: number
  saidas: number
  saldo: number
}

/** Página de lançamentos; `totais` cobre o filtro inteiro, não só a página. */
export interface ListagemFinanceira extends PageResponse<LancamentoFinanceiro> {
  totais: TotaisFinanceiros
}

export interface FiltrosFinanceiro {
  inicio: string
  fim: string
  tipo?: TipoLancamento
  categoria?: CategoriaLancamento
  formaPagamento?: FormaPagamento
  /** Só no filtro do ADMIN. */
  vinculo?: string
}

export interface ResumoFinanceiro {
  inicio: string
  fim: string
  consolidado: TotaisFinanceiros
  porFormaPagamento: {
    formaPagamento: FormaPagamento
    totais: TotaisFinanceiros
  }[]
  /** Primeiro a Clínica (geral), sempre presente; depois os profissionais. */
  porVinculo: {
    profissionalUuid?: string | null
    nome: string
    clinica: boolean
    totais: TotaisFinanceiros
  }[]
}
