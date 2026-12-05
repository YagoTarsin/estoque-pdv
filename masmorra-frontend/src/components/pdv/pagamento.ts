/** Contas da tela de pagamento (Caixa e fechamento de Contas), separadas para o tutorial usar as mesmas regras. */

/** Arredonda para centavos (sem "-0"). */
export const centavos = (v: number) => Math.round(v * 100) / 100 + 0

/** Desconto em % do subtotal (no máximo 100%) ou em R$; nunca passa do subtotal (mesma regra do backend). */
export function calcularDesconto(subtotal: number, tipo: 'PERCENTUAL' | 'VALOR', digitado: number | null): number {
  const n = Math.max(digitado ?? 0, 0)
  const valor = tipo === 'PERCENTUAL' ? (subtotal * Math.min(n, 100)) / 100 : n
  return centavos(Math.min(valor, subtotal))
}

/** Notas que o cliente costuma entregar: o próximo valor redondo acima do total (até três sugestões). */
export function sugestoesDeNotas(total: number): number[] {
  const vals = [5, 10, 20, 50, 100, 200].map((n) => Math.ceil(total / n) * n).filter((v) => v > total)
  return [...new Set(vals)].slice(0, 3)
}
