package br.com.masmorra.estoque.adapter.out.persistence;

import br.com.masmorra.estoque.application.port.out.ReceitaRepositorio;
import br.com.masmorra.estoque.domain.model.Receitas.Adicional;
import br.com.masmorra.estoque.domain.model.Receitas.AdicionalResumo;
import br.com.masmorra.estoque.domain.model.Receitas.Consumo;
import br.com.masmorra.estoque.domain.model.Receitas.IngredienteBase;
import br.com.masmorra.estoque.domain.model.Receitas.ItemReceita;
import br.com.masmorra.estoque.domain.model.Receitas.ItemReceitaForm;
import br.com.masmorra.estoque.domain.model.Receitas.LoteBruto;
import br.com.masmorra.estoque.domain.model.Receitas.Producao;
import br.com.masmorra.estoque.domain.model.Receitas.ReceitaBase;
import br.com.masmorra.estoque.domain.model.RegrasReceita;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
class ReceitaJdbcRepositorio extends JdbcSuporte implements ReceitaRepositorio {

    ReceitaJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    private static LocalDate data(java.sql.ResultSet rs, String coluna) throws java.sql.SQLException {
        Date d = rs.getDate(coluna);
        return d == null ? null : d.toLocalDate();
    }

    // ================================================================ receitas
    @Override
    public List<ReceitaBase> receitas(UUID bar, String grupo, UUID id) {
        return lista("""
                select p.id, p.tipo, p.nome, p.categoria_id, c.nome as categoria_nome, p.preco_venda, p.centro_custo, p.foto_key,
                       p.fornecedor, p.unidade, p.rendimento, p.validade_dias, p.quantidade, p.preco_custo, p.estoque_minimo, p.version
                  from catalogo.produto p left join catalogo.categoria c on c.id = p.categoria_id and c.deleted_at is null
                 where p.bar_id = :bar and p.deleted_at is null
                   and (cast(:id as uuid) is null or p.id = cast(:id as uuid))
                   and ((p.tipo = 'PREPARO' and cast(:grupo as varchar) in ('PREPARO', 'TODOS'))
                     or (p.tipo = 'COMPOSTO'
                         and not exists (select 1 from catalogo.ficha_item f join catalogo.produto i on i.id = f.insumo_id
                                          where f.produto_id = p.id and i.tipo = 'CHOPP')
                         and ((cast(:grupo as varchar) = 'PORCAO' and p.centro_custo = 'COZINHA')
                           or (cast(:grupo as varchar) = 'DRINK' and p.centro_custo <> 'COZINHA')
                           or cast(:grupo as varchar) = 'TODOS')))
                 order by lower(p.nome)
                """, p("bar", bar).e("grupo", grupo).e("id", id), (rs, i) -> new ReceitaBase(uuid(rs, "id"), rs.getString("tipo"),
                rs.getString("nome"), uuid(rs, "categoria_id"), rs.getString("categoria_nome"), rs.getBigDecimal("preco_venda"),
                rs.getString("centro_custo"), rs.getString("foto_key"), rs.getString("fornecedor"), rs.getString("unidade"),
                rs.getBigDecimal("rendimento"), inteiro(rs, "validade_dias"), rs.getBigDecimal("quantidade"), rs.getBigDecimal("preco_custo"),
                rs.getBigDecimal("estoque_minimo"), rs.getLong("version")));
    }

    private static final RowMapper<ItemReceita> MAP_ITEM = (rs, i) -> {
        BigDecimal qtd = rs.getBigDecimal("quantidade");
        BigDecimal fator = rs.getBigDecimal("fator_correcao");
        BigDecimal bruta = RegrasReceita.bruta(qtd, fator);
        BigDecimal custoUn = rs.getBigDecimal("preco_custo");
        BigDecimal saldo = rs.getBigDecimal("saldo");
        return new ItemReceita(uuid(rs, "insumo_id"), rs.getString("nome"), rs.getString("tipo"), rs.getString("unidade"), qtd, fator, bruta,
                custoUn, bruta.multiply(custoUn).setScale(4, RoundingMode.HALF_UP), saldo, RegrasReceita.daPara(saldo, bruta));
    };

