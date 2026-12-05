package br.com.masmorra.shared.infra.venda;

import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.venda.Pagamentos;
import br.com.masmorra.shared.domain.venda.RegistroVenda;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Component
class RegistroVendaJdbc extends JdbcSuporte implements RegistroVenda {

    RegistroVendaJdbc(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public long gravar(NovaVenda v) {
        Long numero = jdbc.sql("""
                        insert into venda.venda (id, bar_id, origem, turno_id, conta_id, subtotal, desconto, total, usuario_nome,
                                                 terminal, created_by, updated_by)
                        values (:id, :bar, :origem, :turno, :conta, :subtotal, :desconto, :total, :usuario, :terminal, :quem, :quem)
                        returning numero
                        """).params(p("id", v.id()).e("bar", v.barId()).e("origem", v.origem()).e("turno", v.turnoId())
                        .e("conta", v.contaId()).e("subtotal", v.subtotal()).e("desconto", v.desconto()).e("total", v.total())
                        .e("usuario", v.usuarioNome()).e("terminal", v.terminal()).e("quem", usuarioId()))
                .query(Long.class).single();
        for (ItemGravar i : v.itens()) {
            executar("""
                    insert into venda.venda_item (id, venda_id, tipo, produto_id, combo_id, nome, quantidade, preco_unitario,
                                                  subtotal, custo_unitario, centro_custo, adicionais)
                    values (:id, :venda, :tipo, :produto, :combo, :nome, :qtd, :preco, :subtotal, :custo, :centro, :adicionais)
                    """, p("id", Ids.novo()).e("venda", v.id()).e("tipo", i.tipo()).e("produto", i.produtoId()).e("combo", i.comboId())
                    .e("nome", i.nome()).e("qtd", i.quantidade()).e("preco", i.precoUnitario())
                    .e("subtotal", i.precoUnitario().multiply(BigDecimal.valueOf(i.quantidade()))).e("custo", i.custoUnitario())
                    .e("centro", i.centroCusto()).e("adicionais", i.adicionais()));
        }
        for (Pagamentos.Linha pg : v.pagamentos()) {
            executar("""
                    insert into venda.pagamento (id, venda_id, metodo, tipo_cartao, valor, valor_recebido, troco, transacao_ref)
                    values (:id, :venda, :metodo, :cartao, :valor, :recebido, :troco, :ref)
                    """, p("id", Ids.novo()).e("venda", v.id()).e("metodo", pg.metodo()).e("cartao", pg.tipoCartao())
                    .e("valor", pg.valor()).e("recebido", pg.valorRecebido()).e("troco", pg.troco()).e("ref", pg.transacaoRef()));
        }
        return numero == null ? 0 : numero;
    }

    @Override
    public Optional<UUID> turnoAberto(UUID barId) {
        return um("select id from caixa.turno where bar_id = :bar and situacao = 'ABERTO'", p("bar", barId), (rs, i) -> uuid(rs, "id"));
    }
}
