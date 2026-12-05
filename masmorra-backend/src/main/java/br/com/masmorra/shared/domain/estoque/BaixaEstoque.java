package br.com.masmorra.shared.domain.estoque;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Baixa e devolução de estoque de um item vendido/lançado. Compartilhado por venda, conta e estoque (os contextos
 * não se enxergam; esta é a regra comum de consumo, a mesma do antigo {@code _consumir_ficha_sql}):
 * <ul>
 *   <li>PRODUTO: baixa a própria quantidade (pode ficar negativa: a venda não é bloqueada, a contagem corrige).</li>
 *   <li>COMPOSTO (drink, porção, dose de chopp): baixa cada insumo da ficha técnica; chopp sai do barril na torneira e,
 *       quando ele acaba, o próximo barril cheio assume e recebe o resto da dose.</li>
 *   <li>COMBO: baixa N unidades do produto base.</li>
 * </ul>
 * Toda alteração de saldo vira uma linha em {@code estoque.movimento}.
 */
public interface BaixaEstoque {

    String PRODUTO = "PRODUTO";
    String COMBO = "COMBO";

    /** Item de venda/conta: {@code tipo} PRODUTO (com produtoId) ou COMBO (com comboId). */
    record Item(String tipo, UUID produtoId, UUID comboId, int quantidade) {
    }

    /** Movimento que originou a baixa (tipo do kardex: VENDA, CONTA, CANCELAMENTO, DEVOLUCAO...). */
    record Origem(String tipoMovimento, UUID referenciaId, String usuarioNome) {
    }

    /** Custo unitário atual do item (CMV): produto = custo médio; composto = soma da ficha; combo = base x quantidade. */
    BigDecimal custoUnitario(UUID barId, Item item);

    /** Baixa o estoque e devolve o custo unitário do momento (gravado no item da venda). */
    BigDecimal baixar(UUID barId, Item item, Origem origem);

    /** Desfaz a baixa (cancelamento de venda, item removido da conta). O chopp volta para o barril na torneira. */
    void devolver(UUID barId, Item item, Origem origem);
}
