/**
 * Dispara o download do blob. Prefere o nome vindo do Content-Disposition e
 * recorre a `nomePadrao` quando o cabeçalho não chega (proxy pode removê-lo).
 */
export function salvarArquivo(
  response: { data: Blob; headers: Record<string, unknown> },
  nomePadrao: string,
) {
  const blob = response.data
  const disposicao = String(response.headers['content-disposition'] ?? '')
  const encontrado = disposicao.match(/filename="?([^";]+)"?/)
  const extensao = blob.type.includes('spreadsheet') ? 'xlsx' : 'pdf'
  const nome = encontrado?.[1] ?? `${nomePadrao}.${extensao}`

  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = nome
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

/**
 * Num download (`responseType: 'blob'`) o corpo de erro também chega como
 * Blob, e `mensagemErro` não enxerga o `mensagem` do backend. Devolve o erro
 * com o JSON já lido, para a mensagem real (ex.: limite de linhas) aparecer.
 */
export async function erroDeDownload(err: unknown): Promise<unknown> {
  const e = err as { response?: { data?: unknown } }
  const dados = e?.response?.data
  if (!(dados instanceof Blob)) return err
  try {
    const json = JSON.parse(await dados.text())
    return { ...e, response: { ...e.response, data: json } }
  } catch {
    return err
  }
}
