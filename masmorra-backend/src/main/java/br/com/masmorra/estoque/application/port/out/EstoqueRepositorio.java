package br.com.masmorra.estoque.application.port.out;

import br.com.masmorra.estoque.domain.model.Estoque.Barril;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilFechado;
import br.com.masmorra.estoque.domain.model.Estoque.Categoria;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.Combo;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFicha;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Movimento;
import br.com.masmorra.estoque.domain.model.Estoque.Produto;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.Estoque.TrocaRegistrada;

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

    /** Custo por ml do chopp quando não há estoque (custo do barril padrão / volume).*/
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

    void gravarConfigChopp(UUID bar, UUID id, BigDecimal perdaPct, BigDecimal barrilMl, BigDecimal barrilCusto, BigDecimal taraKg);

    /** Trava a linha do chopp até o fim da transação (troca e venda não se cruzam). */
    void travarChopp(UUID bar, UUID id);

    /** Barril ativo (não ESGOTADO) do chopp. */
    Optional<Barril> barrilAtivo(UUID choppId, UUID barrilId);

    /** Barril ativo de qualquer chopp do bar; devolve também o id do chopp em {@code choppId[0]}. */
    Optional<Barril> barrilDoBar(UUID bar, UUID barrilId, UUID[] choppId);

    Optional<Barril> torneira(UUID choppId);

    /** Próximo da fila: primeiro os abertos fora da torneira (RESERVA), depois os cheios pelo número. */
    Optional<Barril> proximoDaFila(UUID choppId);

    /** Próximo número de barril do chopp (contínuo, contando os já trocados). */
    int proximoNumeroBarril(UUID choppId);

    boolean numeroBarrilEmUso(UUID choppId, int numero);

    void inserirBarril(UUID bar, UUID id, UUID choppId, int numero, BigDecimal volume, BigDecimal custo, String situacao);

    /** Barril cheio lançado por engano: apaga (o estoque é acertado por quem chama). */
    void apagarBarril(UUID id);

    void somarVendido(UUID barrilId, BigDecimal deltaMl);

    /** Consumo líquido do chopp (vendas e contas menos devoluções) registrado depois de {@code desde}. */
    BigDecimal consumoDepois(UUID choppId, java.time.Instant desde);

    void fecharBarril(UUID id, String motivo, String observacao, java.time.Instant trocadoEm, BigDecimal perdaPct,
                      BigDecimal desperdicio, BigDecimal normal, BigDecimal excesso, BigDecimal custoDesperdicio, String usuario,
                      UUID proximoId, String proximoEra, BigDecimal proximoVendido, BigDecimal movido);

    /** Tirou da torneira com chopp dentro: vai para a reserva. */
    void retirarBarril(UUID id, java.time.Instant trocadoEm, String usuario, UUID proximoId, String proximoEra, BigDecimal proximoVendido,
                       BigDecimal movido);

    /** Põe na torneira (de CHEIO ou RESERVA), limpando o registro da retirada. */
    void colocarNaTorneira(UUID id, java.time.Instant quando);

    Optional<TrocaRegistrada> ultimaTroca(UUID choppId);

    /** Desfaz o fechamento/retirada: volta para a torneira como estava. */
    void reabrirBarril(UUID id);

    /** Volta o barril que tinha entrado na troca para a fila (CHEIO, sem abertura) ou para a reserva. */
    void voltarParaFila(UUID id, String situacao);

    /** Quantidades (ml) das perdas geradas pela troca do barril. */
    List<BigDecimal> perdasDoBarril(UUID barrilId);

    void apagarPerdasDoBarril(UUID barrilId);

    void inserirMedicao(UUID bar, UUID id, UUID barrilId, BigDecimal restante, BigDecimal vendido, BigDecimal pesoKg, String usuario);

    void marcarCasco(UUID bar, UUID barrilId, boolean devolvido);

    /** Barris trocados (ESGOTADO) no período, do mais recente; {@code choppId} vazio = todos. */
    List<BarrilFechado> historicoChopp(UUID bar, java.time.Instant de, java.time.Instant ate, UUID choppId);

    int cascosPendentes(UUID bar);

    /** Preço médio por ml dos copos (referência da receita perdida). */
    Optional<BigDecimal> precoMlReferencia(UUID choppId);
}