    @Override
    public List<ItemReceita> itens(UUID produtoId) {
        return lista("""
                select f.insumo_id, i.nome, i.tipo, i.unidade, f.quantidade, f.fator_correcao, i.preco_custo, i.quantidade as saldo
                  from catalogo.ficha_item f join catalogo.produto i on i.id = f.insumo_id
                 where f.produto_id = :p order by f.ordem, f.created_at
                """, p("p", produtoId), MAP_ITEM);
    }

    @Override
    public Optional<String> tipoIngrediente(UUID bar, UUID insumoId) {
        return um("""
                select tipo from catalogo.produto
                 where id = :id and bar_id = :bar and deleted_at is null and tipo in ('INSUMO', 'PRODUTO', 'PREPARO')
                """, p("id", insumoId).e("bar", bar), (rs, i) -> rs.getString("tipo"));
    }

    @Override
    public void gravarPreparo(UUID produtoId, BigDecimal rendimento, Integer validadeDias) {
        executar("update catalogo.produto set rendimento = :r, validade_dias = cast(:v as integer), updated_at = now() where id = :id",
                p("id", produtoId).e("r", rendimento).e("v", validadeDias));
    }

    @Override
    public Map<UUID, List<AdicionalResumo>> adicionaisPorProduto(UUID bar) {
        Map<UUID, List<AdicionalResumo>> mapa = new HashMap<>();
        lista("""
                select ap.produto_id, a.id, a.nome, a.preco_venda
                  from catalogo.adicional a join catalogo.adicional_produto ap on ap.adicional_id = a.id
                 where a.bar_id = :bar and a.deleted_at is null
                 order by a.ordem, lower(a.nome)
                """, p("bar", bar), (rs, i) -> {
            mapa.computeIfAbsent(uuid(rs, "produto_id"), k -> new ArrayList<>())
                    .add(new AdicionalResumo(uuid(rs, "id"), rs.getString("nome"), rs.getBigDecimal("preco_venda")));
            return 0;
        });
        return mapa;
    }

    @Override
    public void ligarAdicionais(UUID produtoId, Collection<UUID> adicionais) {
        executar("delete from catalogo.adicional_produto where produto_id = :p", p("p", produtoId));
        for (UUID a : adicionais) {
            executar("insert into catalogo.adicional_produto (adicional_id, produto_id) values (:a, :p)", p("a", a).e("p", produtoId));
        }
    }

    @Override
    public boolean produtoVendavel(UUID bar, UUID produtoId) {
        return existe("""
                select count(*) from catalogo.produto where id = :id and bar_id = :bar and deleted_at is null and tipo in ('PRODUTO', 'COMPOSTO')
                """, p("id", produtoId).e("bar", bar));
    }

    // ================================================================ produção
    @Override
    public void inserirProducao(UUID bar, UUID id, UUID produtoId, BigDecimal receitas, BigDecimal previsto, BigDecimal produzido,
                                BigDecimal custoTotal, LocalDate validade, String observacao, String usuario) {
        executar("""
                insert into estoque.producao (id, bar_id, produto_id, receitas, previsto, produzido, custo_total, validade, observacao,
                                              usuario_nome, created_by)
                values (:id, :bar, :p, :r, :prev, :prod, :custo, cast(:val as date), :obs, :usuario, :quem)
                """, p("id", id).e("bar", bar).e("p", produtoId).e("r", receitas).e("prev", previsto).e("prod", produzido)
                .e("custo", custoTotal).e("val", validade).e("obs", observacao).e("usuario", usuario).e("quem", usuarioId()));
    }

    @Override
    public List<Producao> producoes(UUID produtoId, int limite) {
        return lista("""
                select id, receitas, previsto, produzido, custo_total, validade, observacao, usuario_nome, produzido_em
                  from estoque.producao where produto_id = :p order by produzido_em desc limit :lim
                """, p("p", produtoId).e("lim", limite), (rs, i) -> {
            BigDecimal produzido = rs.getBigDecimal("produzido");
            BigDecimal custo = rs.getBigDecimal("custo_total");
            return new Producao(uuid(rs, "id"), rs.getBigDecimal("receitas"), rs.getBigDecimal("previsto"), produzido,
                    RegrasReceita.rendimento(produzido, rs.getBigDecimal("previsto")), custo, RegrasReceita.custoUnidade(custo, produzido),
                    data(rs, "validade"), rs.getString("observacao"), rs.getString("usuario_nome"), instante(rs, "produzido_em"));
        });
    }

