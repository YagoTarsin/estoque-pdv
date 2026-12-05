package br.com.masmorra.acesso.domain.model;

import br.com.masmorra.acesso.domain.model.Acesso.UsuarioForm;
import br.com.masmorra.shared.domain.Validador;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Normalização e validação do cadastro de usuário. */
public final class RegrasUsuario {

    private static final Pattern LOGIN = Pattern.compile("^[a-z0-9._-]{2,60}$");
    public static final int SENHA_MINIMA = 4;

    private RegrasUsuario() {
    }

    public static String normalizarLogin(String login) {
        String l = Validador.limpo(login);
        return l == null ? null : l.toLowerCase(Locale.ROOT);
    }

    /** {@code novo}: senha obrigatória no cadastro; na edição, vazia = mantém. */
    public static void validar(UsuarioForm f, boolean novo) {
        Validador v = new Validador()
                .texto("nome", f.nome(), 80, "Informe o nome.")
                .obrigatorio("perfilId", f.perfilId(), "Escolha o perfil.");
        String login = normalizarLogin(f.login());
        if (login == null) v.erro("login", "Informe o login.");
        else if (!LOGIN.matcher(login).matches()) v.erro("login", "Use de 2 a 60 letras sem acento, números, ponto, hífen ou sublinhado.");
        String senha = f.senha();
        if (novo && (senha == null || senha.isBlank())) v.erro("senha", "Informe a senha.");
        else if (senha != null && !senha.isBlank() && senha.trim().length() < SENHA_MINIMA)
            v.erro("senha", "A senha precisa ter pelo menos " + SENHA_MINIMA + " caracteres.");
        if (!novo) v.entre("situacao", f.situacao(), Set.of(Acesso.ATIVO, Acesso.INATIVO), "Situação inválida.");
        v.lancar();
    }
}
