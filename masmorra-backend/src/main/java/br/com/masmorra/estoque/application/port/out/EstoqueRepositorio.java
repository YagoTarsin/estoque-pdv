package br.com.masmorra.estoque.application.port.out;

import br.com.masmorra.estoque.domain.model.Estoque.Barril;
import br.com.masmorra.estoque.domain.model.Estoque.Categoria;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.Combo;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFicha;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Movimento;
import br.com.masmorra.estoque.domain.model.Estoque.Produto;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** SQL do catálogo e do estoque. Tudo escopado por bar. */
public interface EstoqueRepositorio {

    // categorias
    List<Categoria> categorias(UUID bar);

    Optional<Categoria> categoria(UUID bar, UUID id);

    boolean categoriaComNome(UUID bar, String nome, UUID ignorar);

    void inserirCategoria(UUID bar, UUID id, String nome, int ordem, boolean ocultarPdv, boolean ocultarEstoque);

    void atualizarCategoria(UUID bar, UUID id, String nome, int ordem, boolean ocultarPdv, boolean ocultarEstoque, long version);

    void excluirCategoria(UUID bar, UUID id);

    // tipos de perda
    List<TipoPerda> tiposPerda(UUID bar);

    Optional<TipoPerda> tipoPerda(UUID bar, UUID id);

    Optional<TipoPerda> tipoPerdaDoSistema(UUID bar, String codigo);

    boolean tipoPerdaComNome(UUID bar, String nome);

    void inserirTipoPerda(UUID bar, UUID id, String nome, String codigoSistema, boolean consumoProprio);

    void excluirTipoPerda(UUID bar, UUID id);

    // produtos
    /** {@code tipos} vazio = todos; insumos/chopp aparecem quando pedidos. */
    List<Produto> produtos(UUID bar, String busca, UUID categoriaId, Collection<String> tipos);

    Optional<Produto> produto(UUID bar, UUID id);

    List<ItemFicha> ficha(UUID produtoId);

    boolean produtoComNome(UUID bar, String nome, UUID ignorar);

    void inserirProduto(UUID bar, UUID id, String tipo, String nome, UUID categoriaId, String unidade, BigDecimal precoVenda,
                        BigDecimal precoCusto, BigDecimal quantidade, BigDecimal estoqueMinimo, String centroCusto,
                        String fornecedor, String fotoKey);

    void atualizarProduto(UUID bar, UUID id, String nome, UUID categoriaId, String unidade, BigDecimal precoVenda,
                          BigDecimal precoCusto, BigDecimal estoqueMinimo, String centroCusto, String fornecedor,
                          String fotoKey, long version);

    void gravarFicha(UUID produtoId, List<ItemFichaForm> itens);

    void atualizarCentroCusto(UUID bar, UUID id, String centroCusto);

    /** Edição de um tamanho de chopp (produto COMPOSTO cuja ficha é só o chopp). */
    void atualizarDose(UUID bar, UUID doseId, String nome, UUID categoriaId, BigDecimal precoVenda);

    /** Custo por ml do chopp informado à mão (custo do barril / 50 L), como no app antigo. */
    void definirCustoMl(UUID bar, UUID choppId, BigDecimal custoMl);

    /** Onde o produto é usado (fichas técnicas e combos ativos), para impedir a exclusão. */
    List<String> usos(UUID bar, UUID produtoId);

    void excluirProduto(UUID bar, UUID id);

    /** Soma {@code delta} ao saldo (e troca o custo médio se {@code novoCusto} vier) e grava o movimento. Devolve o saldo. */
    BigDecimal movimentar(UUID bar, UUID produtoId, String tipo, BigDecimal delta, BigDecimal novoCusto, UUID referencia,
                          String observacao, String usuario);

    void inserirPerda(UUID bar, UUID id, UUID tipoPerdaId, UUID produtoId, String descricao, BigDecimal quantidade,
                      String unidade, BigDecimal custoTotal, BigDecimal receitaPotencial, String origem, UUID origemId,
                      String usuario);

    void inserirContagem(UUID bar, UUID id, int itens, int faltas, int sobras, BigDecimal custoFaltas, String usuario);

    void resumirContagem(UUID id, int itens, int faltas, int sobras, BigDecimal custoFaltas);

    void inserirItemContagem(UUID contagemId, UUID produtoId, BigDecimal sistema, BigDecimal contado);

    List<Movimento> movimentos(UUID bar, UUID produtoId, int limite);

    // combos
    List<Combo> combos(UUID bar);

    Optional<Combo> combo(UUID bar, UUID id);

    boolean comboComNome(UUID bar, String nome, UUID ignorar);

    void inserirCombo(UUID bar, UUID id, String nome, UUID categoriaId, BigDecimal preco, UUID base, int quantidade, String fotoKey);

    void atualizarCombo(UUID bar, UUID id, String nome, UUID categoriaId, BigDecimal preco, UUID base, int quantidade,
                        String fotoKey, long version);

    void excluirCombo(UUID bar, UUID id);

    // chopp
    List<Chopp> chopps(UUID bar);

    Optional<Chopp> chopp(UUID bar, UUID id);

    List<Barril> barris(UUID choppId);

    Optional<Barril> barril(UUID bar, UUID id, UUID[] choppId);

    boolean temTorneira(UUID choppId);

    boolean numeroBarrilEmUso(UUID choppId, int numero);

    void inserirBarril(UUID bar, UUID id, UUID choppId, int numero, BigDecimal volume, BigDecimal custo, String situacao);

    void encerrarBarril(UUID id);

    /** Abre o próximo barril cheio da fila (menor número). */
    void abrirProximoBarril(UUID choppId);

    /** Menor dose (ml e preço) do chopp: base da receita potencial do resíduo. */
    Optional<BigDecimal[]> menorDose(UUID choppId);
}
