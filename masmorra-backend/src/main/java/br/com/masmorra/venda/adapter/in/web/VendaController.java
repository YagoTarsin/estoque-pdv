package br.com.masmorra.venda.adapter.in.web;

import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import br.com.masmorra.venda.application.service.VendaServico;
import br.com.masmorra.venda.domain.model.Venda.CancelamentoForm;
import br.com.masmorra.venda.domain.model.Venda.Catalogo;
import br.com.masmorra.venda.domain.model.Venda.Detalhe;
import br.com.masmorra.venda.domain.model.Venda.NovaVendaForm;
import br.com.masmorra.venda.domain.model.Venda.Resumo;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
class VendaController {

    private final VendaServico servico;
    private final UsuarioAutenticado usuario;

    VendaController(VendaServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    /** Catálogo do PDV (balcão, contas e celular do garçom). */
    @GetMapping("/pdv/catalogo")
    @PreAuthorize("hasAnyAuthority('VENDAS_VER', 'CONTAS_VER')")
    Catalogo catalogo() {
        return servico.catalogo(usuario.barId());
    }

    @PostMapping("/vendas")
    @PreAuthorize("hasAuthority('VENDAS_CRIAR')")
    ResponseEntity<Detalhe> registrar(@RequestBody NovaVendaForm f) {
        VendaServico.Contexto ctx = new VendaServico.Contexto(usuario.barId(), usuario.nome(), usuario.terminal().orElse(null),
                usuario.pode("VENDAS_DESCONTO"));
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.registrar(ctx, f));
    }

    @GetMapping("/vendas/ultimas")
    @PreAuthorize("hasAnyAuthority('VENDAS_VER', 'FINANCEIRO_VER')")
    List<Resumo> ultimas(@RequestParam(defaultValue = "20") int limite) {
        return servico.ultimas(usuario.barId(), limite);
    }

    /** "Vendas da noite": todas as vendas do turno de caixa informado. */
    @GetMapping("/vendas/turno/{turnoId}")
    @PreAuthorize("hasAnyAuthority('FINANCEIRO_VER', 'CAIXA_VER')")
    List<Resumo> doTurno(@PathVariable UUID turnoId) {
        return servico.doTurno(usuario.barId(), turnoId);
    }

    @GetMapping("/vendas/{id}")
    @PreAuthorize("hasAnyAuthority('VENDAS_VER', 'FINANCEIRO_VER')")
    Detalhe detalhe(@PathVariable UUID id) {
        return servico.detalhe(usuario.barId(), id);
    }

    @PostMapping("/vendas/{id}/cancelar")
    @PreAuthorize("hasAuthority('VENDAS_CANCELAR')")
    Detalhe cancelar(@PathVariable UUID id, @RequestBody(required = false) CancelamentoForm f) {
        return servico.cancelar(usuario.barId(), id, f, usuario.nome());
    }
}
