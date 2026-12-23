import type { NextConfig } from 'next'

const nextConfig: NextConfig = {
  reactStrictMode: true,
  // Gera .next/standalone com um server.js e só as deps usadas em runtime.
  // Necessário para a imagem de produção (Dockerfile.prod) — o servidor Node
  // precisa existir para as Route Handlers de /api/auth/* funcionarem.
  output: 'standalone',
  env: {
    NEXT_PUBLIC_API_URL: process.env.NEXT_PUBLIC_API_URL,
  },
  // profissional para a tela do ADMIN, e o app instalado (PWA), que sempre
  // abre pelo start_url "/", caía em "acesso negado".
  // Configurações adicionais que você pode precisar
  images: {
    domains: [], // Adicione domínios para otimização de imagens se necessário
  },
  // Para evitar problemas com páginas estáticas
  experimental: {
    // Adicione configurações experimentais se necessário
  },
}

export default nextConfig
