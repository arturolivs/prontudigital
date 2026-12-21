'use client'

import { FormEvent, useState } from 'react'
import Modal from '@/components/Modal'
import CampoValidado from '@/components/CampoValidado'
import SelectAutocomplete, { OpcaoSAC } from '@/components/SelectAutocomplete'
import { useNotificacao } from '@/contexts/ToastContext'
import { financeiroAPI } from '@/lib/financeiro.service'
import { hojeLocal } from '@/lib/financeiro-ui'
import { mascaraMoeda, moedaParaNumero, numeroParaMoeda } from '@/lib/mascaras'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import {
  CategoriaLancamento,
  FormaPagamento,
  LancamentoFinanceiro,
  LancamentoFinanceiroRequisicao,
  ROTULO_CATEGORIA,
  ROTULO_FORMA_PAGAMENTO,
  TipoLancamento,
  VINCULO_CLINICA,
} from '@/tipos/financeiro'
import { OpcaoProfissional } from './FiltrosFinanceiro'
import './Financeiro.css'

interface Props {
  /** Ausente para um lançamento novo. */
  lancamento?: LancamentoFinanceiro | null
  /** Profissionais ATIVOS que podem receber lançamento (RN05). */
  profissionais: OpcaoProfissional[]
  onFechar: () => void
  onSalvo: () => void
}

interface Formulario {
  tipo: TipoLancamento
  categoria: CategoriaLancamento | ''
  descricao: string
  valor: string
  dataLancamento: string
  formaPagamento: FormaPagamento | ''
  /** VINCULO_CLINICA ou o uuid do profissional. */
  vinculo: string
}

const formularioDe = (l?: LancamentoFinanceiro | null): Formulario =>
  l
    ? {
        tipo: l.tipo,
        categoria: l.categoria,
        descricao: l.descricao,
        valor: numeroParaMoeda(l.valor),
        dataLancamento: l.dataLancamento,
        formaPagamento: l.formaPagamento,
        vinculo: l.profissionalUuid ?? VINCULO_CLINICA,
      }
    : {
        tipo: 'ENTRADA',
        categoria: '',
        descricao: '',
        valor: '',
        dataLancamento: hojeLocal(),
        formaPagamento: '',
        vinculo: VINCULO_CLINICA,
      }

