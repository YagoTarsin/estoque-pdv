package br.com.masmorra.conta.adapter.out.persistence;

import br.com.masmorra.conta.application.port.out.ContaRepositorio;
import br.com.masmorra.conta.domain.model.Conta.Detalhe;
import br.com.masmorra.conta.domain.model.Conta.Item;
import br.com.masmorra.conta.domain.model.Conta.Precificado;
import br.com.masmorra.conta.domain.model.Conta.Resumo;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class ContaJdbcRepositorio extends JdbcSuporte implements ContaRepositorio {

    ContaJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public List<Resumo> abertas(UUID bar) {
        return lista("""
                select c.id, c.numero, c.cliente_nome, c.telefone, c.cpf, c.aberta_em, c.aberta_por, c.version,
                       coalesce(sum(i.quantidade * i.preco_unitario), 0) as total, coalesce(sum(i.quantidade), 0) as itens
                  from conta.conta c left join conta.conta_item i on i.conta_id = c.id
                 where c.bar_id = :bar and c.situacao = 'ABERTA' and c.deleted_at is null
                 group by c.id order by c.aberta_em desc
                """, p("bar", bar), (rs, i) -> new Resumo(uuid(rs, "id"), rs.getLong("numero"), rs.getString("cliente_nome"),
                rs.getString("telefone"), rs.getString("cpf"), instante(rs, "aberta_em"), rs.getString("aberta_por"),
                rs.getBigDecimal("total"), rs.getLong("itens"), rs.getLong("version")));
    }

    private static final RowMapper<Item> MAP_ITEM = (rs, i) -> new Item(uuid(rs, "id"), rs.getString("tipo"), uuid(rs, "produto_id"),
            uuid(rs, "combo_id"), rs.getString("nome"), rs.getInt("quantidade"), rs.getBigDecimal("preco_unitario"),
            rs.getBigDecimal("subtotal"), rs.getString("foto_key"), instante(rs, "lancado_em"), rs.getString("lancado_por"),
            rs.getString("adicionais"));

    private static final String ITEM = """
            select i.id, i.tipo, i.produto_id, i.combo_id, i.nome, i.quantidade, i.preco_unitario,
                   i.quantidade * i.preco_unitario as subtotal, coalesce(p.foto_key, k.foto_key) as foto_key, i.lancado_em, i.lancado_por,
                   i.adicionais
              from conta.conta_item i
              left join catalogo.produto p on p.id = i.produto_id
              left join catalogo.combo k on k.id = i.combo_id
             where i.conta_id = :conta
            """;

    @Override
    public boolean bloquear(UUID bar, UUID id) {
        return um("select id from conta.conta where id = :id and bar_id = :bar and deleted_at is null for update",
                p("id", id).e("bar", bar), (rs, i) -> uuid(rs, "id")).isPresent();
    }

    @Override
    public Optional<Detalhe> detalhe(UUID bar, UUID id) {
        return um("""
                select id, numero, cliente_nome, telefone, cpf, situacao, aberta_em, aberta_por, venda_id, version
                  from conta.conta where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", bar), (rs, i) -> {
            List<Item> itens = lista(ITEM + " order by i.lancado_em, i.id", p("conta", id), MAP_ITEM);
            BigDecimal total = itens.stream().map(Item::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            return new Detalhe(uuid(rs, "id"), rs.getLong("numero"), rs.getString("cliente_nome"), rs.getString("telefone"),
                    rs.getString("cpf"), rs.getString("situacao"), instante(rs, "aberta_em"), rs.getString("aberta_por"), total,
                    uuid(rs, "venda_id"), itens, rs.getLong("version"));
        });
    }

    @Override
    public void inserir(UUID bar, UUID id, String nome, String telefone, String cpf, String abertaPor) {
        executar("""
                insert into conta.conta (id, bar_id, cliente_nome, telefone, cpf, aberta_por, created_by, updated_by)
                values (:id, :bar, :nome, :tel, :cpf, :por, :quem, :quem)
                """, p("id", id).e("bar", bar).e("nome", nome).e("tel", telefone).e("cpf", cpf).e("por", abertaPor).e("quem", usuarioId()));
    }

    @Override
    public void atualizar(UUID bar, UUID id, String nome, String telefone, String cpf, long version) {
        executarComVersao("""
                update conta.conta set cliente_nome = :nome, telefone = :tel, cpf = :cpf, updated_at = now(), updated_by = :quem,
                       version = version + 1
                 where id = :id and bar_id = :bar and version = :version and situacao = 'ABERTA' and deleted_at is null
                """, p("id", id).e("bar", bar).e("nome", nome).e("tel", telefone).e("cpf", cpf).e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void excluir(UUID bar, UUID id) {
        executar("update conta.conta set deleted_at = now(), updated_by = :quem, version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar).e("quem", usuarioId()));
    }

    @Override
    public Optional<Precificado> precoProduto(UUID bar, UUID produtoId) {
        return um("""
                select id, nome, preco_venda, centro_custo from catalogo.produto
                 where id = :id and bar_id = :bar and deleted_at is null and tipo in ('PRODUTO', 'COMPOSTO')
                """, p("id", produtoId).e("bar", bar), (rs, i) -> new Precificado("PRODUTO", uuid(rs, "id"), null,
                rs.getString("nome"), rs.getBigDecimal("preco_venda"), rs.getString("centro_custo")));
    }

    @Override
    public Optional<Precificado> precoCombo(UUID bar, UUID comboId) {
        return um("""
                select k.id, k.nome, k.preco_venda, b.centro_custo from catalogo.combo k join catalogo.produto b on b.id = k.produto_base_id
                 where k.id = :id and k.bar_id = :bar and k.deleted_at is null
                """, p("id", comboId).e("bar", bar), (rs, i) -> new Precificado("COMBO", null, uuid(rs, "id"),
                rs.getString("nome"), rs.getBigDecimal("preco_venda"), rs.getString("centro_custo")));
    }

    @Override
    public Optional<UUID> linhaIgual(UUID contaId, String tipo, UUID produtoId, UUID comboId, BigDecimal preco, String adicionais) {
        return um("""
                select id from conta.conta_item
                 where conta_id = :c and tipo = :t and preco_unitario = :preco
                   and (produto_id = cast(:p as uuid) or combo_id = cast(:k as uuid))
                   and coalesce(adicionais, '') = coalesce(cast(:a as varchar), '')
                 order by lancado_em limit 1
                """, p("c", contaId).e("t", tipo).e("p", produtoId).e("k", comboId).e("preco", preco).e("a", adicionais),
                (rs, i) -> uuid(rs, "id"));
    }

    @Override
    public void inserirItem(UUID contaId, UUID id, Precificado pr, int quantidade, String usuario, String adicionais) {
        executar("""
                insert into conta.conta_item (id, conta_id, tipo, produto_id, combo_id, nome, quantidade, preco_unitario, lancado_por,
                                              created_by, adicionais)
                values (:id, :c, :t, :p, :k, :nome, :q, :preco, :usuario, :quem, :a)
                """, p("id", id).e("c", contaId).e("t", pr.tipo()).e("p", pr.produtoId()).e("k", pr.comboId()).e("nome", pr.nome())
                .e("q", quantidade).e("preco", pr.preco()).e("usuario", usuario).e("quem", usuarioId()).e("a", adicionais));
    }

    @Override
    public void somarItem(UUID itemId, int delta) {
        executar("update conta.conta_item set quantidade = quantidade + :d where id = :id", p("id", itemId).e("d", delta));
    }

    @Override
    public void removerItem(UUID itemId) {
        executar("delete from conta.conta_item where id = :id", p("id", itemId));
    }

    @Override
    public Optional<Item> item(UUID contaId, UUID itemId) {
        return um(ITEM + " and i.id = :id", p("conta", contaId).e("id", itemId), MAP_ITEM);
    }

    @Override
    public boolean encerrar(UUID bar, UUID id, String situacao, UUID vendaId, String usuario) {
        return executar("""
                update conta.conta set situacao = :s, venda_id = :v, fechada_em = now(), fechada_por = :u, updated_at = now(),
                       updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and situacao = 'ABERTA'
                """, p("id", id).e("bar", bar).e("s", situacao).e("v", vendaId).e("u", usuario).e("quem", usuarioId())) == 1;
    }

    @Override
    public void vincularVenda(UUID bar, UUID contaId, UUID vendaId) {
        executar("update conta.conta set venda_id = :v where id = :id and bar_id = :bar", p("id", contaId).e("bar", bar).e("v", vendaId));
    }

    @Override
    public void inserirPerda(UUID bar, UUID tipoPerdaId, Item item, BigDecimal custoTotal, UUID contaId, String usuario) {
        UUID produto = item.produtoId() != null ? item.produtoId()
                : um("select produto_base_id from catalogo.combo where id = :k", p("k", item.comboId()), (rs, i) -> uuid(rs, "produto_base_id")).orElse(null);
        executar("""
                insert into estoque.perda (id, bar_id, tipo_perda_id, produto_id, descricao, quantidade, unidade, custo_total,
                                           receita_potencial, origem, origem_id, usuario_nome, created_by)
                values (:id, :bar, :tipo, :produto, :desc, :qtd, 'UN', :custo, :receita, 'CONTA', :conta, :usuario, :quem)
                """, p("id", Ids.novo()).e("bar", bar).e("tipo", tipoPerdaId).e("produto", produto)
                .e("desc", ("Conta fechada como perda: " + item.nome()).substring(0, Math.min(200, ("Conta fechada como perda: " + item.nome()).length()))).e("qtd", item.quantidade()).e("custo", custoTotal)
                .e("receita", item.subtotal()).e("conta", contaId).e("usuario", usuario).e("quem", usuarioId()));
    }

    @Override
    public boolean tipoPerdaExiste(UUID bar, UUID tipoPerdaId) {
        return existe("select count(*) from estoque.tipo_perda where id = :id and bar_id = :bar and deleted_at is null",
                p("id", tipoPerdaId).e("bar", bar));
    }
}
