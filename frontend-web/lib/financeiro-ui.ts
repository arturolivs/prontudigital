/**
 * Datas do módulo financeiro. `dataLancamento` é um DATE sem fuso: tudo aqui
 * usa a data LOCAL do navegador e nunca passa por `toISOString()`, que
 * converte para UTC e, à noite no Brasil, já devolve o dia seguinte.
 */

const doisDigitos = (n: number) => String(n).padStart(2, '0')

const paraISO = (d: Date) =>
  `${d.getFullYear()}-${doisDigitos(d.getMonth() + 1)}-${doisDigitos(d.getDate())}`

export const hojeLocal = (): string => paraISO(new Date())

export const primeiroDiaDoMesLocal = (): string => {
  const hoje = new Date()
  return paraISO(new Date(hoje.getFullYear(), hoje.getMonth(), 1))
}

export const ultimoDiaDoMesLocal = (): string => {
  const hoje = new Date()
  return paraISO(new Date(hoje.getFullYear(), hoje.getMonth() + 1, 0))
}

/** "2026-12-05" → "05/12/2026", sem criar Date (sem risco de fuso). */
export const formatarDataISO = (iso: string): string => {
  const [ano, mes, dia] = iso.split('-')
  return `${dia}/${mes}/${ano}`
}
