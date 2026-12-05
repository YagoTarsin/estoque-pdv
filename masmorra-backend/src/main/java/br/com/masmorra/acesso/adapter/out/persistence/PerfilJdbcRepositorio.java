package br.com.masmorra.acesso.adapter.out.persistence;

import br.com.masmorra.acesso.application.port.out.PerfilRepositorio;
import br.com.masmorra.acesso.domain.model.Acesso.Perfil;
import br.com.masmorra.acesso.domain.model.Acesso.Permissao;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
class PerfilJdbcRepositorio extends JdbcSuporte implements PerfilRepositorio {

    private static final String PERFIL = """
            select p.id, p.nome, p.descricao, p.permissoes_fixas, p.version,
                   case when p.permissoes_fixas then array(select codigo from acesso.permissao order by ordem)
                        else array(select pp.permissao_codigo from acesso.perfil_permissao pp
                                     join acesso.permissao c on c.codigo = pp.permissao_codigo
                                    where pp.perfil_id = p.id order by c.ordem) end as permissoes,
                   (select count(*) from acesso.usuario u where u.perfil_id = p.id and u.deleted_at is null) as usuarios
              from acesso.perfil p
             where p.deleted_at is null and p.bar_id = :bar
            """;

    private static final RowMapper<Perfil> MAP = (rs, i) -> new Perfil(uuid(rs, "id"), rs.getString("nome"),
            rs.getString("descricao"), rs.getBoolean("permissoes_fixas"), textos(rs.getArray("permissoes")),
            rs.getLong("usuarios"), rs.getLong("version"));

    PerfilJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    private static List<String> textos(Array array) throws java.sql.SQLException {
        return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
    }

    @Override
    public List<String> permissoesEfetivas(UUID usuarioId) {
        return jdbc.sql("""
                        select c.codigo from acesso.usuario u
                          join acesso.perfil p on p.id = u.perfil_id
                          join acesso.permissao c on p.permissoes_fixas
                                or exists (select 1 from acesso.perfil_permissao pp
                                            where pp.perfil_id = p.id and pp.permissao_codigo = c.codigo)
                         where u.id = :id order by c.ordem
                        """).param("id", usuarioId).query(String.class).list();
    }

    @Override
    public List<Permissao> catalogo() {
        return lista("select codigo, modulo, acao, descricao from acesso.permissao order by ordem", p("x", null),
                (rs, i) -> new Permissao(rs.getString("codigo"), rs.getString("modulo"), rs.getString("acao"), rs.getString("descricao")));
    }

    @Override
    public Set<String> codigosDoCatalogo() {
        return new HashSet<>(jdbc.sql("select codigo from acesso.permissao").query(String.class).list());
    }

    @Override
    public List<Perfil> listar(UUID barId) {
        return lista(PERFIL + " order by p.permissoes_fixas desc, lower(p.nome)", p("bar", barId), MAP);
    }

    @Override
    public Optional<Perfil> buscar(UUID barId, UUID id) {
        return um(PERFIL + " and p.id = :id", p("bar", barId).e("id", id), MAP);
    }

    @Override
    public boolean nomeEmUso(UUID barId, String nome, UUID ignorarId) {
        return existe("""
                select count(*) from acesso.perfil
                 where bar_id = :bar and lower(nome) = lower(:nome) and deleted_at is null
                   and (cast(:ignorar as uuid) is null or id <> :ignorar)
                """, p("bar", barId).e("nome", nome).e("ignorar", ignorarId));
    }

    @Override
    public void inserir(UUID barId, UUID id, String nome, String descricao, List<String> permissoes) {
        executar("""
                insert into acesso.perfil (id, bar_id, nome, descricao, created_by, updated_by)
                values (:id, :bar, :nome, :descricao, :quem, :quem)
                """, p("id", id).e("bar", barId).e("nome", nome).e("descricao", descricao).e("quem", usuarioId()));
        gravarPermissoes(id, permissoes);
    }

    @Override
    public void atualizar(UUID barId, UUID id, String nome, String descricao, List<String> permissoes, long version) {
        executarComVersao("""
                update acesso.perfil set nome = :nome, descricao = :descricao, updated_at = now(), updated_by = :quem,
                       version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", barId).e("nome", nome).e("descricao", descricao).e("quem", usuarioId())
                .e("version", version));
        executar("delete from acesso.perfil_permissao where perfil_id = :id", p("id", id));
        gravarPermissoes(id, permissoes);
    }

    @Override
    public void excluir(UUID barId, UUID id) {
        executar("update acesso.perfil set deleted_at = now(), version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", barId));
    }

    private void gravarPermissoes(UUID perfilId, List<String> permissoes) {
        for (String codigo : permissoes) {
            executar("insert into acesso.perfil_permissao (perfil_id, permissao_codigo, created_by) values (:id, :codigo, :quem)",
                    p("id", perfilId).e("codigo", codigo).e("quem", usuarioId()));
        }
    }
}
