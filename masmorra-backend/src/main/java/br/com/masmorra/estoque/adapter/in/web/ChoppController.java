package br.com.masmorra.estoque.adapter.in.web;

import br.com.masmorra.estoque.application.service.ChoppServico;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilForm;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.ChoppForm;
import br.com.masmorra.estoque.domain.model.Estoque.DoseForm;
import br.com.masmorra.estoque.domain.model.Estoque.Encerramento;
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

/** Gerenciar chopp: marcas, tamanhos de copo, barris (fila e torneira) e encerramento. */
@RestController
class ChoppController {

    private final ChoppServico servico;
    private final UsuarioAutenticado usuario;

    ChoppController(ChoppServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    @GetMapping("/chopps")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    List<Chopp> listar() {
        return servico.listar(usuario.barId());
    }

    @PostMapping("/chopps")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Chopp> criar(@RequestBody ChoppForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), f, usuario.nome()));
    }

    @PutMapping("/chopps/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Chopp atualizar(@PathVariable UUID id, @RequestBody ChoppForm f) {
        return servico.atualizar(usuario.barId(), id, f);
    }

    @DeleteMapping("/chopps/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/chopps/{id}/doses")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Chopp adicionarDose(@PathVariable UUID id, @RequestBody DoseForm f) {
        return servico.adicionarDose(usuario.barId(), id, f);
    }

    @PutMapping("/chopps/{id}/doses/{doseId}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Chopp atualizarDose(@PathVariable UUID id, @PathVariable UUID doseId, @RequestBody DoseForm f) {
        return servico.atualizarDose(usuario.barId(), id, doseId, f);
    }

    @DeleteMapping("/chopps/{id}/doses/{doseId}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Chopp removerDose(@PathVariable UUID id, @PathVariable UUID doseId) {
        return servico.removerDose(usuario.barId(), id, doseId);
    }

    @PostMapping("/chopps/{id}/barris")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_CRIAR')")
    Chopp adicionarBarril(@PathVariable UUID id, @RequestBody BarrilForm f) {
        return servico.adicionarBarril(usuario.barId(), id, f, usuario.nome());
    }

    @PostMapping("/barris/{id}/encerrar")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Encerramento encerrar(@PathVariable UUID id) {
        return servico.encerrarBarril(usuario.barId(), id, usuario.nome());
    }
}
