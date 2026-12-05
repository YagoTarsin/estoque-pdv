package br.com.masmorra.estoque.application.port.out;

import br.com.masmorra.estoque.domain.model.Receitas.Adicional;
import br.com.masmorra.estoque.domain.model.Receitas.AdicionalResumo;
import br.com.masmorra.estoque.domain.model.Receitas.Consumo;
import br.com.masmorra.estoque.domain.model.Receitas.IngredienteBase;
import br.com.masmorra.estoque.domain.model.Receitas.ItemReceita;
import br.com.masmorra.estoque.domain.model.Receitas.ItemReceitaForm;
import br.com.masmorra.estoque.domain.model.Receitas.LoteBruto;
import br.com.masmorra.estoque.domain.model.Receitas.Producao;
import br.com.masmorra.estoque.domain.model.Receitas.ReceitaBase;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** SQL de drinks, porções, pré-preparos, adicionais, lotes e consumo. O cadastro do produto em si fica no EstoqueRepositorio. */
public interface ReceitaRepositorio {

    /** Drinks/porções (COMPOSTO sem chopp: PORCAO = cozinha, DRINK = o resto) e pré-preparos; {@code id} vazio = todos do grupo. */
    List<ReceitaBase> receitas(UUID bar, String grupo, UUID id);

    /** Ingredientes da ficha com bruto, custo, saldo e quantas receitas o saldo faz. */
    List<ItemReceita> itens(UUID produtoId);

    /** Tipo do ingrediente se ele pode entrar numa receita (INSUMO, PRODUTO ou PREPARO do bar). */
    Optional<String> tipoIngrediente(UUID bar, UUID insumoId);

    void gravarPreparo(UUID produtoId, BigDecimal rendimento, Integer validadeDias);

    Map<UUID, List<AdicionalResumo>> adicionaisPorProduto(UUID bar);

    void ligarAdicionais(UUID produtoId, Collection<UUID> adicionais);

    boolean produtoVendavel(UUID bar, UUID produtoId);

    // produção
    void inserirProducao(UUID bar, UUID id, UUID produtoId, BigDecimal receitas, BigDecimal previsto, BigDecimal produzido,
                         BigDecimal custoTotal, LocalDate validade, String observacao, String usuario);

    List<Producao> producoes(UUID produtoId, int limite);

    // adicionais
    List<Adicional> adicionais(UUID bar);

    Optional<Adicional> adicional(UUID bar, UUID id);

    boolean adicionalComNome(UUID bar, String nome, UUID ignorar);

    void inserirAdicional(UUID bar, UUID id, String nome, BigDecimal preco);

    void atualizarAdicional(UUID bar, UUID id, String nome, BigDecimal preco, long version);

    void excluirAdicional(UUID bar, UUID id);

    void gravarItensAdicional(UUID adicionalId, List<ItemReceitaForm> itens);

    void gravarProdutosAdicional(UUID adicionalId, Collection<UUID> produtos);

    /** Nomes dos adicionais que usam o ingrediente (para impedir a exclusão). */
    List<String> adicionaisQueUsam(UUID insumoId);

    // ingredientes, compra e lotes
    List<IngredienteBase> ingredientes(UUID bar, UUID id);

    void gravarCompra(UUID bar, UUID id, String embalagemNome, BigDecimal embalagemQtd, BigDecimal fator, Integer validadeDias);

    /** Lotes não descartados dos produtos, do mais antigo para o mais novo. */
    Map<UUID, List<LoteBruto>> lotes(Collection<UUID> produtoIds);

    void inserirLote(UUID bar, UUID id, UUID produtoId, BigDecimal quantidade, LocalDate validade, String origem, UUID origemId);

    /** Produto do lote (não descartado). */
    Optional<UUID> produtoDoLote(UUID bar, UUID loteId);

    void descartarLote(UUID loteId);

    // teórico x real
    List<Consumo> consumo(UUID bar, Instant de, Instant ate);

    LocalDate hoje(UUID bar);
}
