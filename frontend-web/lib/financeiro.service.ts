import axios from 'axios'
import { setupRefreshInterceptor } from './auth.service'
import {
  FiltrosFinanceiro,
  LancamentoFinanceiro,
  LancamentoFinanceiroRequisicao,
  ListagemFinanceira,
  ResumoFinanceiro,
} from '../tipos/financeiro'

const BASE_URL = `${(
  process.env.NEXT_PUBLIC_API_URL || 'http://localhost:9090'
).replace(/\/+$/, '')}/api/financeiro`

const api = axios.create({ baseURL: BASE_URL })

setupRefreshInterceptor(api)

/** Filtros vazios não vão na URL: o backend entende ausência como "todos". */
const parametros = (filtros: FiltrosFinanceiro) => ({
  inicio: filtros.inicio,
  fim: filtros.fim,
  tipo: filtros.tipo || undefined,
  categoria: filtros.categoria || undefined,
  formaPagamento: filtros.formaPagamento || undefined,
  vinculo: filtros.vinculo || undefined,
})

export const financeiroAPI = {
  /** RF25 — ADMIN: qualquer recorte, com totais do filtro inteiro. */
  listar: async (
    filtros: FiltrosFinanceiro,
    pagina = 0,
    tamanho = 20,
  ): Promise<ListagemFinanceira> => {
    const response = await api.get<ListagemFinanceira>('/lancamentos', {
      params: { ...parametros(filtros), page: pagina, size: tamanho },
    })
    return response.data
  },

  /** RF26 — ADMIN: consolidado, por forma de pagamento e por vínculo. */
  resumo: async (filtros: FiltrosFinanceiro): Promise<ResumoFinanceiro> => {
    const response = await api.get<ResumoFinanceiro>('/resumo', {
      params: parametros(filtros),
    })
    return response.data
  },

  /**
   * RF27 — PROFISSIONAL: só os próprios lançamentos. O vínculo não é
   * enviado: o backend o fixa no usuário do token (RN08).
   */
  listarMeus: async (
    filtros: Omit<FiltrosFinanceiro, 'vinculo'>,
    pagina = 0,
    tamanho = 20,
  ): Promise<ListagemFinanceira> => {
    const response = await api.get<ListagemFinanceira>('/meus-lancamentos', {
      params: {
        ...parametros({ ...filtros, vinculo: undefined }),
        page: pagina,
        size: tamanho,
      },
    })
    return response.data
  },

  criar: async (
    dados: LancamentoFinanceiroRequisicao,
  ): Promise<LancamentoFinanceiro> => {
    const response = await api.post<LancamentoFinanceiro>('/lancamentos', dados)
    return response.data
  },

  atualizar: async (
    uuid: string,
    dados: LancamentoFinanceiroRequisicao,
  ): Promise<LancamentoFinanceiro> => {
    const response = await api.put<LancamentoFinanceiro>(
      `/lancamentos/${uuid}`,
      dados,
    )
    return response.data
  },

  /** Exclusão lógica (RN10): some das listas e dos totais. */
  excluir: async (uuid: string): Promise<void> => {
    await api.delete(`/lancamentos/${uuid}`)
  },
}