/** RF23/RF24 — criação e edição de lançamento pelo ADMIN. */
export default function ModalLancamento({
  lancamento,
  profissionais,
  onFechar,
  onSalvo,
}: Props) {
  const editando = Boolean(lancamento)
  const [form, setForm] = useState<Formulario>(() => formularioDe(lancamento))
  const [erroValor, setErroValor] = useState('')
  const [erroVinculo, setErroVinculo] = useState('')
  const [salvando, setSalvando] = useState(false)
  const { exibirNotificacao } = useNotificacao()

  const alterar = <K extends keyof Formulario>(campo: K, v: Formulario[K]) =>
    setForm(atual => ({ ...atual, [campo]: v }))

  // Ao editar um lançamento de quem já não está ativo, mantém essa pessoa
  // como opção: o backend aceita o vínculo que não mudou (RN05).
  const carregarVinculos = async (): Promise<OpcaoSAC[]> => {
    const opcoes: OpcaoSAC[] = [
      { value: VINCULO_CLINICA, label: 'Clínica (geral)' },
      ...profissionais.map(p => ({ value: p.uuid, label: p.nome })),
    ]
    const atual = lancamento?.profissionalUuid
    if (atual && !profissionais.some(p => p.uuid === atual)) {
      opcoes.push({
        value: atual,
        label: `${lancamento?.nomeProfissional ?? 'Profissional'} (inativo)`,
      })
    }
    return opcoes
  }

  const salvar = async (e: FormEvent) => {
    e.preventDefault()

    const valor = moedaParaNumero(form.valor)
    const semValor = valor <= 0
    const semVinculo = !form.vinculo
    setErroValor(semValor ? MENSAGENS.validacao.valorMonetarioPositivo : '')
    setErroVinculo(semVinculo ? MENSAGENS.validacao.campoObrigatorio : '')
    if (semValor || semVinculo || !form.categoria || !form.formaPagamento) {
      return
    }

    const dados: LancamentoFinanceiroRequisicao = {
      tipo: form.tipo,
      categoria: form.categoria,
      descricao: form.descricao.trim(),
      valor,
      dataLancamento: form.dataLancamento,
      formaPagamento: form.formaPagamento,
      profissionalUuid:
        form.vinculo === VINCULO_CLINICA ? undefined : form.vinculo,
    }

    setSalvando(true)
    try {
      if (lancamento) {
        await financeiroAPI.atualizar(lancamento.uuid, dados)
        exibirNotificacao(MENSAGENS.sucesso.lancamentoAtualizado, 'success')
      } else {
        await financeiroAPI.criar(dados)
        exibirNotificacao(MENSAGENS.sucesso.lancamentoCriado, 'success')
      }
      onSalvo()
    } catch (err) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.salvarLancamento),
        'error',
        6000,
      )
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Modal
      titulo={editando ? 'Editar lançamento' : 'Novo lançamento'}
      tamanho="md"
      onClose={onFechar}
      rodape={
        <>
          <button
            type="button"
            className="fin-btn-secundario"
            onClick={onFechar}
            disabled={salvando}
          >
            Cancelar
          </button>
          <button
            type="submit"
            form="fin-form-lancamento"
            className="fin-btn-primario"
            disabled={salvando}
          >
            {salvando ? 'Salvando…' : 'Salvar'}
          </button>
        </>
      }
    >
      <form id="fin-form-lancamento" className="fin-form" onSubmit={salvar}>
        <fieldset className="fin-form-tipo">
          <legend className="fin-form-rotulo">Tipo</legend>
          {(['ENTRADA', 'SAIDA'] as TipoLancamento[]).map(t => (
            <label
              key={t}
              className={`fin-tipo-opcao fin-tipo-opcao--${t}${form.tipo === t ? ' fin-tipo-opcao--ativa' : ''}`}
            >
              <input
                type="radio"
                name="tipo"
                value={t}
                checked={form.tipo === t}
                onChange={() => alterar('tipo', t)}
              />
              {t === 'ENTRADA' ? 'Entrada' : 'Saída'}
            </label>
          ))}
        </fieldset>

        <div className="fin-form-grupo">
          <label className="fin-form-rotulo" htmlFor="fin-descricao">
            Descrição
          </label>
          <CampoValidado>
            <input
              id="fin-descricao"
              className="fin-form-input"
              required
              maxLength={255}
              value={form.descricao}
              onChange={e => alterar('descricao', e.target.value)}
              placeholder="Ex.: Curativo – paciente X, Aluguel dezembro"
            />
          </CampoValidado>
        </div>

        <div className="fin-form-linha">
          <div className="fin-form-grupo">
            <label className="fin-form-rotulo" htmlFor="fin-valor">
              Valor (R$)
            </label>
            <CampoValidado erro={erroValor}>
              <input
                id="fin-valor"
                className="fin-form-input fin-form-input--valor"
                inputMode="numeric"
                required
                value={form.valor}
                onChange={e => {
                  alterar('valor', mascaraMoeda(e.target.value))
                  setErroValor('')
                }}
                placeholder="0,00"
              />
            </CampoValidado>
          </div>

          <div className="fin-form-grupo">
            <label className="fin-form-rotulo" htmlFor="fin-data">
              Data
            </label>
            <CampoValidado>
              <input
                id="fin-data"
                type="date"
                className="fin-form-input"
                required
                value={form.dataLancamento}
                onChange={e => alterar('dataLancamento', e.target.value)}
              />
            </CampoValidado>
          </div>
        </div>

        <div className="fin-form-linha">
          <div className="fin-form-grupo">
            <label className="fin-form-rotulo" htmlFor="fin-forma-pagamento">
              Forma de pagamento
            </label>
            <CampoValidado>
              <select
                id="fin-forma-pagamento"
                className="fin-form-input"
                required
                value={form.formaPagamento}
                onChange={e =>
                  alterar('formaPagamento', e.target.value as FormaPagamento)
                }
              >
                <option value="">Selecione…</option>
                {(Object.keys(ROTULO_FORMA_PAGAMENTO) as FormaPagamento[]).map(
                  f => (
                    <option key={f} value={f}>
                      {ROTULO_FORMA_PAGAMENTO[f]}
                    </option>
                  ),
                )}
              </select>
            </CampoValidado>
          </div>

          <div className="fin-form-grupo">
            <label className="fin-form-rotulo" htmlFor="fin-categoria-lanc">
              Categoria
            </label>
            <CampoValidado>
              <select
                id="fin-categoria-lanc"
                className="fin-form-input"
                required
                value={form.categoria}
                onChange={e =>
                  alterar('categoria', e.target.value as CategoriaLancamento)
                }
              >
                <option value="">Selecione…</option>
                {(Object.keys(ROTULO_CATEGORIA) as CategoriaLancamento[]).map(
                  c => (
                    <option key={c} value={c}>
                      {ROTULO_CATEGORIA[c]}
                    </option>
                  ),
                )}
              </select>
            </CampoValidado>
          </div>
        </div>

        <div className="fin-form-grupo">
          <label className="fin-form-rotulo" htmlFor="fin-vinculo-lanc">
            Vínculo
          </label>
          <CampoValidado erro={erroVinculo}>
            <SelectAutocomplete
              id="fin-vinculo-lanc"
              value={form.vinculo}
              onChange={v => {
                alterar('vinculo', v)
                setErroVinculo('')
              }}
              carregarOpcoes={carregarVinculos}
              placeholder="Clínica (geral) ou um profissional"
            />
          </CampoValidado>
          <span className="fin-form-ajuda">
            Use “Clínica (geral)” para o que não pertence a um profissional:
            aluguel, impostos, contas.
          </span>
        </div>
      </form>
    </Modal>
  )
}
