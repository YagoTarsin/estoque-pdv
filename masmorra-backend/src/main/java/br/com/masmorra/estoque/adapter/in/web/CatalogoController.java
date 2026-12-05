package br.com.masmorra.estoque.adapter.in.web;

import br.com.masmorra.estoque.application.service.CatalogoServico;
import br.com.masmorra.estoque.domain.model.Estoque.Categoria;
import br.com.masmorra.estoque.domain.model.Estoque.CategoriaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Combo;
import br.com.masmorra.estoque.domain.model.Estoque.ComboForm;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerdaForm;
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

/** Categorias, tipos de perda e combos (Configurações → Manutenção de parâmetros). Leitura liberada a quem está logado. */
@RestController
class CatalogoController {

    private final CatalogoServico servico;
    private final UsuarioAutenticado usuario;

    CatalogoController(CatalogoServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    @GetMapping("/categorias")
    List<Categoria> categorias() {
        return servico.categorias(usuario.barId());
    }

    @PostMapping("/categorias")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Categoria> criarCategoria(@RequestBody CategoriaForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criarCategoria(usuario.barId(), f));
    }

    @PutMapping("/categorias/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Categoria atualizarCategoria(@PathVariable UUID id, @RequestBody CategoriaForm f) {
        return servico.atualizarCategoria(usuario.barId(), id, f);
    }

    @DeleteMapping("/categorias/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Void> excluirCategoria(@PathVariable UUID id) {
        servico.excluirCategoria(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tipos-perda")
    List<TipoPerda> tiposPerda() {
        return servico.tiposPerda(usuario.barId());
    }

    @PostMapping("/tipos-perda")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<TipoPerda> criarTipoPerda(@RequestBody TipoPerdaForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criarTipoPerda(usuario.barId(), f));
    }

    @DeleteMapping("/tipos-perda/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Void> excluirTipoPerda(@PathVariable UUID id) {
        servico.excluirTipoPerda(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/combos")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    List<Combo> combos() {
        return servico.combos(usuario.barId());
    }

    @PostMapping("/combos")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Combo> criarCombo(@RequestBody ComboForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criarCombo(usuario.barId(), f));
    }

    @PutMapping("/combos/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Combo atualizarCombo(@PathVariable UUID id, @RequestBody ComboForm f) {
        return servico.atualizarCombo(usuario.barId(), id, f);
    }

    @DeleteMapping("/combos/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Void> excluirCombo(@PathVariable UUID id) {
        servico.excluirCombo(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }
}
