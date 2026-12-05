package br.com.masmorra.caixa.adapter.in.web;

import br.com.masmorra.caixa.application.service.CaixaServico;
import br.com.masmorra.caixa.domain.model.Caixa.AberturaForm;
import br.com.masmorra.caixa.domain.model.Caixa.Detalhe;
import br.com.masmorra.caixa.domain.model.Caixa.FechamentoForm;
import br.com.masmorra.caixa.domain.model.Caixa.MovimentoForm;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/caixa")
class CaixaController {

    private final CaixaServico servico;
    private final UsuarioAutenticado usuario;

    CaixaController(CaixaServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    /** Caixa aberto com o resumo; 204 se não houver. Qualquer usuário logado vê se está aberto (chip da barra lateral). */
    @GetMapping("/atual")
    ResponseEntity<Detalhe> atual() {
        return servico.atual(usuario.barId()).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/historico")
    @PreAuthorize("hasAuthority('CAIXA_HISTORICO')")
    List<Detalhe> historico() {
        return servico.historico(usuario.barId());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CAIXA_VER')")
    Detalhe detalhe(@PathVariable UUID id) {
        return servico.detalhe(usuario.barId(), id);
    }

    @PostMapping("/abrir")
    @PreAuthorize("hasAuthority('CAIXA_ABRIR')")
    Detalhe abrir(@RequestBody AberturaForm f) {
        return servico.abrir(usuario.barId(), f, usuario.nome());
    }

    @PostMapping("/{id}/movimentos")
    @PreAuthorize("hasAuthority('CAIXA_MOVIMENTAR')")
    Detalhe movimentar(@PathVariable UUID id, @RequestBody MovimentoForm f) {
        return servico.movimentar(usuario.barId(), id, f, usuario.nome());
    }

    @PostMapping("/{id}/fechar")
    @PreAuthorize("hasAuthority('CAIXA_FECHAR')")
    Detalhe fechar(@PathVariable UUID id, @RequestBody FechamentoForm f) {
        return servico.fechar(usuario.barId(), id, f, usuario.nome());
    }
}
