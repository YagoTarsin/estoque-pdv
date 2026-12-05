package br.com.masmorra.venda.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import br.com.masmorra.shared.domain.venda.Pagamentos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** PDV de balcão: catálogo com disponibilidade, venda (simples ou dividida) e cancelamento. */
public final class Venda {

    private Venda() {
    }

    // ---------------------------------------------------------------- catálogo do PDV
    public record CategoriaPdv(UUID id, String nome) {
    }

    /**
     * Card do PDV. {@code motivo} (quando indisponível): ESGOTADO, SEM CHOPP ou SEM INSUMO. O PDV mostra, mas não
     * deixa adicionar; o backend não bloqueia (o saldo pode estar errado; a contagem corrige).
     */
    public record ItemCatalogo(String tipo, UUID id, String nome, UUID categoriaId, BigDecimal precoVenda, String fotoKey,
                               String centroCusto, boolean disponivel, String motivo, Integer restam, List<AdicionalPdv> adicionais) {
    }

    /** Adicional que o item aceita (escolhido na hora de pôr no carrinho). */
    public record AdicionalPdv(UUID id, String nome, BigDecimal precoVenda) {
    }

    public record Catalogo(List<CategoriaPdv> categorias, List<ItemCatalogo> itens) {
    }

    /** Preço, nome e centro de custo vindos do cadastro (o preço nunca vem do cliente). */
    public record Precificado(String tipo, UUID produtoId, UUID comboId, String nome, BigDecimal preco, String centroCusto) {
    }

    // ---------------------------------------------------------------- venda
    /** {@code adicionais}: ids dos adicionais escolhidos (só para PRODUTO). */
    public record ItemPedido(String tipo, UUID produtoId, UUID comboId, Integer quantidade, List<UUID> adicionais) {
    }

    public record NovaVendaForm(List<ItemPedido> itens, BigDecimal desconto, List<Pagamentos.Entrada> pagamentos) {
    }

    public record ItemVendido(String tipo, UUID produtoId, UUID comboId, String nome, int quantidade, BigDecimal precoUnitario,
                              BigDecimal subtotal, String centroCusto, String adicionais) {
    }

    public record PagamentoVenda(String metodo, String tipoCartao, BigDecimal valor, BigDecimal valorRecebido, BigDecimal troco) {
    }

    public record Detalhe(UUID id, long numero, String origem, Instant realizadaEm, BigDecimal subtotal, BigDecimal desconto,
                          BigDecimal total, String situacao, String usuario, String terminal, String motivoCancelamento,
                          List<ItemVendido> itens, List<PagamentoVenda> pagamentos) {
        /** Soma dos trocos (só dinheiro). Vai no JSON: o PDV mostra o troco depois de confirmar a venda. */
        @JsonProperty("troco")
        public BigDecimal troco() {
            return pagamentos.stream().map(PagamentoVenda::troco).filter(t -> t != null).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /** Linha da lista "Últimas vendas" / "Vendas da noite". */
    public record Resumo(UUID id, long numero, Instant realizadaEm, String origem, BigDecimal total, BigDecimal desconto,
                         String metodos, String itens, String situacao, String usuario) {
    }

    public record CancelamentoForm(String motivo) {
    }
}