    // ================================================================ adicionais
    private List<ItemReceita> itensAdicional(UUID adicionalId) {
        return lista("""
                select ai.insumo_id, i.nome, i.tipo, i.unidade, ai.quantidade, ai.fator_correcao, i.preco_custo, i.quantidade as saldo
                  from catalogo.adicional_item ai join catalogo.produto i on i.id = ai.insumo_id
                 where ai.adicional_id = :a order by ai.ordem
                """, p("a", adicionalId), MAP_ITEM);
    }

    private Adicional completar(UUID id, String nome, BigDecimal preco, long version) {
        List<ItemReceita> itens = itensAdicional(id);
        BigDecimal custo = itens.stream().map(ItemReceita::custo).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        List<UUID> produtos = lista("""
                select ap.produto_id from catalogo.adicional_produto ap join catalogo.produto p on p.id = ap.produto_id and p.deleted_at is null
                 where ap.adicional_id = :a
                """, p("a", id), (rs, i) -> uuid(rs, "produto_id"));
        return new Adicional(id, nome, preco, custo, itens, produtos, version);
    }

    @Override
    public List<Adicional> adicionais(UUID bar) {
        record Linha(UUID id, String nome, BigDecimal preco, long version) {
        }
        return lista("""
                select id, nome, preco_venda, version from catalogo.adicional where bar_id = :bar and deleted_at is null
                 order by ordem, lower(nome)
                """, p("bar", bar), (rs, i) -> new Linha(uuid(rs, "id"), rs.getString("nome"), rs.getBigDecimal("preco_venda"), rs.getLong("version")))
                .stream().map(l -> completar(l.id(), l.nome(), l.preco(), l.version())).toList();
    }

    @Override
    public Optional<Adicional> adicional(UUID bar, UUID id) {
        return adicionais(bar).stream().filter(a -> a.id().equals(id)).findFirst();
    }

    @Override
    public boolean adicionalComNome(UUID bar, String nome, UUID ignorar) {
        return existe("""
                select count(*) from catalogo.adicional where bar_id = :bar and lower(nome) = lower(:nome) and deleted_at is null
                   and (cast(:ignorar as uuid) is null or id <> cast(:ignorar as uuid))
                """, p("bar", bar).e("nome", nome).e("ignorar", ignorar));
    }

    @Override
    public void inserirAdicional(UUID bar, UUID id, String nome, BigDecimal preco) {
        executar("""
                insert into catalogo.adicional (id, bar_id, nome, preco_venda, ordem, created_by, updated_by)
                values (:id, :bar, :nome, :preco,
                        (select coalesce(max(ordem), 0) + 1 from catalogo.adicional where bar_id = :bar), :quem, :quem)
                """, p("id", id).e("bar", bar).e("nome", nome).e("preco", preco).e("quem", usuarioId()));
    }

