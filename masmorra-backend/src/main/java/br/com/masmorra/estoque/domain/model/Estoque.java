package br.com.masmorra.estoque.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Modelo do catálogo e do estoque (aba ESTOQUE + parâmetros de Configurações do sistema antigo). */
public final class Estoque {

    private Estoque() {
    }

    public static final Set<String> TIPOS_CADASTRAVEIS = Set.of("PRODUTO", "COMPOSTO", "INSUMO");
    public static final Set<String> UNIDADES = Set.of("UN", "ML", "G");
    public static final Set<String> CENTROS = Set.of("BAR", "COZINHA", "EVENTOS", "CUSTOS_FIXOS");

    // ---------------------------------------------------------------- categorias e tipos de perda
    public record Categoria(UUID id, String nome, int ordem, boolean ocultarPdv, boolean ocultarEstoque, long produtos, long version) {
    }

    public record CategoriaForm(String nome, Integer ordem, Boolean ocultarPdv, Boolean ocultarEstoque, Long version) {
    }

    public record TipoPerda(UUID id, String nome, String codigoSistema, boolean consumoProprio) {
    }

    public record TipoPerdaForm(String nome, Boolean consumoProprio) {
    }

    // ---------------------------------------------------------------- produtos
    /** Linha do inventário. {@code custoUnitario}: custo médio (composto: soma da ficha). */
    public record Produto(UUID id, String tipo, String nome, UUID categoriaId, String categoriaNome, String unidade,
                          BigDecimal precoVenda, BigDecimal custoUnitario, BigDecimal quantidade, BigDecimal estoqueMinimo,
                          boolean estoqueBaixo, String centroCusto, String fornecedor, String fotoKey, long version) {
    }

    public record ItemFicha(UUID insumoId, String insumoNome, String unidade, String insumoTipo, BigDecimal quantidade,
                            BigDecimal custo) {
    }

    public record ProdutoDetalhe(Produto produto, List<ItemFicha> ficha) {
    }

    public record ItemFichaForm(UUID insumoId, BigDecimal quantidade) {
    }

    /**
     * Cadastro/edição. {@code quantidadeInicial} só vale no cadastro (depois o saldo muda só por entrada, perda,
     * contagem e vendas). COMPOSTO exige {@code ficha} e não tem estoque nem custo próprios.
     */
    public record ProdutoForm(String tipo, String nome, UUID categoriaId, String unidade, BigDecimal precoVenda,
                              BigDecimal precoCusto, BigDecimal quantidadeInicial, BigDecimal estoqueMinimo,
                              String centroCusto, String fornecedor, String fotoKey, List<ItemFichaForm> ficha, Long version) {
    }

    public record EntradaForm(BigDecimal quantidade, BigDecimal custoUnitario, String observacao) {
    }

    public record PerdaForm(UUID tipoPerdaId, BigDecimal quantidade, String descricao) {
    }

    public record ItemContagem(UUID produtoId, BigDecimal contado) {
    }

    public record ResultadoContagem(UUID contagemId, int itens, int faltas, int sobras, BigDecimal custoFaltas) {
    }

    public record Movimento(UUID id, String tipo, BigDecimal quantidade, BigDecimal saldoApos, String observacao,
                            Instant ocorridoEm, String usuarioNome) {
    }

    // ---------------------------------------------------------------- combos
    public record Combo(UUID id, String nome, UUID categoriaId, String categoriaNome, BigDecimal precoVenda,
                        UUID produtoBaseId, String produtoBaseNome, int quantidadeBase, BigDecimal custoUnitario,
                        String fotoKey, long version) {
    }

    public record ComboForm(String nome, UUID categoriaId, BigDecimal precoVenda, UUID produtoBaseId, Integer quantidadeBase,
                            String fotoKey, Long version) {
    }

    // ---------------------------------------------------------------- chopp
    public record Barril(UUID id, int numero, BigDecimal volumeMl, BigDecimal vendidoMl, BigDecimal restanteMl,
                         BigDecimal custo, String situacao, Instant abertoEm, Instant esgotadoEm) {
    }

    public record Dose(UUID produtoId, String nome, UUID categoriaId, BigDecimal ml, BigDecimal precoVenda, BigDecimal custo) {
    }

    public record Chopp(UUID id, String nome, UUID categoriaId, String categoriaNome, BigDecimal quantidadeMl,
                        BigDecimal custoMl, BigDecimal estoqueMinimo, String fornecedor, String fotoKey,
                        List<Dose> doses, List<Barril> barris, long version) {
    }

    /** Tamanho de copo. Nome vazio = gerado ("Heineken 400ml"); categoria vazia = a do chopp. */
    public record DoseForm(BigDecimal ml, BigDecimal precoVenda, String nome, UUID categoriaId) {
    }

    public record BarrilForm(Integer numero, BigDecimal volumeMl, BigDecimal custo) {
    }

    /** Wizard "Criar chopp completo": marca + tamanhos + (opcional) primeiro barril, numa tela só. */
    public record ChoppForm(String nome, UUID categoriaId, BigDecimal estoqueMinimo, String fornecedor, String fotoKey,
                            List<DoseForm> doses, BarrilForm barril, BigDecimal custoBarril, Long version) {
    }

    /** Gerenciar cozinha: o produto sai (COZINHA) ou não (BAR) na comanda separada da cozinha. */
    public record CentroCustoForm(String centroCusto) {
    }

    public record Encerramento(BigDecimal residuoMl, BigDecimal custoPerda, BigDecimal receitaPotencial) {
    }
}
