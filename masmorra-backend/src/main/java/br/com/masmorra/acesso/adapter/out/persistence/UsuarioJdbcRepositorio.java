package br.com.masmorra.acesso.adapter.out.persistence;

import br.com.masmorra.acesso.application.port.out.UsuarioRepositorio;
import br.com.masmorra.acesso.domain.model.Acesso.Credenciais;
import br.com.masmorra.acesso.domain.model.Acesso.Usuario;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class UsuarioJdbcRepositorio extends JdbcSuporte implements UsuarioRepositorio {

    private static final String CREDENCIAIS = """
            select u.id, u.bar_id, u.nome, u.login, u.senha_hash, u.situacao, u.bloqueado_ate, p.nome as perfil_nome,
                   b.nome_sistema as bar_nome
              from acesso.usuario u
              join acesso.perfil p on p.id = u.perfil_id
              join estabelecimento.bar b on b.id = u.bar_id
             where u.deleted_at is null and b.deleted_at is null
            """;

    private static final String USUARIO = """
            select u.id, u.nome, u.login, u.perfil_id, p.nome as perfil_nome, p.permissoes_fixas, u.situacao,
                   u.ultimo_login_em, u.version
              from acesso.usuario u
              join acesso.perfil p on p.id = u.perfil_id
             where u.deleted_at is null and u.bar_id = :bar
            """;

    private static final RowMapper<Credenciais> MAP_CREDENCIAIS = (rs, i) -> new Credenciais(uuid(rs, "id"),
            uuid(rs, "bar_id"), rs.getString("nome"), rs.getString("login"), rs.getString("senha_hash"),
            rs.getString("situacao"), instante(rs, "bloqueado_ate"), rs.getString("perfil_nome"), rs.getString("bar_nome"));

    private static final RowMapper<Usuario> MAP_USUARIO = (rs, i) -> new Usuario(uuid(rs, "id"), rs.getString("nome"),
            rs.getString("login"), uuid(rs, "perfil_id"), rs.getString("perfil_nome"), rs.getBoolean("permissoes_fixas"),
            rs.getString("situacao"), instante(rs, "ultimo_login_em"), rs.getLong("version"));

    UsuarioJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public Optional<Credenciais> credenciaisPorLogin(String login) {
        return um(CREDENCIAIS + " and u.login = :login", p("login", login), MAP_CREDENCIAIS);
    }

    @Override
    public Optional<Credenciais> credenciaisPorId(UUID id) {
        return um(CREDENCIAIS + " and u.id = :id", p("id", id), MAP_CREDENCIAIS);
    }

    @Override
    public int registrarFalha(UUID id, int limite, Instant bloquearAte) {
        Integer tentativas = jdbc.sql("""
                        update acesso.usuario
                           set tentativas_falhas = tentativas_falhas + 1,
                               bloqueado_ate = case when tentativas_falhas + 1 >= :limite then :ate else bloqueado_ate end
                         where id = :id
                        returning tentativas_falhas
                        """)
                .params(p("id", id).e("limite", limite).e("ate", bloquearAte)).query(Integer.class).single();
        if (tentativas != null && tentativas >= limite) {
            executar("update acesso.usuario set tentativas_falhas = 0 where id = :id", p("id", id));
        }
        return tentativas == null ? 0 : tentativas;
    }

    @Override
    public void registrarLogin(UUID id) {
        executar("update acesso.usuario set tentativas_falhas = 0, bloqueado_ate = null, ultimo_login_em = now() where id = :id", p("id", id));
    }

    @Override
    public void trocarHash(UUID id, String novoHash) {
        executar("update acesso.usuario set senha_hash = :h, updated_at = now() where id = :id", p("id", id).e("h", novoHash));
    }

    @Override
    public List<Usuario> listar(UUID barId) {
        return lista(USUARIO + " order by lower(u.nome)", p("bar", barId), MAP_USUARIO);
    }

    @Override
    public Optional<Usuario> buscar(UUID barId, UUID id) {
        return um(USUARIO + " and u.id = :id", p("bar", barId).e("id", id), MAP_USUARIO);
    }

    @Override
    public boolean loginEmUso(String login, UUID ignorarId) {
        return existe("""
                select count(*) from acesso.usuario
                 where login = :login and deleted_at is null and (cast(:ignorar as uuid) is null or id <> :ignorar)
                """, p("login", login).e("ignorar", ignorarId));
    }

    @Override
    public void inserir(UUID barId, UUID id, String nome, String login, String senhaHash, UUID perfilId) {
        executar("""
                insert into acesso.usuario (id, bar_id, perfil_id, nome, login, senha_hash, created_by, updated_by)
                values (:id, :bar, :perfil, :nome, :login, :hash, :quem, :quem)
                """, p("id", id).e("bar", barId).e("perfil", perfilId).e("nome", nome).e("login", login)
                .e("hash", senhaHash).e("quem", usuarioId()));
    }

    @Override
    public void atualizar(UUID barId, UUID id, String nome, String login, UUID perfilId, String situacao, long version) {
        executarComVersao("""
                update acesso.usuario
                   set nome = :nome, login = :login, perfil_id = :perfil, situacao = :situacao,
                       updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", barId).e("nome", nome).e("login", login).e("perfil", perfilId)
                .e("situacao", situacao).e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void excluir(UUID barId, UUID id) {
        executar("""
                update acesso.usuario set deleted_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", barId).e("quem", usuarioId()));
    }

    @Override
    public long administradoresAtivos(UUID barId, UUID ignorarId) {
        return contar("""
                select count(*) from acesso.usuario u join acesso.perfil p on p.id = u.perfil_id
                 where u.bar_id = :bar and u.deleted_at is null and u.situacao = 'ATIVO' and p.permissoes_fixas
                   and u.id <> :ignorar
                """, p("bar", barId).e("ignorar", ignorarId));
    }
}
