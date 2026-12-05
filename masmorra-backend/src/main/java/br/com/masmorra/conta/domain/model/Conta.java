package br.com.masmorra.conta.domain.model;

import br.com.masmorra.shared.domain.venda.Pagamentos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Contas (comandas): consumo em aberto de um cliente, fechado depois com pagamento (ou como perda). */
public final class Conta {

    private Conta() {
    }

    public record Resumo(UUID id, long numero, String clienteNome, String telefone, String cpf, Instant abertaEm,
                         String abertaPor, BigDecimal total, long itens, long version) {
    }

    /** {@code adicionais}: ids escolhidos separados por vírgula (o nome já traz o texto). */
    public record Item(UUID id, String tipo, UUID produtoId, UUID comboId, String nome, int quantidade, BigDecimal precoUnitario,
                       BigDecimal subtotal, String fotoKey, Instant lancadoEm, String lancadoPor, String adicionais) {
    }

    public record Detalhe(UUID id, long numero, String clienteNome, String telefone, String cpf, String situacao, Instant abertaEm,
                          String abertaPor, BigDecimal total, UUID vendaId, List<Item> itens, long version) {
    }

    public record ContaForm(String clienteNome, String telefone, String cpf, Long version) {
    }

    public record ItemLancamento(String tipo, UUID produtoId, UUID comboId, Integer quantidade, List<UUID> adicionais) {
    }

    public record LancamentoForm(List<ItemLancamento> itens) {
    }

    public record AlteracaoForm(Integer delta) {
    }

    public record FechamentoForm(BigDecimal desconto, List<Pagamentos.Entrada> pagamentos) {
    }

    public record PerdaForm(UUID tipoPerdaId) {
    }

    /** Fechamento: a venda gerada (número para o comprovante e troco). */
    public record Fechamento(UUID vendaId, long numeroVenda, BigDecimal total, BigDecimal troco) {
    }

    /** Preço e nome vindos do cadastro. */
    public record Precificado(String tipo, UUID produtoId, UUID comboId, String nome, BigDecimal preco, String centroCusto) {
    }
}
