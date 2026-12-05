package br.com.masmorra.impressao.adapter.in.web;

import br.com.masmorra.impressao.application.service.ImpressaoServico;
import br.com.masmorra.impressao.domain.model.Impressao.ConfigImpressora;
import br.com.masmorra.impressao.domain.model.Impressao.Falha;
import br.com.masmorra.impressao.domain.model.Impressao.ImpressorasDoAgente;
import br.com.masmorra.impressao.domain.model.Impressao.Terminal;
import br.com.masmorra.impressao.domain.model.Impressao.TerminalForm;
import br.com.masmorra.impressao.domain.model.Impressao.TokenGerado;
import br.com.masmorra.impressao.domain.model.Impressao.Trabalho;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Terminais (Configurações → Configurar impressora) e a API do agente de impressão ({@code /agente/**}, liberada no
 * SecurityConfig e autenticada pelo cabeçalho {@code X-Token-Terminal}).
 */
@RestController
class ImpressaoController {

    private final ImpressaoServico servico;
    private final UsuarioAutenticado usuario;

    ImpressaoController(ImpressaoServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    @GetMapping("/terminais")
    @PreAuthorize("hasAuthority('CONFIG_VER')")
    List<Terminal> terminais() {
        return servico.terminais(usuario.barId());
    }

    @PostMapping("/terminais")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Terminal> criar(@RequestBody TerminalForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), f));
    }

    @PutMapping("/terminais/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Terminal atualizar(@PathVariable UUID id, @RequestBody TerminalForm f) {
        return servico.atualizar(usuario.barId(), id, f);
    }

    /** Terminal deste computador (cabeçalho X-Terminal / código): 204 se ainda não existe. */
    @GetMapping("/terminais/codigo/{codigo}")
    @PreAuthorize("hasAuthority('CONFIG_VER')")
    ResponseEntity<Terminal> porCodigo(@PathVariable String codigo) {
        return servico.porCodigo(usuario.barId(), codigo).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PutMapping("/terminais/codigo/{codigo}/impressoras")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Terminal configurarImpressoras(@PathVariable String codigo, @RequestBody ConfigImpressora f) {
        return servico.configurarImpressoras(usuario.barId(), codigo, f);
    }

    @DeleteMapping("/terminais/{id}")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/terminais/{id}/token")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    TokenGerado token(@PathVariable UUID id) {
        return servico.gerarToken(usuario.barId(), id);
    }

    @PostMapping("/terminais/{id}/teste")
    @PreAuthorize("hasAuthority('CONFIG_VER')")
    ResponseEntity<Void> teste(@PathVariable UUID id) {
        servico.teste(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ agente
    @GetMapping("/agente/trabalhos")
    List<Trabalho> pendentes(@RequestHeader("X-Token-Terminal") String token, @RequestParam(defaultValue = "5") int limite) {
        return servico.pendentes(token, limite);
    }

    @PostMapping("/agente/impressoras")
    ResponseEntity<Void> impressoras(@RequestHeader("X-Token-Terminal") String token, @RequestBody ImpressorasDoAgente f) {
        servico.registrarImpressoras(token, f.impressoras());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/agente/trabalhos/{id}/impresso")
    ResponseEntity<Void> impresso(@RequestHeader("X-Token-Terminal") String token, @PathVariable UUID id) {
        servico.concluir(token, id, true, null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/agente/trabalhos/{id}/falha")
    ResponseEntity<Void> falha(@RequestHeader("X-Token-Terminal") String token, @PathVariable UUID id, @RequestBody(required = false) Falha f) {
        servico.concluir(token, id, false, f == null ? null : f.erro());
        return ResponseEntity.noContent().build();
    }
}
