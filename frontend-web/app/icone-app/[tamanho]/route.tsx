import { ImageResponse } from 'next/og'

/**
 * Ícones PNG do app instalável, gerados no build (sem arquivo binário no
 * repositório): /icone-app/180 (iOS), /icone-app/192 e /icone-app/512
 * (manifesto do Android).
 *
 * Fundo azul de ponta a ponta e as iniciais no centro, ocupando bem menos
 * que os 80% da zona segura — assim o mesmo desenho serve como ícone
 * "maskable", que o Android recorta no formato do launcher.
 */

const TAMANHOS = [180, 192, 512] as const

export const dynamic = 'force-static'
export const dynamicParams = false

export function generateStaticParams() {
  return TAMANHOS.map(tamanho => ({ tamanho: String(tamanho) }))
}

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ tamanho: string }> },
) {
  const { tamanho } = await params
  const lado = Number(tamanho)

  return new ImageResponse(
    (
      <div
        style={{
          width: '100%',
          height: '100%',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          background: 'linear-gradient(135deg, #2b6cb0 0%, #3a7bc8 100%)',
          color: '#ffffff',
          fontSize: lado * 0.36,
          fontWeight: 700,
          letterSpacing: -lado * 0.01,
        }}
      >
        PD
      </div>
    ),
    { width: lado, height: lado },
  )
}