    @Override
    public void atualizarAdicional(UUID bar, UUID id, String nome, BigDecimal preco, long version) {
        executarComVersao("""
                update catalogo.adicional set nome = :nome, preco_venda = :preco, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", bar).e("nome", nome).e("preco", preco).e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void excluirAdicional(UUID bar, UUID id) {
        executar("update catalogo.adicional set deleted_at = now(), updated_by = :quem, version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar).e("quem", usuarioId()));
        executar("delete from catalogo.adicional_produto where adicional_id = :id", p("id", id));
    }

    @Override
    public void gravarItensAdicional(UUID adicionalId, List<ItemReceitaForm> itens) {
        executar("delete from catalogo.adicional_item where adicional_id = :a", p("a", adicionalId));
        int ordem = 0;
        for (ItemReceitaForm i : itens) {
            executar("""
                    insert into catalogo.adicional_item (id, adicional_id, insumo_id, quantidade, fator_correcao, ordem)
                    values (:id, :a, :i, :q, :f, :o)
                    """, p("id", Ids.novo()).e("a", adicionalId).e("i", i.insumoId()).e("q", i.quantidade())
                    .e("f", i.fator() == null ? BigDecimal.ONE : i.fator()).e("o", ordem++));
        }
    }

    @Override
    public void gravarProdutosAdicional(UUID adicionalId, Collection<UUID> produtos) {
        executar("delete from catalogo.adicional_produto where adicional_id = :a", p("a", adicionalId));
        for (UUID p : produtos) {
            executar("insert into catalogo.adicional_produto (adicional_id, produto_id) values (:a, :p)", p("a", adicionalId).e("p", p));
        }
    }

    @Override
    public List<String> adicionaisQueUsam(UUID insumoId) {
        return jdbc.sql("""
                        select 'adicional ' || a.nome from catalogo.adicional_item ai join catalogo.adicional a on a.id = ai.adicional_id
                         where ai.insumo_id = :i and a.deleted_at is null
                        """).params(p("i", insumoId)).query(String.class).list();
    }

    // ================================================================ ingredientes, compra e lotes
    @Override
    public List<IngredienteBase> ingredientes(UUID bar, UUID id) {
        return lista("""
                select p.id, p.nome, p.tipo, p.unidade, c.nome as categoria_nome, p.quantidade, p.estoque_minimo, p.preco_custo,
                       p.embalagem_nome, p.embalagem_qtd, p.fator_correcao, p.validade_dias, p.version,
                       (select count(distinct f.produto_id) from catalogo.ficha_item f
                          join catalogo.produto x on x.id = f.produto_id and x.deleted_at is null where f.insumo_id = p.id)
                     + (select count(*) from catalogo.adicional_item ai
                          join catalogo.adicional a on a.id = ai.adicional_id and a.deleted_at is null where ai.insumo_id = p.id) as usado_em
                  from catalogo.produto p left join catalogo.categoria c on c.id = p.categoria_id and c.deleted_at is null
                 where p.bar_id = :bar and p.deleted_at is null
                   and (cast(:id as uuid) is null or p.id = cast(:id as uuid))
                   and (p.tipo in ('INSUMO', 'PREPARO')
                        or (p.tipo = 'PRODUTO' and (coalesce(c.ocultar_pdv, false)
                            or exists (select 1 from catalogo.ficha_item f where f.insumo_id = p.id)
                            or exists (select 1 from catalogo.adicional_item ai where ai.insumo_id = p.id))))
                 order by lower(p.nome)
                """, p("bar", bar).e("id", id), (rs, i) -> {
            BigDecimal saldo = rs.getBigDecimal("quantidade");
            return new IngredienteBase(uuid(rs, "id"), rs.getString("nome"), rs.getString("tipo"), rs.getString("unidade"),
                    rs.getString("categoria_nome"), saldo, rs.getBigDecimal("estoque_minimo"), rs.getBigDecimal("preco_custo"),
                    rs.getString("embalagem_nome"), rs.getBigDecimal("embalagem_qtd"), rs.getBigDecimal("fator_correcao"),
                    inteiro(rs, "validade_dias"), rs.getInt("usado_em"), rs.getLong("version"));
        });
    }

    @Override
    public void gravarCompra(UUID bar, UUID id, String embalagemNome, BigDecimal embalagemQtd, BigDecimal fator, Integer validadeDias) {
        executar("""
                update catalogo.produto
                   set embalagem_nome = :nome, embalagem_qtd = cast(:qtd as numeric), fator_correcao = cast(:fator as numeric),
                       validade_dias = cast(:val as integer), updated_at = now(), updated_by = :quem
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", bar).e("nome", embalagemNome).e("qtd", embalagemQtd).e("fator", fator).e("val", validadeDias)
                .e("quem", usuarioId()));
    }

    @Override
    public Map<UUID, List<LoteBruto>> lotes(Collection<UUID> produtoIds) {
        Map<UUID, List<LoteBruto>> mapa = new LinkedHashMap<>();
        if (produtoIds.isEmpty()) return mapa;
        lista("""
                select id, produto_id, validade, quantidade, origem, entrou_em from estoque.lote
                 where produto_id in (:ids) and descartado_em is null order by entrou_em, id
                """, p("ids", List.copyOf(produtoIds)), (rs, i) -> {
            mapa.computeIfAbsent(uuid(rs, "produto_id"), k -> new ArrayList<>()).add(new LoteBruto(uuid(rs, "id"), data(rs, "validade"),
                    rs.getBigDecimal("quantidade"), rs.getString("origem"), instante(rs, "entrou_em")));
            return 0;
        });
        return mapa;
    }

