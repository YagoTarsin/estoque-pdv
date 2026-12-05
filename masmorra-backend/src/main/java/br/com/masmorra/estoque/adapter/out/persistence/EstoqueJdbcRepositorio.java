package br.com.masmorra.estoque.adapter.out.persistence;

import br.com.masmorra.estoque.application.port.out.EstoqueRepositorio;
import br.com.masmorra.estoque.domain.model.Estoque.Barril;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilFechado;
import br.com.masmorra.estoque.domain.model.Estoque.Categoria;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.Combo;
import br.com.masmorra.estoque.domain.model.Estoque.Dose;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFicha;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Medicao;
import br.com.masmorra.estoque.domain.model.Estoque.Movimento;
import br.com.masmorra.estoque.domain.model.Estoque.Produto;
import br.com.masmorra.estoque.domain.model.Estoque.ResumoChopp;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.Estoque.TrocaRegistrada;
import br.com.masmorra.estoque.domain.model.RegrasChopp;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class EstoqueJdbcRepositorio extends JdbcSuporte implements EstoqueRepositorio {

    EstoqueJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    // ================================================================ categorias
    private static final String CATEGORIA = """
            select c.id, c.nome, c.ordem, c.ocultar_pdv, c.ocultar_estoque, c.version,
                   (select count(*) from catalogo.produto p where p.categoria_id = c.id and p.deleted_at is null)
                 + (select count(*) from catalogo.combo k where k.categoria_id = c.id and k.deleted_at is null) as itens
              from catalogo.categoria c
             where c.bar_id = :bar and c.deleted_at is null
            """;

    private static final RowMapper<Categoria> MAP_CATEGORIA = (rs, i) -> new Categoria(uuid(rs, "id"), rs.getString("nome"),
            rs.getInt("ordem"), rs.getBoolean("ocultar_pdv"), rs.getBoolean("ocultar_estoque"), rs.getLong("itens"), rs.getLong("version"));

    @Override
    public List<Categoria> categorias(UUID bar) {
        return lista(CATEGORIA + " order by c.ordem, lower(c.nome)", p("bar", bar), MAP_CATEGORIA);
    }

    @Override
    public Optional<Categoria> categoria(UUID bar, UUID id) {
        return um(CATEGORIA + " and c.id = :id", p("bar", bar).e("id", id), MAP_CATEGORIA);
    }

    @Override
    public boolean categoriaComNome(UUID bar, String nome, UUID ignorar) {
        return existe("""
                select count(*) from catalogo.categoria where bar_id = :bar and lower(nome) = lower(:nome) and deleted_at is null
                   and (cast(:ignorar as uuid) is null or id <> :ignorar)
                """, p("bar", bar).e("nome", nome).e("ignorar", ignorar));
    }

    @Override
    public void inserirCategoria(UUID bar, UUID id, String nome, int ordem, boolean ocultarPdv, boolean ocultarEstoque) {
        executar("""
                insert into catalogo.categoria (id, bar_id, nome, ordem, ocultar_pdv, ocultar_estoque, created_by, updated_by)
                values (:id, :bar, :nome, :ordem, :pdv, :est, :quem, :quem)
                """, p("id", id).e("bar", bar).e("nome", nome).e("ordem", ordem).e("pdv", ocultarPdv).e("est", ocultarEstoque)
                .e("quem", usuarioId()));
    }

    @Override
    public void atualizarCategoria(UUID bar, UUID id, String nome, int ordem, boolean ocultarPdv, boolean ocultarEstoque, long version) {
        executarComVersao("""
                update catalogo.categoria set nome = :nome, ordem = :ordem, ocultar_pdv = :pdv, ocultar_estoque = :est,
                       updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", bar).e("nome", nome).e("ordem", ordem).e("pdv", ocultarPdv).e("est", ocultarEstoque)
                .e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void excluirCategoria(UUID bar, UUID id) {
        executar("update catalogo.categoria set deleted_at = now(), updated_by = :quem, version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar).e("quem", usuarioId()));
    }

    // ================================================================ tipos de perda
    private static final RowMapper<TipoPerda> MAP_TIPO = (rs, i) -> new TipoPerda(uuid(rs, "id"), rs.getString("nome"),
            rs.getString("codigo_sistema"), rs.getBoolean("consumo_proprio"));

    private static final String TIPO = "select id, nome, codigo_sistema, consumo_proprio from estoque.tipo_perda where bar_id = :bar and deleted_at is null";

    @Override
    public List<TipoPerda> tiposPerda(UUID bar) {
        return lista(TIPO + " order by codigo_sistema nulls last, lower(nome)", p("bar", bar), MAP_TIPO);
    }

    @Override
    public Optional<TipoPerda> tipoPerda(UUID bar, UUID id) {
        return um(TIPO + " and id = :id", p("bar", bar).e("id", id), MAP_TIPO);
    }

    @Override
    public Optional<TipoPerda> tipoPerdaDoSistema(UUID bar, String codigo) {
        return um(TIPO + " and codigo_sistema = :c", p("bar", bar).e("c", codigo), MAP_TIPO);
    }

    @Override
    public boolean tipoPerdaComNome(UUID bar, String nome) {
        return existe("select count(*) from estoque.tipo_perda where bar_id = :bar and lower(nome) = lower(:nome) and deleted_at is null",
                p("bar", bar).e("nome", nome));
    }

    @Override
    public void inserirTipoPerda(UUID bar, UUID id, String nome, String codigoSistema, boolean consumoProprio) {
        executar("""
                insert into estoque.tipo_perda (id, bar_id, nome, codigo_sistema, consumo_proprio, created_by, updated_by)
                values (:id, :bar, :nome, :codigo, :consumo, :quem, :quem)
                """, p("id", id).e("bar", bar).e("nome", nome).e("codigo", codigoSistema).e("consumo", consumoProprio).e("quem", usuarioId()));
    }

    @Override
    public void excluirTipoPerda(UUID bar, UUID id) {
        executar("update estoque.tipo_perda set deleted_at = now(), version = version + 1 where id = :id and bar_id = :bar and codigo_sistema is null",
                p("id", id).e("bar", bar));
    }

    // ================================================================ produtos
    /** Custo do composto = soma (quantidade da ficha x custo do insumo). */
    private static final String PRODUTO = """
            select p.id, p.tipo, p.nome, p.categoria_id, c.nome as categoria_nome, p.unidade, p.preco_venda,
                   case when p.tipo = 'COMPOSTO'
                        then coalesce((select sum(f.quantidade * i.preco_custo) from catalogo.ficha_item f
                                         join catalogo.produto i on i.id = f.insumo_id where f.produto_id = p.id), 0)
                        else p.preco_custo end as custo,
                   p.quantidade, p.estoque_minimo, p.centro_custo, p.fornecedor, p.foto_key, p.version
              from catalogo.produto p
              left join catalogo.categoria c on c.id = p.categoria_id and c.deleted_at is null
             where p.bar_id = :bar and p.deleted_at is null
            """;

    private static final RowMapper<Produto> MAP_PRODUTO = (rs, i) -> {
        BigDecimal qtd = rs.getBigDecimal("quantidade");
        BigDecimal min = rs.getBigDecimal("estoque_minimo");
        String tipo = rs.getString("tipo");
        boolean baixo = !"COMPOSTO".equals(tipo) && min.signum() > 0 && qtd.compareTo(min) <= 0;
        return new Produto(uuid(rs, "id"), tipo, rs.getString("nome"), uuid(rs, "categoria_id"), rs.getString("categoria_nome"),
                rs.getString("unidade"), rs.getBigDecimal("preco_venda"), rs.getBigDecimal("custo"), qtd, min, baixo,
                rs.getString("centro_custo"), rs.getString("fornecedor"), rs.getString("foto_key"), rs.getLong("version"));
    };

    @Override
    public List<Produto> produtos(UUID bar, String busca, UUID categoriaId, Collection<String> tipos) {
        String sql = PRODUTO + """
                  and (cast(:busca as text) is null or lower(p.nome) like :busca or lower(coalesce(c.nome, '')) like :busca)
                  and (cast(:cat as uuid) is null or p.categoria_id = :cat)
                  and (cast(:tipos as text) is null or p.tipo = any(string_to_array(:tipos, ',')))
                 order by lower(p.nome)
                """;
        return lista(sql, p("bar", bar).e("busca", busca == null ? null : like(busca)).e("cat", categoriaId)
                .e("tipos", tipos.isEmpty() ? null : String.join(",", tipos)), MAP_PRODUTO);
    }

    @Override
    public Optional<Produto> produto(UUID bar, UUID id) {
        return um(PRODUTO + " and p.id = :id", p("bar", bar).e("id", id), MAP_PRODUTO);
    }

    @Override
    public List<ItemFicha> ficha(UUID produtoId) {
        return lista("""
                select f.insumo_id, i.nome, i.unidade, i.tipo, f.quantidade, f.quantidade * f.fator_correcao * i.preco_custo as custo,
                       f.fator_correcao
                  from catalogo.ficha_item f join catalogo.produto i on i.id = f.insumo_id
                 where f.produto_id = :p order by f.ordem, f.created_at
                """, p("p", produtoId), (rs, i) -> new ItemFicha(uuid(rs, "insumo_id"), rs.getString("nome"),
                rs.getString("unidade"), rs.getString("tipo"), rs.getBigDecimal("quantidade"), rs.getBigDecimal("custo"),
                rs.getBigDecimal("fator_correcao")));
    }

    @Override
    public boolean produtoComNome(UUID bar, String nome, UUID ignorar) {
        return existe("""
                select count(*) from catalogo.produto where bar_id = :bar and lower(nome) = lower(:nome) and deleted_at is null
                   and (cast(:ignorar as uuid) is null or id <> :ignorar)
                """, p("bar", bar).e("nome", nome).e("ignorar", ignorar));
    }

    @Override
    public void inserirProduto(UUID bar, UUID id, String tipo, String nome, UUID categoriaId, String unidade, BigDecimal precoVenda,
                               BigDecimal precoCusto, BigDecimal quantidade, BigDecimal estoqueMinimo, String centroCusto,
                               String fornecedor, String fotoKey) {
        executar("""
                insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade,
                                              estoque_minimo, centro_custo, fornecedor, foto_key, created_by, updated_by)
                values (:id, :bar, :cat, :tipo, :nome, :un, :venda, :custo, :qtd, :min, :centro, :forn, :foto, :quem, :quem)
                """, p("id", id).e("bar", bar).e("cat", categoriaId).e("tipo", tipo).e("nome", nome).e("un", unidade)
                .e("venda", precoVenda).e("custo", precoCusto).e("qtd", quantidade).e("min", estoqueMinimo).e("centro", centroCusto)
                .e("forn", fornecedor).e("foto", fotoKey).e("quem", usuarioId()));
    }

    @Override
    public void atualizarProduto(UUID bar, UUID id, String nome, UUID categoriaId, String unidade, BigDecimal precoVenda,
                                 BigDecimal precoCusto, BigDecimal estoqueMinimo, String centroCusto, String fornecedor,
                                 String fotoKey, long version) {
        executarComVersao("""
                update catalogo.produto set nome = :nome, categoria_id = :cat, unidade = :un, preco_venda = :venda,
                       preco_custo = :custo, estoque_minimo = :min, centro_custo = :centro, fornecedor = :forn, foto_key = :foto,
                       updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", bar).e("nome", nome).e("cat", categoriaId).e("un", unidade).e("venda", precoVenda)
                .e("custo", precoCusto).e("min", estoqueMinimo).e("centro", centroCusto).e("forn", fornecedor).e("foto", fotoKey)
                .e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void gravarFicha(UUID produtoId, List<ItemFichaForm> itens) {
        executar("delete from catalogo.ficha_item where produto_id = :p", p("p", produtoId));
        int ordem = 0;
        for (ItemFichaForm i : itens) {
            executar("""
                    insert into catalogo.ficha_item (id, produto_id, insumo_id, quantidade, ordem, created_by, fator_correcao)
                    values (:id, :p, :i, :q, :o, :quem, :f)
                    """, p("id", Ids.novo()).e("p", produtoId).e("i", i.insumoId()).e("q", i.quantidade()).e("o", ordem++)
                    .e("quem", usuarioId()).e("f", i.fator() == null ? BigDecimal.ONE : i.fator()));
        }
    }

    @Override
    public List<String> usos(UUID bar, UUID produtoId) {
        return jdbc.sql("""
                        select 'ficha técnica de ' || p.nome from catalogo.ficha_item f join catalogo.produto p on p.id = f.produto_id
                         where f.insumo_id = :id and p.deleted_at is null
                        union all
                        select 'combo ' || k.nome from catalogo.combo k where k.produto_base_id = :id and k.deleted_at is null
                        """).params(p("id", produtoId)).query(String.class).list();
    }

    @Override
    public void atualizarCentroCusto(UUID bar, UUID id, String centroCusto) {
        executar("""
                update catalogo.produto set centro_custo = :c, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", bar).e("c", centroCusto).e("quem", usuarioId()));
    }

    @Override
    public void atualizarDose(UUID bar, UUID doseId, String nome, UUID categoriaId, BigDecimal precoVenda) {
        executar("""
                update catalogo.produto set nome = :n, categoria_id = :cat, preco_venda = :pv, updated_at = now(), updated_by = :quem,
                       version = version + 1
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", doseId).e("bar", bar).e("n", nome).e("cat", categoriaId).e("pv", precoVenda).e("quem", usuarioId()));
    }

    @Override
    public void definirCustoMl(UUID bar, UUID choppId, BigDecimal custoMl) {
        executar("""
                update catalogo.produto set preco_custo = :c, updated_at = now(), updated_by = :quem
                 where id = :id and bar_id = :bar and tipo = 'CHOPP' and deleted_at is null
                """, p("id", choppId).e("bar", bar).e("c", custoMl).e("quem", usuarioId()));
    }

    @Override
    public void excluirProduto(UUID bar, UUID id) {
        executar("update catalogo.produto set deleted_at = now(), updated_by = :quem, version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar).e("quem", usuarioId()));
    }

    @Override
    public BigDecimal movimentar(UUID bar, UUID produtoId, String tipo, BigDecimal delta, BigDecimal novoCusto, UUID referencia,
                                 String observacao, String usuario) {
        BigDecimal saldo = jdbc.sql("""
                        update catalogo.produto set quantidade = quantidade + :delta,
                               preco_custo = coalesce(cast(:custo as numeric), preco_custo), updated_at = now(), updated_by = :quem
                         where id = :id and bar_id = :bar returning quantidade
                        """).params(p("id", produtoId).e("bar", bar).e("delta", delta).e("custo", novoCusto).e("quem", usuarioId()))
                .query(BigDecimal.class).single();
        executar("""
                insert into estoque.movimento (id, bar_id, produto_id, tipo, quantidade, custo_unitario, saldo_apos, referencia_id,
                                               observacao, usuario_nome, created_by)
                values (:id, :bar, :produto, :tipo, :qtd,
                        (select preco_custo from catalogo.produto where id = :produto), :saldo, :ref, :obs, :usuario, :quem)
                """, p("id", Ids.novo()).e("bar", bar).e("produto", produtoId).e("tipo", tipo).e("qtd", delta).e("saldo", saldo)
                .e("ref", referencia).e("obs", observacao).e("usuario", usuario).e("quem", usuarioId()));
        return saldo;
    }

    @Override
    public void inserirPerda(UUID bar, UUID id, UUID tipoPerdaId, UUID produtoId, String descricao, BigDecimal quantidade,
                             String unidade, BigDecimal custoTotal, BigDecimal receitaPotencial, String origem, UUID origemId,
                             String usuario) {
        executar("""
                insert into estoque.perda (id, bar_id, tipo_perda_id, produto_id, descricao, quantidade, unidade, custo_total,
                                           receita_potencial, origem, origem_id, usuario_nome, created_by)
                values (:id, :bar, :tipo, :produto, :desc, :qtd, :un, :custo, :receita, :origem, :origemId, :usuario, :quem)
                """, p("id", id).e("bar", bar).e("tipo", tipoPerdaId).e("produto", produtoId).e("desc", descricao).e("qtd", quantidade)
                .e("un", unidade).e("custo", custoTotal).e("receita", receitaPotencial).e("origem", origem).e("origemId", origemId)
                .e("usuario", usuario).e("quem", usuarioId()));
    }

    @Override
    public void inserirContagem(UUID bar, UUID id, int itens, int faltas, int sobras, BigDecimal custoFaltas, String usuario) {
        executar("""
                insert into estoque.contagem (id, bar_id, itens, faltas, sobras, custo_faltas, usuario_nome, created_by)
                values (:id, :bar, :itens, :faltas, :sobras, :custo, :usuario, :quem)
                """, p("id", id).e("bar", bar).e("itens", itens).e("faltas", faltas).e("sobras", sobras).e("custo", custoFaltas)
                .e("usuario", usuario).e("quem", usuarioId()));
    }

    @Override
    public void resumirContagem(UUID id, int itens, int faltas, int sobras, BigDecimal custoFaltas) {
        executar("update estoque.contagem set itens = :i, faltas = :f, sobras = :s, custo_faltas = :c where id = :id",
                p("id", id).e("i", itens).e("f", faltas).e("s", sobras).e("c", custoFaltas));
    }

    @Override
    public void inserirItemContagem(UUID contagemId, UUID produtoId, BigDecimal sistema, BigDecimal contado) {
        executar("""
                insert into estoque.contagem_item (id, contagem_id, produto_id, sistema, contado, diferenca)
                values (:id, :c, :p, :s, :ct, :ct - :s)
                """, p("id", Ids.novo()).e("c", contagemId).e("p", produtoId).e("s", sistema).e("ct", contado));
    }

    @Override
    public List<Movimento> movimentos(UUID bar, UUID produtoId, int limite) {
        return lista("""
                select id, tipo, quantidade, saldo_apos, observacao, ocorrido_em, usuario_nome from estoque.movimento
                 where bar_id = :bar and produto_id = :p order by ocorrido_em desc limit :lim
                """, p("bar", bar).e("p", produtoId).e("lim", limite), (rs, i) -> new Movimento(uuid(rs, "id"), rs.getString("tipo"),
                rs.getBigDecimal("quantidade"), rs.getBigDecimal("saldo_apos"), rs.getString("observacao"),
                instante(rs, "ocorrido_em"), rs.getString("usuario_nome")));
    }

    // ================================================================ combos
    private static final String COMBO = """
            select k.id, k.nome, k.categoria_id, c.nome as categoria_nome, k.preco_venda, k.produto_base_id,
                   b.nome as base_nome, k.quantidade_base, b.preco_custo * k.quantidade_base as custo, k.foto_key, k.version
              from catalogo.combo k
              join catalogo.produto b on b.id = k.produto_base_id
              left join catalogo.categoria c on c.id = k.categoria_id and c.deleted_at is null
             where k.bar_id = :bar and k.deleted_at is null
            """;

    private static final RowMapper<Combo> MAP_COMBO = (rs, i) -> new Combo(uuid(rs, "id"), rs.getString("nome"),
            uuid(rs, "categoria_id"), rs.getString("categoria_nome"), rs.getBigDecimal("preco_venda"), uuid(rs, "produto_base_id"),
            rs.getString("base_nome"), rs.getInt("quantidade_base"), rs.getBigDecimal("custo"), rs.getString("foto_key"),
            rs.getLong("version"));

    @Override
    public List<Combo> combos(UUID bar) {
        return lista(COMBO + " order by lower(k.nome)", p("bar", bar), MAP_COMBO);
    }

    @Override
    public Optional<Combo> combo(UUID bar, UUID id) {
        return um(COMBO + " and k.id = :id", p("bar", bar).e("id", id), MAP_COMBO);
    }

    @Override
    public boolean comboComNome(UUID bar, String nome, UUID ignorar) {
        return existe("""
                select count(*) from catalogo.combo where bar_id = :bar and lower(nome) = lower(:nome) and deleted_at is null
                   and (cast(:ignorar as uuid) is null or id <> :ignorar)
                """, p("bar", bar).e("nome", nome).e("ignorar", ignorar));
    }

    @Override
    public void inserirCombo(UUID bar, UUID id, String nome, UUID categoriaId, BigDecimal preco, UUID base, int quantidade, String fotoKey) {
        executar("""
                insert into catalogo.combo (id, bar_id, categoria_id, nome, preco_venda, produto_base_id, quantidade_base, foto_key,
                                            created_by, updated_by)
                values (:id, :bar, :cat, :nome, :preco, :base, :qtd, :foto, :quem, :quem)
                """, p("id", id).e("bar", bar).e("cat", categoriaId).e("nome", nome).e("preco", preco).e("base", base).e("qtd", quantidade)
                .e("foto", fotoKey).e("quem", usuarioId()));
    }

    @Override
    public void atualizarCombo(UUID bar, UUID id, String nome, UUID categoriaId, BigDecimal preco, UUID base, int quantidade,
                               String fotoKey, long version) {
        executarComVersao("""
                update catalogo.combo set nome = :nome, categoria_id = :cat, preco_venda = :preco, produto_base_id = :base,
                       quantidade_base = :qtd, foto_key = :foto, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", bar).e("cat", categoriaId).e("nome", nome).e("preco", preco).e("base", base).e("qtd", quantidade)
                .e("foto", fotoKey).e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void excluirCombo(UUID bar, UUID id) {
        executar("update catalogo.combo set deleted_at = now(), version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar));
    }

    // ================================================================ chopp
    private static final String CHOPP = """
            select p.id, p.nome, p.categoria_id, c.nome as categoria_nome, p.quantidade, p.preco_custo, p.estoque_minimo,
                   p.fornecedor, p.foto_key, p.chopp_perda_pct, p.chopp_barril_ml, p.chopp_barril_custo, p.chopp_tara_kg, p.version
              from catalogo.produto p left join catalogo.categoria c on c.id = p.categoria_id and c.deleted_at is null
             where p.bar_id = :bar and p.tipo = 'CHOPP' and p.deleted_at is null
            """;

    /** Linha do chopp, antes de juntar copos, barris e resumo. */
    private record LinhaChopp(UUID id, String nome, UUID categoriaId, String categoriaNome, BigDecimal quantidade, BigDecimal custoMl,
                              BigDecimal estoqueMinimo, String fornecedor, String fotoKey, BigDecimal perdaPct, BigDecimal barrilMl,
                              BigDecimal barrilCusto, BigDecimal taraKg, long version) {
    }

    private static final RowMapper<LinhaChopp> MAP_CHOPP = (rs, i) -> {
        BigDecimal custoMl = rs.getBigDecimal("preco_custo");
        BigDecimal barrilMl = rs.getBigDecimal("chopp_barril_ml") != null ? rs.getBigDecimal("chopp_barril_ml") : RegrasChopp.BARRIL_PADRAO_ML;
        BigDecimal barrilCusto = rs.getBigDecimal("chopp_barril_custo") != null ? rs.getBigDecimal("chopp_barril_custo")
                : RegrasChopp.dinheiro(custoMl.multiply(barrilMl));
        return new LinhaChopp(uuid(rs, "id"), rs.getString("nome"), uuid(rs, "categoria_id"), rs.getString("categoria_nome"),
                rs.getBigDecimal("quantidade"), custoMl, rs.getBigDecimal("estoque_minimo"), rs.getString("fornecedor"),
                rs.getString("foto_key"), RegrasChopp.pct(rs.getBigDecimal("chopp_perda_pct")), barrilMl, barrilCusto,
                rs.getBigDecimal("chopp_tara_kg"), rs.getLong("version"));
    };

    private Chopp completar(LinhaChopp c) {
        List<Barril> barris = barrisAtivos(c.id(), c.perdaPct());
        // rendimento dos últimos 5 barris que secaram (os com problema distorceriam o custo do copo)
        BigDecimal[] rend = um("""
                select coalesce(sum(vendido_ml), 0), coalesce(sum(volume_ml), 0), count(*) from (
                    select vendido_ml, volume_ml from estoque.barril
                     where produto_id = :c and situacao = 'ESGOTADO' and motivo_fim = 'SECOU' and perda_pct is not null
                     order by trocado_em desc nulls last limit 5) x
                """, p("c", c.id()), (rs, i) -> new BigDecimal[]{rs.getBigDecimal(1), rs.getBigDecimal(2), rs.getBigDecimal(3)}).orElseThrow();
        BigDecimal medio = RegrasChopp.rendimento(rend[0], rend[1]);
        BigDecimal base = RegrasChopp.rendimentoBase(medio, c.perdaPct());
        List<Dose> doses = lista("""
                select p.id, p.nome, p.categoria_id, f.quantidade as ml, p.preco_venda
                  from catalogo.ficha_item f
                  join catalogo.produto p on p.id = f.produto_id and p.deleted_at is null
                 where f.insumo_id = :c order by f.quantidade, p.nome
                """, p("c", c.id()), (rs, i) -> {
            BigDecimal ml = rs.getBigDecimal("ml");
            return new Dose(uuid(rs, "id"), rs.getString("nome"), uuid(rs, "categoria_id"), ml, rs.getBigDecimal("preco_venda"),
                    RegrasChopp.dinheiro(ml.multiply(c.custoMl())), RegrasChopp.custoReal(ml, c.custoMl(), base));
        });
        Barril torneira = barris.stream().filter(b -> "NA_TORNEIRA".equals(b.situacao())).findFirst().orElse(null);
        BigDecimal disponivel = barris.stream().map(Barril::estimadoMl).reduce(BigDecimal.ZERO, BigDecimal::add);
        Optional<TrocaRegistrada> ultima = ultimaTroca(c.id());
        boolean podeDesfazer = ultima.filter(t -> t.trocadoEm() != null
                        && t.trocadoEm().isAfter(java.time.Instant.now().minus(java.time.Duration.ofDays(2))))
                .map(t -> t.proximoId() == null ? torneira == null : torneira != null && torneira.id().equals(t.proximoId()))
                .orElse(false);
        boolean baixo = c.estoqueMinimo() != null && c.estoqueMinimo().signum() > 0 && c.quantidade().compareTo(c.estoqueMinimo()) <= 0;
        ResumoChopp resumo = new ResumoChopp(torneira == null ? null : torneira.id(),
                torneira != null && torneira.vendidoMl().compareTo(torneira.volumeMl()) > 0, RegrasChopp.ml(disponivel),
                (int) barris.stream().filter(b -> !"NA_TORNEIRA".equals(b.situacao())).count(), medio, rend[2].intValue(), base,
                podeDesfazer, ultima.map(TrocaRegistrada::trocadoEm).orElse(null), baixo);
        return new Chopp(c.id(), c.nome(), c.categoriaId(), c.categoriaNome(), c.quantidade(), c.custoMl(), c.estoqueMinimo(),
                c.fornecedor(), c.fotoKey(), c.perdaPct(), c.barrilMl(), c.barrilCusto(), c.taraKg(), doses, barris, resumo, c.version());
    }

    @Override
    public List<Chopp> chopps(UUID bar) {
        return lista(CHOPP + " order by lower(p.nome)", p("bar", bar), MAP_CHOPP).stream().map(this::completar).toList();
    }

    @Override
    public Optional<Chopp> chopp(UUID bar, UUID id) {
        return um(CHOPP + " and p.id = :id", p("bar", bar).e("id", id), MAP_CHOPP).map(this::completar);
    }

    @Override
    public void gravarConfigChopp(UUID bar, UUID id, BigDecimal perdaPct, BigDecimal barrilMl, BigDecimal barrilCusto, BigDecimal taraKg) {
        executar("""
                update catalogo.produto set chopp_perda_pct = :pct, chopp_barril_ml = :ml, chopp_barril_custo = :custo,
                       chopp_tara_kg = cast(:tara as numeric), updated_at = now(), updated_by = :quem
                 where id = :id and bar_id = :bar and tipo = 'CHOPP'
                """, p("id", id).e("bar", bar).e("pct", perdaPct).e("ml", barrilMl).e("custo", barrilCusto).e("tara", taraKg)
                .e("quem", usuarioId()));
    }

    @Override
    public void travarChopp(UUID bar, UUID id) {
        lista("select id from catalogo.produto where id = :id and bar_id = :bar for update", p("id", id).e("bar", bar),
                (rs, i) -> uuid(rs, "id"));
    }

    private static final String BARRIL = """
            select b.id, b.numero, b.volume_ml, b.vendido_ml, b.custo, b.situacao, b.aberto_em,
                   m.id as m_id, m.medido_em, m.restante_ml as m_restante, m.vendido_ml as m_vendido, m.peso_kg, m.usuario_nome as m_usuario,
                   coalesce(p.chopp_perda_pct, 8) as pct
              from estoque.barril b
              join catalogo.produto p on p.id = b.produto_id
              left join lateral (select x.* from estoque.barril_medicao x where x.barril_id = b.id order by x.medido_em desc limit 1) m on true
             where b.situacao <> 'ESGOTADO'
            """;

    private static final RowMapper<Barril> MAP_BARRIL = (rs, i) -> {
        BigDecimal vol = rs.getBigDecimal("volume_ml");
        BigDecimal vend = rs.getBigDecimal("vendido_ml");
        BigDecimal pct = rs.getBigDecimal("pct");
        Medicao med = null;
        if (rs.getObject("m_id") != null) {
            BigDecimal restante = rs.getBigDecimal("m_restante");
            BigDecimal vendidoMed = rs.getBigDecimal("m_vendido");
            BigDecimal[] parcial = RegrasChopp.parcial(vol, restante, vendidoMed);
            med = new Medicao(uuid(rs, "m_id"), instante(rs, "medido_em"), restante, vendidoMed, rs.getBigDecimal("peso_kg"),
                    rs.getString("m_usuario"), parcial[0], parcial[1], parcial[2]);
        }
        return new Barril(uuid(rs, "id"), rs.getInt("numero"), vol, vend, vol.subtract(vend).max(BigDecimal.ZERO),
                RegrasChopp.estimado(vol, vend, pct, med == null ? null : med.restanteMl(), med == null ? null : med.vendidoMl()),
                rs.getBigDecimal("custo"), rs.getString("situacao"), instante(rs, "aberto_em"), med);
    };

    private List<Barril> barrisAtivos(UUID choppId, BigDecimal pct) {
        return lista(BARRIL + """
                 and b.produto_id = :c
                 order by case b.situacao when 'NA_TORNEIRA' then 0 when 'RESERVA' then 1 else 2 end, b.numero
                """, p("c", choppId), MAP_BARRIL);
    }

    @Override
    public Optional<Barril> barrilAtivo(UUID choppId, UUID barrilId) {
        return um(BARRIL + " and b.produto_id = :c and b.id = :id", p("c", choppId).e("id", barrilId), MAP_BARRIL);
    }

    @Override
    public Optional<Barril> barrilDoBar(UUID bar, UUID barrilId, UUID[] choppId) {
        Optional<UUID> dono = um("select produto_id from estoque.barril where id = :id and bar_id = :bar", p("id", barrilId).e("bar", bar),
                (rs, i) -> uuid(rs, "produto_id"));
        if (dono.isEmpty()) return Optional.empty();
        choppId[0] = dono.get();
        return barrilAtivo(dono.get(), barrilId);
    }

    @Override
    public Optional<Barril> torneira(UUID choppId) {
        return um(BARRIL + " and b.produto_id = :c and b.situacao = 'NA_TORNEIRA'", p("c", choppId), MAP_BARRIL);
    }

    @Override
    public Optional<Barril> proximoDaFila(UUID choppId) {
        return um(BARRIL + """
                 and b.produto_id = :c and b.situacao in ('RESERVA', 'CHEIO')
                 order by case b.situacao when 'RESERVA' then 0 else 1 end, b.numero, b.created_at limit 1
                """, p("c", choppId), MAP_BARRIL);
    }

    @Override
    public int proximoNumeroBarril(UUID choppId) {
        return (int) contar("select coalesce(max(numero), 0) + 1 from estoque.barril where produto_id = :c", p("c", choppId));
    }

    @Override
    public boolean numeroBarrilEmUso(UUID choppId, int numero) {
        return existe("select count(*) from estoque.barril where produto_id = :c and numero = :n and situacao <> 'ESGOTADO'",
                p("c", choppId).e("n", numero));
    }

    @Override
    public void inserirBarril(UUID bar, UUID id, UUID choppId, int numero, BigDecimal volume, BigDecimal custo, String situacao) {
        executar("""
                insert into estoque.barril (id, bar_id, produto_id, numero, volume_ml, custo, situacao, aberto_em, created_by, updated_by)
                values (:id, :bar, :c, :n, :vol, :custo, :sit, case when cast(:sit as varchar) = 'NA_TORNEIRA' then now() end, :quem, :quem)
                """, p("id", id).e("bar", bar).e("c", choppId).e("n", numero).e("vol", volume).e("custo", custo).e("sit", situacao)
                .e("quem", usuarioId()));
    }

    @Override
    public void apagarBarril(UUID id) {
        executar("delete from estoque.barril where id = :id and situacao = 'CHEIO' and vendido_ml = 0", p("id", id));
    }

    @Override
    public void somarVendido(UUID barrilId, BigDecimal deltaMl) {
        executar("""
                update estoque.barril set vendido_ml = greatest(0, vendido_ml + :d), updated_at = now(), version = version + 1
                 where id = :id
                """, p("id", barrilId).e("d", deltaMl));
    }

    @Override
    public BigDecimal consumoDepois(UUID choppId, java.time.Instant desde) {
        return jdbc.sql("""
                        select coalesce(-sum(quantidade), 0) from estoque.movimento
                         where produto_id = :c and tipo in ('VENDA', 'CONTA', 'DEVOLUCAO', 'CANCELAMENTO') and ocorrido_em > :desde
                        """).params(p("c", choppId).e("desde", desde)).query(BigDecimal.class).single();
    }

    @Override
    public void fecharBarril(UUID id, String motivo, String observacao, java.time.Instant trocadoEm, BigDecimal perdaPct,
                             BigDecimal desperdicio, BigDecimal normal, BigDecimal excesso, BigDecimal custoDesperdicio, String usuario,
                             UUID proximoId, String proximoEra, BigDecimal proximoVendido, BigDecimal movido) {
        executar("""
                update estoque.barril
                   set situacao = 'ESGOTADO', esgotado_em = :quando, trocado_em = :quando, motivo_fim = :motivo, observacao_fim = :obs,
                       perda_pct = :pct, desperdicio_ml = :desp, perda_normal_ml = :normal, perda_excesso_ml = :excesso,
                       custo_desperdicio = :custo, encerrado_por = :usuario, troca_proximo_id = cast(:prox as uuid),
                       troca_proximo_era = :era, troca_proximo_vendido_ml = :pv, troca_movido_ml = :movido,
                       updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id
                """, p("id", id).e("pv", proximoVendido).e("quando", trocadoEm).e("motivo", motivo).e("obs", observacao).e("pct", perdaPct).e("desp", desperdicio)
                .e("normal", normal).e("excesso", excesso).e("custo", custoDesperdicio).e("usuario", usuario).e("prox", proximoId)
                .e("era", proximoEra).e("movido", movido).e("quem", usuarioId()));
    }

    @Override
    public void retirarBarril(UUID id, java.time.Instant trocadoEm, String usuario, UUID proximoId, String proximoEra,
                              BigDecimal proximoVendido, BigDecimal movido) {
        executar("""
                update estoque.barril
                   set situacao = 'RESERVA', motivo_fim = 'RETIRADO', trocado_em = :quando, encerrado_por = :usuario,
                       troca_proximo_id = cast(:prox as uuid), troca_proximo_era = :era, troca_proximo_vendido_ml = :pv,
                       troca_movido_ml = :movido, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id
                """, p("id", id).e("pv", proximoVendido).e("quando", trocadoEm).e("usuario", usuario).e("prox", proximoId).e("era", proximoEra)
                .e("movido", movido).e("quem", usuarioId()));
    }

    @Override
    public void colocarNaTorneira(UUID id, java.time.Instant quando) {
        executar("""
                update estoque.barril
                   set situacao = 'NA_TORNEIRA', aberto_em = coalesce(aberto_em, :quando), motivo_fim = null, observacao_fim = null,
                       trocado_em = null, encerrado_por = null, troca_proximo_id = null, troca_proximo_era = null, troca_movido_ml = null,
                       troca_proximo_vendido_ml = null, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id
                """, p("id", id).e("quando", quando).e("quem", usuarioId()));
    }

    @Override
    public Optional<TrocaRegistrada> ultimaTroca(UUID choppId) {
        return um("""
                select id, numero, situacao, motivo_fim, troca_proximo_id, troca_proximo_era, troca_proximo_vendido_ml, troca_movido_ml,
                       desperdicio_ml, trocado_em
                  from estoque.barril
                 where produto_id = :c and trocado_em is not null and motivo_fim is not null and situacao in ('ESGOTADO', 'RESERVA')
                 order by trocado_em desc, updated_at desc limit 1
                """, p("c", choppId), (rs, i) -> new TrocaRegistrada(uuid(rs, "id"), rs.getInt("numero"), rs.getString("situacao"),
                rs.getString("motivo_fim"), uuid(rs, "troca_proximo_id"), rs.getString("troca_proximo_era"),
                rs.getBigDecimal("troca_proximo_vendido_ml"), rs.getBigDecimal("troca_movido_ml"), rs.getBigDecimal("desperdicio_ml"), instante(rs, "trocado_em")));
    }

    @Override
    public void reabrirBarril(UUID id) {
        executar("""
                update estoque.barril
                   set situacao = 'NA_TORNEIRA', esgotado_em = null, motivo_fim = null, observacao_fim = null, perda_pct = null,
                       desperdicio_ml = null, perda_normal_ml = null, perda_excesso_ml = null, custo_desperdicio = null,
                       encerrado_por = null, trocado_em = null, troca_proximo_id = null, troca_proximo_era = null,
                       troca_movido_ml = null, troca_proximo_vendido_ml = null, updated_at = now(), updated_by = :quem,
                       version = version + 1
                 where id = :id
                """, p("id", id).e("quem", usuarioId()));
    }

    @Override
    public void voltarParaFila(UUID id, String situacao) {
        executar("""
                update estoque.barril
                   set situacao = :sit, aberto_em = case when cast(:sit as varchar) = 'CHEIO' then null else aberto_em end,
                       updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id
                """, p("id", id).e("sit", situacao).e("quem", usuarioId()));
    }

    @Override
    public List<BigDecimal> perdasDoBarril(UUID barrilId) {
        return lista("select quantidade from estoque.perda where origem = 'BARRIL' and origem_id = :id", p("id", barrilId),
                (rs, i) -> rs.getBigDecimal(1));
    }

    @Override
    public void apagarPerdasDoBarril(UUID barrilId) {
        executar("delete from estoque.perda where origem = 'BARRIL' and origem_id = :id", p("id", barrilId));
    }

    @Override
    public void inserirMedicao(UUID bar, UUID id, UUID barrilId, BigDecimal restante, BigDecimal vendido, BigDecimal pesoKg, String usuario) {
        executar("""
                insert into estoque.barril_medicao (id, bar_id, barril_id, restante_ml, vendido_ml, peso_kg, usuario_nome, created_by)
                values (:id, :bar, :b, :r, :v, cast(:peso as numeric), :usuario, :quem)
                """, p("id", id).e("bar", bar).e("b", barrilId).e("r", restante).e("v", vendido).e("peso", pesoKg).e("usuario", usuario)
                .e("quem", usuarioId()));
    }

    @Override
    public void marcarCasco(UUID bar, UUID barrilId, boolean devolvido) {
        executar("""
                update estoque.barril set casco_devolvido_em = case when :dev then now() end, updated_at = now(), updated_by = :quem
                 where id = :id and bar_id = :bar and situacao = 'ESGOTADO'
                """, p("id", barrilId).e("bar", bar).e("dev", devolvido).e("quem", usuarioId()));
    }

    @Override
    public List<BarrilFechado> historicoChopp(UUID bar, java.time.Instant de, java.time.Instant ate, UUID choppId) {
        return lista("""
                select b.id, b.produto_id, p.nome as chopp_nome, b.numero, b.volume_ml, b.vendido_ml, b.custo, b.aberto_em,
                       coalesce(b.trocado_em, b.esgotado_em) as trocado_em, b.motivo_fim, b.observacao_fim, b.perda_pct,
                       b.desperdicio_ml, b.perda_normal_ml, b.perda_excesso_ml, b.custo_desperdicio, b.encerrado_por, b.casco_devolvido_em,
                       (select coalesce(sum(pe.receita_potencial), 0) from estoque.perda pe
                         where pe.origem = 'BARRIL' and pe.origem_id = b.id) as receita
                  from estoque.barril b join catalogo.produto p on p.id = b.produto_id
                 where b.bar_id = :bar and b.situacao = 'ESGOTADO'
                   and coalesce(b.trocado_em, b.esgotado_em) >= :de and coalesce(b.trocado_em, b.esgotado_em) < :ate
                   and (cast(:chopp as uuid) is null or b.produto_id = cast(:chopp as uuid))
                 order by coalesce(b.trocado_em, b.esgotado_em) desc, p.nome
                """, p("bar", bar).e("de", de).e("ate", ate).e("chopp", choppId), (rs, i) -> {
            BigDecimal vol = rs.getBigDecimal("volume_ml");
            BigDecimal desp = rs.getBigDecimal("desperdicio_ml");
            BigDecimal pct = rs.getBigDecimal("perda_pct");
            BigDecimal excesso = rs.getBigDecimal("perda_excesso_ml");
            String motivo = rs.getString("motivo_fim");
            return new BarrilFechado(uuid(rs, "id"), uuid(rs, "produto_id"), rs.getString("chopp_nome"), rs.getInt("numero"), vol,
                    rs.getBigDecimal("vendido_ml"), rs.getBigDecimal("custo"), instante(rs, "aberto_em"), instante(rs, "trocado_em"),
                    motivo, rs.getString("observacao_fim"), pct, desp, rs.getBigDecimal("perda_normal_ml"), excesso,
                    rs.getBigDecimal("custo_desperdicio"), rs.getBigDecimal("receita"), RegrasChopp.rendimento(rs.getBigDecimal("vendido_ml"), vol),
                    RegrasChopp.avaliar(motivo, pct, desp, excesso, vol), rs.getString("encerrado_por"), instante(rs, "casco_devolvido_em"));
        });
    }

    @Override
    public int cascosPendentes(UUID bar) {
        return (int) contar("""
                select count(*) from estoque.barril b join catalogo.produto p on p.id = b.produto_id and p.deleted_at is null
                 where b.bar_id = :bar and b.situacao = 'ESGOTADO' and b.casco_devolvido_em is null and b.trocado_em is not null
                """, p("bar", bar));
    }

    @Override
    public Optional<BigDecimal> precoMlReferencia(UUID choppId) {
        return um("""
                select coalesce(avg(p.preco_venda / f.quantidade), 0) from catalogo.ficha_item f join catalogo.produto p on p.id = f.produto_id
                 where f.insumo_id = :c and p.deleted_at is null and f.quantidade > 0 and p.preco_venda > 0
                """, p("c", choppId), (rs, i) -> rs.getBigDecimal(1)).filter(v -> v.signum() > 0);
    }
}
