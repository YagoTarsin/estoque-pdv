package br.com.masmorra.estoque.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Drinks, porções e pré-preparos com controle real dos ingredientes. Quantidades na unidade do ingrediente (g, ml, un);
 * a tela mostra em kg e L. "Líquido" = o que vai no prato/copo; "bruto" = o que sai do estoque (líquido x fator).
 */
public final class Receitas {

    private Receitas() {
    }

    /** DRINK (bar), PORCAO (cozinha) ou PREPARO (pré-preparo com estoque próprio). */
    public static final List<String> GRUPOS = List.of("DRINK", "PORCAO", "PREPARO");

    // ---------------------------------------------------------------- receita (drink, porção, pré-preparo)
    /**
     * Ingrediente na receita. {@code bruta} = quantidade x fator; {@code custo} = bruta x custo do ingrediente;
     * {@code daPara} = quantas receitas o saldo atual do ingrediente faz.
     */
    public record ItemReceita(UUID insumoId, String nome, String tipo, String unidade, BigDecimal quantidade, BigDecimal fator,
                              BigDecimal bruta, BigDecimal custoUnitario, BigDecimal custo, BigDecimal saldo, Integer daPara) {
    }

    public record AdicionalResumo(UUID id, String nome, BigDecimal precoVenda) {
    }

    /**
     * {@code podeFazer}: quantas saem com o estoque (o ingrediente {@code limitante} acaba primeiro). Pré-preparo:
     * {@code unidade}, {@code rendimento} (quanto uma receita rende), {@code validadeDias} e {@code saldo} próprios;
     * {@code custo} é o de uma receita inteira e {@code custoUnidade} o de 1 g/ml/un do preparo.
     */
    public record Receita(UUID id, String tipo, String grupo, String nome, UUID categoriaId, String categoriaNome, BigDecimal precoVenda,
                          BigDecimal custo, BigDecimal custoUnidade, BigDecimal margem, String centroCusto, String fotoKey, String unidade,
                          BigDecimal rendimento, Integer validadeDias, BigDecimal saldo, BigDecimal estoqueMinimo, Integer podeFazer,
                          String limitante, List<ItemReceita> itens, List<AdicionalResumo> adicionais, List<Producao> producoes,
                          long version) {
    }

    /** Linha do produto (drink/porção = COMPOSTO; pré-preparo = PREPARO) antes de juntar ingredientes e contas. */
    public record ReceitaBase(UUID id, String tipo, String nome, UUID categoriaId, String categoriaNome, BigDecimal precoVenda,
                              String centroCusto, String fotoKey, String fornecedor, String unidade, BigDecimal rendimento,
                              Integer validadeDias, BigDecimal saldo, BigDecimal custoMedio, BigDecimal estoqueMinimo, long version) {
    }

    public record ItemReceitaForm(UUID insumoId, BigDecimal quantidade, BigDecimal fator) {
    }

    /**
     * {@code grupo}: DRINK, PORCAO ou PREPARO. Drink/porção: {@code precoVenda}, {@code categoriaId}, {@code adicionais}.
     * Pré-preparo: {@code unidade} (G, ML, UN), {@code rendimento}, {@code validadeDias}, {@code estoqueMinimo}.
     */
    public record ReceitaForm(String grupo, String nome, UUID categoriaId, BigDecimal precoVenda, String fotoKey, String unidade,
                              BigDecimal rendimento, Integer validadeDias, BigDecimal estoqueMinimo, List<ItemReceitaForm> itens,
                              List<UUID> adicionais, Long version) {
    }

    // ---------------------------------------------------------------- produção de pré-preparo
    /** {@code receitas}: quantas receitas foram feitas (vazio = 1); {@code produzido}: quanto rendeu de verdade (vazio = o previsto). */
    public record ProducaoForm(BigDecimal receitas, BigDecimal produzido, String observacao) {
    }

    /** {@code rendimento}: produzido / previsto (%). */
    public record Producao(UUID id, BigDecimal receitas, BigDecimal previsto, BigDecimal produzido, BigDecimal rendimento,
                           BigDecimal custoTotal, BigDecimal custoUnidade, LocalDate validade, String observacao, String usuario,
                           Instant produzidoEm) {
    }

    // ---------------------------------------------------------------- adicionais
    public record Adicional(UUID id, String nome, BigDecimal precoVenda, BigDecimal custo, List<ItemReceita> itens, List<UUID> produtoIds,
                            long version) {
    }

    public record AdicionalForm(String nome, BigDecimal precoVenda, List<ItemReceitaForm> itens, List<UUID> produtoIds, Long version) {
    }

    // ---------------------------------------------------------------- ingredientes, lotes e compra
    /** Lote com validade; {@code restante} sai do saldo (o mais antigo é usado primeiro); {@code dias} até vencer (negativo = vencido). */
    public record Lote(UUID id, LocalDate validade, BigDecimal quantidade, BigDecimal restante, int dias, String origem, Instant entrouEm) {
    }

    /** Linha crua do lote, antes de calcular o restante. */
    public record LoteBruto(UUID id, LocalDate validade, BigDecimal quantidade, String origem, Instant entrouEm) {
    }

    public record Ingrediente(UUID id, String nome, String tipo, String unidade, String categoriaNome, BigDecimal saldo,
                             BigDecimal estoqueMinimo, BigDecimal custoUnitario, String embalagemNome, BigDecimal embalagemQtd,
                             BigDecimal fatorCorrecao, Integer validadeDias, int usadoEm, List<Lote> lotes, boolean baixo,
                             long version) {
    }

    /** Linha do ingrediente antes de calcular os lotes. */
    public record IngredienteBase(UUID id, String nome, String tipo, String unidade, String categoriaNome, BigDecimal saldo,
                                  BigDecimal estoqueMinimo, BigDecimal custoUnitario, String embalagemNome, BigDecimal embalagemQtd,
                                  BigDecimal fatorCorrecao, Integer validadeDias, int usadoEm, long version) {
    }

    public record CompraForm(String embalagemNome, BigDecimal embalagemQtd, BigDecimal fatorCorrecao, Integer validadeDias) {
    }

    /**
     * Entrada pela embalagem ({@code embalagens} x embalagem do ingrediente, {@code custoEmbalagem} por embalagem) ou direto
     * na unidade ({@code quantidade}, {@code custoUnitario}). {@code validade} cria o lote.
     */
    public record EntradaForm(BigDecimal embalagens, BigDecimal custoEmbalagem, BigDecimal quantidade, BigDecimal custoUnitario,
                              LocalDate validade, String observacao) {
    }

    // ---------------------------------------------------------------- teórico x real
    /**
     * Movimento de um ingrediente no período. {@code vendas} = o que a ficha diz que saiu nas vendas e contas (teórico);
     * {@code usoPreparo} = gasto em produção; {@code desvio} = o que a contagem achou a menos (positivo) ou a mais.
     */
    public record Consumo(UUID produtoId, String nome, String tipo, String unidade, BigDecimal custoUnitario, BigDecimal entradas,
                          BigDecimal produzido,
                          BigDecimal vendas, BigDecimal usoPreparo, BigDecimal perdas, BigDecimal desvio, BigDecimal desvioPct,
                          BigDecimal custoDesvio, BigDecimal custoPerdas, BigDecimal saldo) {
    }

    public record RelatorioConsumo(List<Consumo> itens, BigDecimal custoDesvio, BigDecimal custoPerdas, BigDecimal custoTeorico) {
    }
}
