package br.com.masmorra.impressao.adapter.out.persistence;

import br.com.masmorra.impressao.application.port.out.ImpressaoRepositorio;
import br.com.masmorra.impressao.domain.model.Cupom.Linha;
import br.com.masmorra.impressao.domain.model.Impressao.Terminal;
import br.com.masmorra.impressao.domain.model.Impressao.Trabalho;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
class ImpressaoJdbcRepositorio extends JdbcSuporte implements ImpressaoRepositorio {

    private static final Set<String> COLUNAS = Set.of("imprime_principal", "imprime_cozinha", "imprime_comprovante", "imprime_ficha");

    private static final String TERMINAL = """
            select id, codigo, nome, imprime_principal, impressora_principal, imprime_cozinha, impressora_cozinha,
                   imprime_comprovante, imprime_ficha, token_hash is not null as tem_token, visto_em,
                   impressoras_disponiveis, impressoras_vistas_em, version
              from impressao.terminal where bar_id = :bar and deleted_at is null
            """;

    private static final RowMapper<Terminal> MAP = (rs, i) -> new Terminal(uuid(rs, "id"), rs.getString("codigo"), rs.getString("nome"),
            rs.getBoolean("imprime_principal"), rs.getString("impressora_principal"), rs.getBoolean("imprime_cozinha"),
            rs.getString("impressora_cozinha"), rs.getBoolean("imprime_comprovante"), rs.getBoolean("imprime_ficha"),
            rs.getBoolean("tem_token"), instante(rs, "visto_em"), linhas(rs.getString("impressoras_disponiveis")),
            instante(rs, "impressoras_vistas_em"), rs.getLong("version"));

    private static List<String> linhas(String texto) {
        if (texto == null || texto.isBlank()) return List.of();
        return java.util.Arrays.stream(texto.split("\n")).map(String::trim).filter(l -> !l.isEmpty()).toList();
    }

    ImpressaoJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public List<Terminal> terminais(UUID bar) {
        return lista(TERMINAL + " order by codigo", p("bar", bar), MAP);
    }

    @Override
    public Optional<Terminal> terminal(UUID bar, UUID id) {
        return um(TERMINAL + " and id = :id", p("bar", bar).e("id", id), MAP);
    }

    @Override
    public Optional<Terminal> terminalPorCodigo(UUID bar, String codigo) {
        return um(TERMINAL + " and codigo = :c", p("bar", bar).e("c", codigo), MAP);
    }

    @Override
    public boolean codigoEmUso(UUID bar, String codigo, UUID ignorar) {
        return existe("""
                select count(*) from impressao.terminal where bar_id = :bar and codigo = :c and deleted_at is null
                   and (cast(:ignorar as uuid) is null or id <> :ignorar)
                """, p("bar", bar).e("c", codigo).e("ignorar", ignorar));
    }

    @Override
    public void inserirTerminal(UUID bar, UUID id, String codigo, String nome, boolean principal, boolean cozinha, boolean comprovante, boolean ficha) {
        executar("""
                insert into impressao.terminal (id, bar_id, codigo, nome, imprime_principal, imprime_cozinha, imprime_comprovante,
                                                imprime_ficha, created_by, updated_by)
                values (:id, :bar, :c, :n, :p, :k, :cp, :f, :quem, :quem)
                """, p("id", id).e("bar", bar).e("c", codigo).e("n", nome).e("p", principal).e("k", cozinha).e("cp", comprovante)
                .e("f", ficha).e("quem", usuarioId()));
    }

    @Override
    public void atualizarTerminal(UUID bar, UUID id, String codigo, String nome, boolean principal, boolean cozinha,
                                  boolean comprovante, boolean ficha, long version) {
        executarComVersao("""
                update impressao.terminal set codigo = :c, nome = :n, imprime_principal = :p, imprime_cozinha = :k,
                       imprime_comprovante = :cp, imprime_ficha = :f, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", bar).e("c", codigo).e("n", nome).e("p", principal).e("k", cozinha).e("cp", comprovante)
                .e("f", ficha).e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void excluirTerminal(UUID bar, UUID id) {
        executar("update impressao.terminal set deleted_at = now(), token_hash = null, version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar));
    }

    @Override
    public void configurarImpressoras(UUID bar, UUID id, boolean principal, String impressoraPrincipal, boolean cozinha,
                                      String impressoraCozinha) {
        executar("""
                update impressao.terminal set imprime_principal = :p, impressora_principal = :ip, imprime_cozinha = :k,
                       impressora_cozinha = :ik, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", bar).e("p", principal).e("ip", impressoraPrincipal).e("k", cozinha)
                .e("ik", impressoraCozinha).e("quem", usuarioId()));
    }

    @Override
    public void gravarImpressorasDisponiveis(UUID terminalId, String impressoras) {
        executar("update impressao.terminal set impressoras_disponiveis = :l, impressoras_vistas_em = now() where id = :id",
                p("id", terminalId).e("l", impressoras));
    }

    @Override
    public Optional<UUID> primeiroTerminalQue(UUID bar, String coluna) {
        if (!COLUNAS.contains(coluna)) throw new IllegalArgumentException(coluna);
        return um("select id from impressao.terminal where bar_id = :bar and deleted_at is null and " + coluna
                + " order by codigo limit 1", p("bar", bar), (rs, i) -> uuid(rs, "id"));
    }

