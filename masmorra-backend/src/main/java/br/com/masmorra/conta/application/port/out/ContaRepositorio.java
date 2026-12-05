package br.com.masmorra.conta.application.port.out;

import br.com.masmorra.conta.domain.model.Conta.Detalhe;
import br.com.masmorra.conta.domain.model.Conta.Item;
import br.com.masmorra.conta.domain.model.Conta.Precificado;
import br.com.masmorra.conta.domain.model.Conta.Resumo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContaRepositorio {

    List<Resumo> abertas(UUID bar);

    Optional<Detalhe> detalhe(UUID bar, UUID id);

    /** Trava a conta até o fim da transação (select ... for update): lançar, alterar, remover e fechar passam um de cada vez. */
    boolean bloquear(UUID bar, UUID id);

    void inserir(UUID bar, UUID id, String nome, String telefone, String cpf, String abertaPor);

    void atualizar(UUID bar, UUID id, String nome, String telefone, String cpf, long version);

    void excluir(UUID bar, UUID id);

    Optional<Precificado> precoProduto(UUID bar, UUID produtoId);

    Optional<Precificado> precoCombo(UUID bar, UUID comboId);

    /** Linha já existente do mesmo item com o mesmo preço (lançar de novo soma nela). */
    Optional<UUID> linhaIgual(UUID contaId, String tipo, UUID produtoId, UUID comboId, BigDecimal preco, String adicionais);

    void inserirItem(UUID contaId, UUID id, Precificado p, int quantidade, String usuario, String adicionais);

    void somarItem(UUID itemId, int delta);

    void removerItem(UUID itemId);

    Optional<Item> item(UUID contaId, UUID itemId);

    /** Marca a conta como FECHADA (com a venda) ou PERDA. Falha se ela não estiver mais aberta (fechamento duplo). */
    boolean encerrar(UUID bar, UUID id, String situacao, UUID vendaId, String usuario);

    void vincularVenda(UUID bar, UUID contaId, UUID vendaId);

    void inserirPerda(UUID bar, UUID tipoPerdaId, Item item, BigDecimal custoTotal, UUID contaId, String usuario);

    boolean tipoPerdaExiste(UUID bar, UUID tipoPerdaId);
}
