package br.com.masmorra.shared.domain.venda;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Grava uma venda (cabeçalho, itens e pagamentos). Usado pelo PDV e pelo fechamento de conta. */
public interface RegistroVenda {

    record ItemGravar(String tipo, UUID produtoId, UUID comboId, String nome, int quantidade, BigDecimal precoUnitario,
                      BigDecimal custoUnitario, String centroCusto) {
    }

    record NovaVenda(UUID id, UUID barId, String origem, UUID turnoId, UUID contaId, BigDecimal subtotal, BigDecimal desconto,
                     BigDecimal total, String usuarioNome, String terminal, List<ItemGravar> itens, List<Pagamentos.Linha> pagamentos) {
    }

    /** Devolve o número sequencial da venda (vai no comprovante). */
    long gravar(NovaVenda venda);

    /** Turno de caixa aberto do bar, se houver (a venda guarda em qual turno entrou). */
    java.util.Optional<UUID> turnoAberto(UUID barId);
}
