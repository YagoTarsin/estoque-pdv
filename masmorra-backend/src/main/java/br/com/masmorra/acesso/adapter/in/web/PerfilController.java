package br.com.masmorra.acesso.adapter.in.web;

import br.com.masmorra.acesso.application.service.PerfilServico;
import br.com.masmorra.acesso.domain.model.Acesso.Perfil;
import br.com.masmorra.acesso.domain.model.Acesso.PerfilForm;
import br.com.masmorra.acesso.domain.model.Acesso.Permissao;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
class PerfilController {

    private final PerfilServico servico;
    private final UsuarioAutenticado usuario;

    PerfilController(PerfilServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    @GetMapping("/permissoes")
    @PreAuthorize("hasAuthority('USUARIOS_VER')")
    List<Permissao> catalogo() {
        return servico.catalogo();
    }

    @GetMapping("/perfis")
    @PreAuthorize("hasAuthority('USUARIOS_VER')")
    List<Perfil> listar() {
        return servico.listar(usuario.barId());
    }

    @PostMapping("/perfis")
    @PreAuthorize("hasAuthority('USUARIOS_CRIAR')")
    ResponseEntity<Perfil> criar(@RequestBody PerfilForm form) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), form));
    }

    @PutMapping("/perfis/{id}")
    @PreAuthorize("hasAuthority('USUARIOS_EDITAR')")
    Perfil atualizar(@PathVariable UUID id, @RequestBody PerfilForm form) {
        return servico.atualizar(usuario.barId(), id, form);
    }

    @DeleteMapping("/perfis/{id}")
    @PreAuthorize("hasAuthority('USUARIOS_EXCLUIR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }
}
