'use client'

import { useEffect } from 'react'

/**
 * Mantém o campo em foco visível quando o teclado virtual abre.
 *
 * O grosso do trabalho é da meta viewport (`interactive-widget=resizes-content`
 * em app/layout.tsx): a página encolhe para caber acima do teclado. O que ela
 * não garante é que o campo focado continue à vista depois do encolhimento —
 * o Chrome rola a página, mas nem sempre as áreas com rolagem própria (o
 * <main> do Layout, o corpo dos modais). Aqui, quando a área visível muda com
 * um campo de texto em foco, ele é trazido para o centro.
 *
 * Também marca `html.teclado-aberto` enquanto o teclado está à mostra, para o
 * CSS esconder o que é preso no rodapé (app/globals.css). O foco sozinho não
 * serve de sinal: o teclado fecha pelo "voltar" do Android ou pelo "OK" do iOS
 * e o campo continua focado — a barra de ações sumia e não voltava mais.
 *
 * Só age em telas de toque: no desktop não há teclado virtual.
 */

/** Abaixo desta fração da altura de referência, considera o teclado aberto. */
const FRACAO_TECLADO_ABERTO = 0.8

const CLASSE_TECLADO_ABERTO = 'teclado-aberto'

const TIPOS_COM_TECLADO = new Set([
  'text',
  'email',
  'password',
  'tel',
  'number',
  'search',
  'url',
])

function abreTeclado(el: Element | null): el is HTMLElement {
  if (el instanceof HTMLTextAreaElement) return true
  if (el instanceof HTMLInputElement) return TIPOS_COM_TECLADO.has(el.type)
  return el instanceof HTMLElement && el.isContentEditable
}

function estaVisivel(el: HTMLElement): boolean {
  const area = window.visualViewport
  const topo = area?.offsetTop ?? 0
  const altura = area?.height ?? window.innerHeight
  const r = el.getBoundingClientRect()
  return r.top >= topo && r.bottom <= topo + altura
}

export default function AjusteTecladoVirtual() {
  useEffect(() => {
    if (!window.matchMedia('(pointer: coarse)').matches) return

    let timer: ReturnType<typeof setTimeout> | undefined

    // Altura de referência = a maior área visível já vista nesta largura (sem
    // teclado). Mudou a largura, girou a tela: recomeça a referência.
    let larguraRef = 0
    let alturaRef = 0

    const atualizarTecladoAberto = () => {
      const largura = window.innerWidth
      const altura = window.visualViewport?.height ?? window.innerHeight
      if (largura !== larguraRef) {
        larguraRef = largura
        alturaRef = altura
      } else {
        alturaRef = Math.max(alturaRef, altura)
      }
      const aberto =
        abreTeclado(document.activeElement) &&
        altura < alturaRef * FRACAO_TECLADO_ABERTO
      document.documentElement.classList.toggle(CLASSE_TECLADO_ABERTO, aberto)
    }

    const trazerParaVista = () => {
      const el = document.activeElement
      if (!abreTeclado(el) || estaVisivel(el)) return
      el.scrollIntoView({ block: 'center', behavior: 'smooth' })
    }

    // O teclado leva ~300 ms para terminar de abrir; o resize da área
    // visível chega durante a animação. Espera assentar antes de rolar.
    const agendar = () => {
      atualizarTecladoAberto()
      clearTimeout(timer)
      timer = setTimeout(trazerParaVista, 120)
    }

    // focusin cobre o caso de trocar de campo com o teclado já aberto
    // ("Próximo"), quando a área visível não muda e não há resize.
    const aoFocar = (e: FocusEvent) => {
      atualizarTecladoAberto()
      if (abreTeclado(e.target as Element)) {
        clearTimeout(timer)
        timer = setTimeout(trazerParaVista, 350)
      }
    }

    window.visualViewport?.addEventListener('resize', agendar)
    window.addEventListener('resize', agendar)
    document.addEventListener('focusin', aoFocar)
    // Saiu do campo (tocou fora, escolheu um select): a barra volta na hora,
    // sem esperar o resize do teclado fechando.
    document.addEventListener('focusout', atualizarTecladoAberto)
    atualizarTecladoAberto()

    return () => {
      clearTimeout(timer)
      window.visualViewport?.removeEventListener('resize', agendar)
      window.removeEventListener('resize', agendar)
      document.removeEventListener('focusin', aoFocar)
      document.removeEventListener('focusout', atualizarTecladoAberto)
      document.documentElement.classList.remove(CLASSE_TECLADO_ABERTO)
    }
  }, [])

  return null
}
