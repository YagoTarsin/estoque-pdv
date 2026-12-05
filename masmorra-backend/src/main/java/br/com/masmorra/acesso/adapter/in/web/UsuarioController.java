package br.com.masmorra.acesso.adapter.in.web;

import br.com.masmorra.acesso.application.service.UsuarioServico;
import br.com.masmorra.acesso.domain.model.Acesso.Usuario;
import br.com.masmorra.acesso.domain.model.Acesso.UsuarioForm;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Usuários do sistema. A senha nunca volta nas respostas. */
@RestController
@RequestMapping("/usuarios")
class UsuarioController {

    private final UsuarioServico servico;
    private final UsuarioAutenticado usuario;

    UsuarioController(UsuarioServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USUARIOS_VER')")
    List<Usuario> listar() {
        return servico.listar(usuario.barId());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USUARIOS_VER')")
    Usuario buscar(@PathVariable UUID id) {
        return servico.buscar(usuario.barId(), id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USUARIOS_CRIAR')")
    ResponseEntity<Usuario> criar(@RequestBody UsuarioForm form) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), form));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USUARIOS_EDITAR')")
    Usuario atualizar(@PathVariable UUID id, @RequestBody UsuarioForm form) {
        return servico.atualizar(usuario.barId(), id, usuario.usuarioId().orElse(null), form);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('USUARIOS_EXCLUIR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id, usuario.usuarioId().orElse(null));
        return ResponseEntity.noContent().build();
    }
}
