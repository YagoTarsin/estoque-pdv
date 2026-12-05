package br.com.masmorra.estabelecimento.adapter.in.web;

import br.com.masmorra.estabelecimento.application.service.MarcaServico;
import br.com.masmorra.estabelecimento.domain.model.Marca;
import br.com.masmorra.estabelecimento.domain.model.Marca.LogoForm;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Logotipo do bar. {@code GET /marca} é público (a tela de login mostra o logotipo antes de entrar). */
@RestController
class MarcaController {

    private final MarcaServico servico;
    private final UsuarioAutenticado usuario;

    MarcaController(MarcaServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    @GetMapping("/marca")
    Marca marca() {
        return servico.publica();
    }

    @PutMapping("/marca/logo")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Marca trocarLogo(@RequestBody LogoForm f) {
        return servico.trocarLogo(usuario.barId(), f.chave());
    }
}
