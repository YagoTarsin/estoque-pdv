package br.com.masmorra.acesso.adapter.in.web;

import br.com.masmorra.acesso.application.service.AutenticacaoServico;
import br.com.masmorra.acesso.domain.model.Acesso.Cliente;
import br.com.masmorra.acesso.domain.model.Acesso.Tokens;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas públicas de autenticação (/auth/**). Erros: 401 CREDENCIAIS_INVALIDAS ou SESSAO_INVALIDA,
 * 403 ACESSO_SUSPENSO, 429 BLOQUEIO_TEMPORARIO (com {@code dados.bloqueadoAte}).
 */
@RestController
@RequestMapping("/auth")
class AuthController {

    record LoginRequest(String login, String senha) {
    }

    record RefreshRequest(String refreshToken) {
    }

    private final AutenticacaoServico autenticacao;

    AuthController(AutenticacaoServico autenticacao) {
        this.autenticacao = autenticacao;
    }

    @PostMapping("/login")
    Tokens login(@RequestBody LoginRequest req, HttpServletRequest http) {
        return autenticacao.login(req.login(), req.senha(), cliente(http));
    }

    @PostMapping("/refresh")
    Tokens refresh(@RequestBody RefreshRequest req, HttpServletRequest http) {
        return autenticacao.renovar(req.refreshToken(), cliente(http));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@RequestBody RefreshRequest req) {
        autenticacao.sair(req.refreshToken());
        return ResponseEntity.noContent().build();
    }

    private static Cliente cliente(HttpServletRequest http) {
        String agente = http.getHeader("User-Agent");
        if (agente != null && agente.length() > 300) agente = agente.substring(0, 300);
        String terminal = http.getHeader(UsuarioAutenticado.CABECALHO_TERMINAL);
        if (terminal != null && terminal.length() > 40) terminal = terminal.substring(0, 40);
        return new Cliente(terminal, agente);
    }
}