    @Override
    public void gravarToken(UUID id, String hash) {
        executar("update impressao.terminal set token_hash = :h, updated_at = now() where id = :id", p("id", id).e("h", hash));
    }

    @Override
    public Optional<UUID[]> terminalPorToken(String hash) {
        return um("select bar_id, id from impressao.terminal where token_hash = :h and deleted_at is null", p("h", hash),
                (rs, i) -> new UUID[]{uuid(rs, "bar_id"), uuid(rs, "id")});
    }

    @Override
    public boolean existeTerminalQue(UUID bar, String coluna) {
        if (!COLUNAS.contains(coluna)) throw new IllegalArgumentException(coluna);
        return existe("select count(*) from impressao.terminal where bar_id = :bar and deleted_at is null and " + coluna, p("bar", bar));
    }

    @Override
    public void enfileirar(UUID bar, UUID id, String tipo, String destino, UUID terminalId, String conteudo, UUID referencia) {
        executar("""
                insert into impressao.trabalho (id, bar_id, tipo, destino, terminal_id, conteudo, referencia_id, created_by)
                values (:id, :bar, :tipo, :destino, :terminal, :conteudo, :ref, :quem)
                """, p("id", id).e("bar", bar).e("tipo", tipo).e("destino", destino).e("terminal", terminalId).e("conteudo", conteudo)
                .e("ref", referencia).e("quem", usuarioId()));
    }

    @Override
    public List<Trabalho> pegarPendentes(UUID bar, UUID terminalId, int limite) {
        return lista("""
                update impressao.trabalho t set terminal_id = :term, tentativas = tentativas + 1,
                       impressora = (select case when t.destino = 'COZINHA' and me.imprime_cozinha
                                                      and coalesce(me.impressora_cozinha, '') <> '' then me.impressora_cozinha
                                                 else me.impressora_principal end
                                       from impressao.terminal me where me.id = :term)
                 where t.id in (
                     select w.id from impressao.trabalho w join impressao.terminal me on me.id = :term
                      where w.bar_id = :bar and w.situacao = 'PENDENTE' and w.criado_em > now() - interval '1 day'
                        and (w.terminal_id = :term
                             or (w.terminal_id is null and (me.imprime_principal or (w.destino = 'COZINHA' and me.imprime_cozinha))))
                      order by w.criado_em limit :lim for update skip locked)
                returning t.id, t.tipo, t.destino, t.impressora, t.conteudo, t.criado_em
                """, p("bar", bar).e("term", terminalId).e("lim", limite), (rs, i) -> new Trabalho(uuid(rs, "id"), rs.getString("tipo"),
                rs.getString("destino"), rs.getString("impressora"), rs.getString("conteudo"), instante(rs, "criado_em")));
    }

    @Override
    public void concluir(UUID terminalId, UUID trabalhoId, boolean ok, String erro) {
        executar("""
                update impressao.trabalho set situacao = case when :ok then 'IMPRESSO' when tentativas >= 3 then 'FALHOU' else 'PENDENTE' end,
                       impresso_em = case when :ok then now() end, erro = :erro
                 where id = :id and terminal_id = :term
                """, p("id", trabalhoId).e("term", terminalId).e("ok", ok).e("erro", erro));
    }

    @Override
    public void marcarVisto(UUID terminalId) {
        executar("update impressao.terminal set visto_em = now() where id = :id", p("id", terminalId));
    }

    @Override
    public Optional<VendaCupom> vendaCupom(UUID bar, UUID vendaId) {
        return um("""
                select v.numero, v.realizada_em, v.usuario_nome, v.desconto, v.total,
                       (select string_agg(case pg.metodo when 'DINHEIRO' then 'Dinheiro' when 'PIX' then 'Pix'
                                          else 'Cartao ' || case pg.tipo_cartao when 'CREDITO' then 'credito' else 'debito' end end, ' + ')
                          from venda.pagamento pg where pg.venda_id = v.id) as formas,
                       (select coalesce(sum(troco), 0) from venda.pagamento pg where pg.venda_id = v.id) as troco
                  from venda.venda v where v.id = :id and v.bar_id = :bar
                """, p("id", vendaId).e("bar", bar), (rs, i) -> new VendaCupom(rs.getLong("numero"), instante(rs, "realizada_em"),
                rs.getString("usuario_nome"), rs.getBigDecimal("desconto"), rs.getBigDecimal("total"), rs.getString("formas"),
                rs.getBigDecimal("troco"), lista("select quantidade, nome, subtotal from venda.venda_item where venda_id = :v order by nome",
                p("v", vendaId), (r2, j) -> new Linha(r2.getInt("quantidade"), r2.getString("nome"), r2.getBigDecimal("subtotal")))));
    }

    @Override
    public String nomeBar(UUID bar) {
        return um("select nome from estabelecimento.bar where id = :bar", p("bar", bar), (rs, i) -> rs.getString(1)).orElse("Masmorra");
    }

    @Override
    public String fuso(UUID bar) {
        return um("select fuso_horario from estabelecimento.bar where id = :bar", p("bar", bar), (rs, i) -> rs.getString(1))
                .orElse("America/Sao_Paulo");
    }
}