    @Override
    public void inserirLote(UUID bar, UUID id, UUID produtoId, BigDecimal quantidade, LocalDate validade, String origem, UUID origemId) {
        executar("""
                insert into estoque.lote (id, bar_id, produto_id, quantidade, validade, origem, origem_id, created_by)
                values (:id, :bar, :p, :q, cast(:val as date), :origem, :oid, :quem)
                """, p("id", id).e("bar", bar).e("p", produtoId).e("q", quantidade).e("val", validade).e("origem", origem)
                .e("oid", origemId).e("quem", usuarioId()));
    }

    @Override
    public Optional<UUID> produtoDoLote(UUID bar, UUID loteId) {
        return um("select produto_id from estoque.lote where id = :id and bar_id = :bar and descartado_em is null",
                p("id", loteId).e("bar", bar), (rs, i) -> uuid(rs, "produto_id"));
    }

    @Override
    public void descartarLote(UUID loteId) {
        executar("update estoque.lote set descartado_em = now() where id = :id", p("id", loteId));
    }

    // ================================================================ teórico x real
    @Override
    public List<Consumo> consumo(UUID bar, Instant de, Instant ate) {
        return lista("""
                select p.id, p.nome, p.tipo, p.unidade, p.preco_custo, p.quantidade as saldo,
                       coalesce(sum(m.quantidade) filter (where m.tipo = 'ENTRADA'), 0) as entradas,
                       coalesce(sum(m.quantidade) filter (where m.tipo = 'PRODUCAO' and m.quantidade > 0), 0) as produzido,
                       coalesce(-sum(m.quantidade) filter (where m.tipo in ('VENDA', 'CONTA', 'DEVOLUCAO', 'CANCELAMENTO')), 0) as vendas,
                       coalesce(-sum(m.quantidade) filter (where m.tipo = 'PRODUCAO' and m.quantidade < 0), 0) as uso_preparo,
                       coalesce(-sum(m.quantidade) filter (where m.tipo = 'PERDA'), 0) as perdas,
                       coalesce(-sum(m.quantidade) filter (where m.tipo = 'CONTAGEM'), 0) as desvio
                  from catalogo.produto p
                  join estoque.movimento m on m.produto_id = p.id and m.ocorrido_em >= :de and m.ocorrido_em < :ate
                 where p.bar_id = :bar and p.deleted_at is null
                   and (p.tipo in ('INSUMO', 'PREPARO')
                        or (p.tipo = 'PRODUTO' and exists (select 1 from catalogo.ficha_item f where f.insumo_id = p.id)))
                 group by p.id
                 order by coalesce(-sum(m.quantidade) filter (where m.tipo = 'CONTAGEM'), 0) * p.preco_custo desc, lower(p.nome)
                """, p("bar", bar).e("de", de).e("ate", ate), (rs, i) -> {
            BigDecimal custo = rs.getBigDecimal("preco_custo");
            BigDecimal vendas = rs.getBigDecimal("vendas");
            BigDecimal uso = rs.getBigDecimal("uso_preparo");
            BigDecimal desvio = rs.getBigDecimal("desvio");
            BigDecimal perdas = rs.getBigDecimal("perdas");
            return new Consumo(uuid(rs, "id"), rs.getString("nome"), rs.getString("tipo"), rs.getString("unidade"), custo,
                    rs.getBigDecimal("entradas"), rs.getBigDecimal("produzido"), vendas, uso, perdas, desvio,
                    RegrasReceita.desvioPct(desvio, vendas.add(uso)), desvio.multiply(custo).setScale(2, RoundingMode.HALF_UP),
                    perdas.multiply(custo).setScale(2, RoundingMode.HALF_UP), rs.getBigDecimal("saldo"));
        });
    }

    @Override
    public LocalDate hoje(UUID bar) {
        return um("select (now() at time zone coalesce(fuso_horario, 'America/Sao_Paulo'))::date as hoje from estabelecimento.bar where id = :bar",
                p("bar", bar), (rs, i) -> data(rs, "hoje")).orElse(LocalDate.now());
    }
}
