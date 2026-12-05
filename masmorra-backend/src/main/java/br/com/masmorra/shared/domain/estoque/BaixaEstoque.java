package br.com.masmorra.shared.domain.estoque;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Baixa e devolução de estoque de um item vendido/lançado. Compartilhado por venda, conta e estoque (os contextos
 * não se enxergam; esta é a regra comum de consumo, a mesma do antigo {@code _consumir_ficha_sql}):
 * <ul>
 *   <li>PRODUTO: baixa a própria quantidade (pode ficar negativa: a venda não é bloqueada, a contagem corrige).</li>
 *   <li>COMPOSTO (drink, porção, dose de chopp): baixa cada ingrediente da ficha, em BRUTO (quantidade líquida x fator de
 *       correção); chopp soma no barril da torneira (a troca do barril é registrada à mão).</li>
 *   <li>ADICIONAIS escolhidos (Bacon extra, Dose dupla): baixam os ingredientes deles, multiplicados pela quantidade.</li>
 *   <li>COMBO: baixa N unidades do produto base.</li>
 * </ul>
 * Toda alteração de saldo vira uma linha em {@code estoque.movimento}.
 */
public interface BaixaEstoque {

    String PRODUTO = "PRODUTO";
    String COMBO = "COMBO";

    /** Item de venda/conta: {@code tipo} PRODUTO (com produtoId) ou COMBO (com comboId), com os adicionais escolhidos. */
    record Item(String tipo, UUID produtoId, UUID comboId, int quantidade, List<UUID> adicionais) {
        public Item {
            adicionais = adicionais == null ? List.of() : List.copyOf(adicionais);
        }

        public Item(String tipo, UUID produtoId, UUID comboId, int quantidade) {
            this(tipo, produtoId, comboId, quantidade, List.of());
        }
    }

    /** Adicional escolhido, com nome e preço do cadastro. */
    record Adicional(UUID id, String nome, BigDecimal preco) {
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

    /**
     * Adicionais escolhidos para o produto, na ordem do cadastro. Recusa (ValidacaoException) o que não existe ou não
     * vale para o produto.
     */
    List<Adicional> adicionais(UUID barId, UUID produtoId, List<UUID> ids);

    // ---------------------------------------------------------------- texto gravado nos itens
    /** Ids em ordem, sem repetição, separados por vírgula (null quando não há). Serve de chave para juntar linhas iguais. */
    static String texto(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return String.join(",", ids.stream().distinct().sorted().map(UUID::toString).toList());
    }

    static List<UUID> ids(String texto) {
        List<UUID> lista = new ArrayList<>();
        if (texto == null || texto.isBlank()) return lista;
        for (String s : texto.split(",")) if (!s.isBlank()) lista.add(UUID.fromString(s.trim()));
        return lista;
    }

    /** "Batata Frita (+ Bacon extra, + Cheddar)", no máximo 200 caracteres. */
    static String nomeCom(String base, List<Adicional> adicionais) {
        if (adicionais == null || adicionais.isEmpty()) return base;
        String nome = base + " (" + String.join(", ", adicionais.stream().map(a -> "+ " + a.nome()).toList()) + ")";
        return nome.length() > 200 ? nome.substring(0, 199) + "…" : nome;
    }

    static BigDecimal precoCom(BigDecimal base, List<Adicional> adicionais) {
        BigDecimal total = base;
        for (Adicional a : adicionais) total = total.add(a.preco());
        return total;
    }
}
