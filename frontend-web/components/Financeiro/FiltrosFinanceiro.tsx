'use client'

import { FormEvent } from 'react'
import {
  CategoriaLancamento,
  FiltrosFinanceiro as Filtros,
  FormaPagamento,
  ROTULO_CATEGORIA,
  ROTULO_FORMA_PAGAMENTO,
  ROTULO_TIPO_LANCAMENTO,
  TipoLancamento,
  VINCULO_CLINICA,
  VINCULO_TODOS,
} from '@/tipos/financeiro'
import './Financeiro.css'

export interface OpcaoProfissional {
  uuid: string
  nome: string
}

interface Props {
  valor: Filtros
  onChange: (filtros: Filtros) => void
  onAplicar: () => void
  carregando?: boolean
  /**
   * Quando informado, exibe o filtro de vínculo (só o ADMIN). O profissional
   * não escolhe vínculo: o backend o fixa nele (RN08).
   */
  profissionais?: OpcaoProfissional[]
}

/** Barra de filtros do financeiro: período, tipo, categoria, forma e vínculo. */
export default function FiltrosFinanceiro({
  valor,
  onChange,
  onAplicar,
  carregando = false,
  profissionais,
}: Props) {
  const alterar = <K extends keyof Filtros>(campo: K, v: Filtros[K]) =>
    onChange({ ...valor, [campo]: v })

  const aplicar = (e: FormEvent) => {
    e.preventDefault()
    onAplicar()
  }

  return (
    <form className="fin-filtros" onSubmit={aplicar}>
      <div className="fin-filtro">
        <label htmlFor="fin-inicio">De</label>
        <input
          id="fin-inicio"
          type="date"
          required
          value={valor.inicio}
          onChange={e => alterar('inicio', e.target.value)}
        />
      </div>
      <div className="fin-filtro">
        <label htmlFor="fin-fim">Até</label>
        <input
          id="fin-fim"
          type="date"
          required
          value={valor.fim}
          onChange={e => alterar('fim', e.target.value)}
        />
      </div>

      <div className="fin-filtro">
        <label htmlFor="fin-tipo">Tipo</label>
        <select
          id="fin-tipo"
          value={valor.tipo ?? ''}
          onChange={e =>
            alterar('tipo', (e.target.value || undefined) as TipoLancamento)
          }
        >
          <option value="">Todos</option>
          {(Object.keys(ROTULO_TIPO_LANCAMENTO) as TipoLancamento[]).map(t => (
            <option key={t} value={t}>
              {ROTULO_TIPO_LANCAMENTO[t]}
            </option>
          ))}
        </select>
      </div>

      <div className="fin-filtro">
        <label htmlFor="fin-categoria">Categoria</label>
        <select
          id="fin-categoria"
          value={valor.categoria ?? ''}
          onChange={e =>
            alterar(
              'categoria',
              (e.target.value || undefined) as CategoriaLancamento,
            )
          }
        >
          <option value="">Todas</option>
          {(Object.keys(ROTULO_CATEGORIA) as CategoriaLancamento[]).map(c => (
            <option key={c} value={c}>
              {ROTULO_CATEGORIA[c]}
            </option>
          ))}
        </select>
      </div>

      <div className="fin-filtro">
        <label htmlFor="fin-forma">Forma de pagamento</label>
        <select
          id="fin-forma"
          value={valor.formaPagamento ?? ''}
          onChange={e =>
            alterar(
              'formaPagamento',
              (e.target.value || undefined) as FormaPagamento,
            )
          }
        >
          <option value="">Todas</option>
          {(Object.keys(ROTULO_FORMA_PAGAMENTO) as FormaPagamento[]).map(f => (
            <option key={f} value={f}>
              {ROTULO_FORMA_PAGAMENTO[f]}
            </option>
          ))}
        </select>
      </div>

      {profissionais && (
        <div className="fin-filtro">
          <label htmlFor="fin-vinculo">Vínculo</label>
          <select
            id="fin-vinculo"
            value={valor.vinculo ?? VINCULO_TODOS}
            onChange={e => alterar('vinculo', e.target.value)}
          >
            <option value={VINCULO_TODOS}>Todos</option>
            <option value={VINCULO_CLINICA}>Clínica (geral)</option>
            {profissionais.map(p => (
              <option key={p.uuid} value={p.uuid}>
                {p.nome}
              </option>
            ))}
          </select>
        </div>
      )}

      <button type="submit" className="fin-btn-primario" disabled={carregando}>
        {carregando ? 'Filtrando…' : 'Filtrar'}
      </button>
    </form>
  )
}
