export function mascaraTelefone(valor: string): string {
  const digits = valor.replace(/\D/g, '').slice(0, 11)
  const n = digits.length

  if (n === 0) return ''
  if (n <= 2) return `(${digits}`
  if (n === 3) return `(${digits.slice(0, 2)}) ${digits.slice(2)}`
  if (n <= 7)
    return `(${digits.slice(0, 2)}) ${digits.slice(2, 3)} ${digits.slice(3)}`
  return `(${digits.slice(0, 2)}) ${digits.slice(2, 3)} ${digits.slice(3, 7)}-${digits.slice(7)}`
}

/** 000.000.000-00 — o backend guarda só os dígitos (RF04). */
export function mascaraCPF(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 11)
  if (d.length <= 3) return d
  if (d.length <= 6) return `${d.slice(0, 3)}.${d.slice(3)}`
  if (d.length <= 9) return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6)}`
  return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6, 9)}-${d.slice(9)}`
}

/** 00.000.000/0000-00 — o backend guarda só os dígitos. */
export function mascaraCNPJ(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 14)
  if (d.length <= 2) return d
  if (d.length <= 5) return `${d.slice(0, 2)}.${d.slice(2)}`
  if (d.length <= 8) return `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5)}`
  if (d.length <= 12)
    return `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5, 8)}/${d.slice(8)}`
  return `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5, 8)}/${d.slice(8, 12)}-${d.slice(12)}`
}

/** 00000-000 (RF04). */
export function mascaraCEP(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 8)
  return d.length <= 5 ? d : `${d.slice(0, 5)}-${d.slice(5)}`
}

/**
 * Valor monetário em reais enquanto se digita, no estilo calculadora: os
 * dígitos entram pela direita como centavos ("15000" → "150,00").
 *
 * Trabalha só com texto, sem ponto flutuante, e limita a 12 dígitos — o
 * NUMERIC(12,2) do banco (10 inteiros e 2 decimais).
 */
export function mascaraMoeda(valor: string): string {
  const d = valor.replace(/\D/g, '').replace(/^0+/, '').slice(0, 12)
  if (!d) return ''
  const cheio = d.padStart(3, '0')
  const inteiros = cheio.slice(0, -2).replace(/\B(?=(\d{3})+(?!\d))/g, '.')
  return `${inteiros},${cheio.slice(-2)}`
}

/** "1.500,00" → 1500. Texto vazio ou zerado vira 0. */
export function moedaParaNumero(valor: string): number {
  const d = valor.replace(/\D/g, '')
  return d ? Number(d) / 100 : 0
}

/** 1500 → "1.500,00", para preencher o campo com um valor existente. */
export function numeroParaMoeda(valor: number): string {
  return mascaraMoeda(Math.round(valor * 100).toString())
}

const FORMATO_BRL = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
})

/** 1500 → "R$ 1.500,00"; negativos saem com sinal. */
export function formatarMoeda(valor: number): string {
  return FORMATO_BRL.format(valor)
}

export function somenteDigitos(valor?: string): string | undefined {
  const d = valor?.replace(/\D/g, '')
  return d ? d : undefined
}
