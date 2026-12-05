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

    /** {@code quantidade} líquida; {@code fator} de correção (bruto = quantidade x fator); custo pelo bruto. */
    public record ItemFicha(UUID insumoId, String insumoNome, String unidade, String insumoTipo, BigDecimal quantidade,
                            BigDecimal custo, BigDecimal fator) {
    }

    public record ProdutoDetalhe(Produto produto, List<ItemFicha> ficha) {
    }

    /** Linha de ficha: quantidade líquida e fator de correção (vazio = 1). */
    public record ItemFichaForm(UUID insumoId, BigDecimal quantidade, BigDecimal fator) {
        public ItemFichaForm(UUID insumoId, BigDecimal quantidade) {
            this(insumoId, quantidade, null);
        }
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
    /**
     * Medição no meio do barril (litros informados ou pesados). {@code consumidoMl} = volume - restante (o que saiu de
     * verdade); {@code desperdicioMl} = consumido - vendido; {@code rendimento} = vendido / consumido (%).
     */
    public record Medicao(UUID id, Instant medidoEm, BigDecimal restanteMl, BigDecimal vendidoMl, BigDecimal pesoKg, String usuario,
                          BigDecimal consumidoMl, BigDecimal desperdicioMl, BigDecimal rendimento) {
    }

    /**
     * Barril ativo (na torneira, na fila CHEIO ou RESERVA = aberto fora da torneira). {@code restanteMl} = volume - vendido
     * (conta do sistema); {@code estimadoMl} = quanto deve ter de verdade, descontando a perda normal (ou a última medição).
     */
    public record Barril(UUID id, int numero, BigDecimal volumeMl, BigDecimal vendidoMl, BigDecimal restanteMl, BigDecimal estimadoMl,
                         BigDecimal custo, String situacao, Instant abertoEm, Medicao ultimaMedicao) {
    }

    /** Copo. {@code custoReal} = custo do chopp que sai do barril para servir o copo (inclui a perda pelo rendimento). */
    public record Dose(UUID produtoId, String nome, UUID categoriaId, BigDecimal ml, BigDecimal precoVenda, BigDecimal custo,
                       BigDecimal custoReal) {
    }

    /**
     * Situação do chopp para a tela: barril na torneira, se já "vendeu" mais que o volume (troca não registrada),
     * rendimento dos últimos barris e se a última troca ainda pode ser desfeita.
     */
    public record ResumoChopp(UUID torneiraId, boolean passouDoVolume, BigDecimal disponivelMl, int barrisNaFila,
                              BigDecimal rendimentoMedio, int barrisNoRendimento, BigDecimal rendimentoBase, boolean podeDesfazer,
                              Instant ultimaTroca, boolean estoqueBaixo) {
    }

    public record Chopp(UUID id, String nome, UUID categoriaId, String categoriaNome, BigDecimal quantidadeMl,
                        BigDecimal custoMl, BigDecimal estoqueMinimo, String fornecedor, String fotoKey,
                        BigDecimal perdaPct, BigDecimal barrilVolumeMl, BigDecimal barrilCusto, BigDecimal taraKg,
                        List<Dose> doses, List<Barril> barris, ResumoChopp resumo, long version) {
    }

    /** Copo. {@code produtoId} vazio = copo novo; nome vazio = gerado ("Heineken 400ml"); categoria vazia = a do chopp. */
    public record DoseForm(UUID produtoId, BigDecimal ml, BigDecimal precoVenda, String nome, UUID categoriaId) {
    }

    /** Barris que chegaram. Vazios = padrão do chopp (1 barril, volume e custo do barril padrão, próximo número). */
    public record BarrilForm(Integer quantidade, Integer numero, BigDecimal volumeMl, BigDecimal custo) {
    }

    /**
     * Cadastro do chopp numa tela só. {@code doses} = a lista completa de copos (os que não vierem são removidos na edição);
     * {@code barrisIniciais} (só ao criar) = barris que o bar já tem, no padrão; o primeiro vai para a torneira.
     */
    public record ChoppForm(String nome, UUID categoriaId, BigDecimal estoqueMinimo, String fornecedor, String fotoKey,
                            BigDecimal perdaPct, BigDecimal barrilVolumeMl, BigDecimal barrilCusto, BigDecimal taraKg,
                            List<DoseForm> doses, Integer barrisIniciais, Long version) {
    }

    /**
     * Troca do barril da torneira. {@code motivo}: SECOU, PROBLEMA ou RETIRAR (ainda tem chopp: vai para a reserva, com
     * {@code restanteMl} ou {@code pesoKg} opcionais). {@code trocadoEm} vazio = agora; no passado, as vendas depois desse
     * horário passam para o próximo barril. Próximo: {@code proximoId} da fila, {@code novoBarril} (chegou agora) ou o
     * primeiro da fila; {@code semProximo} = fica sem chopp.
     */
    public record TrocaForm(String motivo, String observacao, Instant trocadoEm, BigDecimal restanteMl, BigDecimal pesoKg,
                            UUID proximoId, BarrilForm novoBarril, Boolean semProximo) {
    }

    /**
     * Resultado (ou prévia) da troca. {@code avaliacao}: NORMAL, ACIMA (desperdício acima do normal), PROBLEMA, SOBROU
     * (saiu mais copo do que o volume) ou RETIRADO.
     */
    public record Troca(UUID barrilId, int numero, String motivo, BigDecimal volumeMl, BigDecimal vendidoMl, BigDecimal movidoMl,
                        BigDecimal rendimento, BigDecimal desperdicioMl, BigDecimal perdaNormalMl, BigDecimal perdaExcessoMl,
                        BigDecimal custoDesperdicio, BigDecimal receitaPerdida, BigDecimal perdaPct, String avaliacao,
                        Integer proximoNumero) {
    }

    public record MedicaoForm(BigDecimal restanteMl, BigDecimal pesoKg) {
    }

    public record CascoForm(Boolean devolvido) {
    }

    /** Barril já trocado, para o histórico de rendimento. {@code avaliacao} como na {@link Troca} (SEM_META = trocado no sistema antigo). */
    public record BarrilFechado(UUID id, UUID choppId, String choppNome, int numero, BigDecimal volumeMl, BigDecimal vendidoMl,
                                BigDecimal custo, Instant abertoEm, Instant trocadoEm, String motivo, String observacao,
                                BigDecimal perdaPct, BigDecimal desperdicioMl, BigDecimal perdaNormalMl, BigDecimal perdaExcessoMl,
                                BigDecimal custoDesperdicio, BigDecimal receitaPerdida, BigDecimal rendimento, String avaliacao,
                                String encerradoPor, Instant cascoDevolvidoEm) {
    }

    public record HistoricoChopp(List<BarrilFechado> barris, int quantidade, BigDecimal compradoMl, BigDecimal vendidoMl,
                                 BigDecimal desperdicioMl, BigDecimal perdaNormalMl, BigDecimal perdaExcessoMl,
                                 BigDecimal custoDesperdicio, BigDecimal receitaPerdida, BigDecimal rendimentoMedio,
                                 int cascosPendentes) {
    }

    /** O que a última troca de um chopp fez (para desfazer). */
    public record TrocaRegistrada(UUID barrilId, int numero, String situacao, String motivo, UUID proximoId, String proximoEra,
                                  BigDecimal proximoVendidoMl, BigDecimal movidoMl, BigDecimal desperdicioMl, Instant trocadoEm) {
    }

    /** Gerenciar cozinha: o produto sai (COZINHA) ou não (BAR) na comanda separada da cozinha. */
    public record CentroCustoForm(String centroCusto) {
    }
}
