package br.com.masmorra.conta.adapter.in.web;

import br.com.masmorra.conta.application.service.ContaServico;
import br.com.masmorra.conta.domain.model.Conta.AlteracaoForm;
import br.com.masmorra.conta.domain.model.Conta.ContaForm;
import br.com.masmorra.conta.domain.model.Conta.Detalhe;
import br.com.masmorra.conta.domain.model.Conta.Fechamento;
import br.com.masmorra.conta.domain.model.Conta.FechamentoForm;
import br.com.masmorra.conta.domain.model.Conta.LancamentoForm;
import br.com.masmorra.conta.domain.model.Conta.PerdaForm;
import br.com.masmorra.conta.domain.model.Conta.Resumo;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/contas")
class ContaController {

    private final ContaServico servico;
    private final UsuarioAutenticado usuario;

    ContaController(ContaServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    private ContaServico.Operador op() {
        return new ContaServico.Operador(usuario.barId(), usuario.nome(), usuario.terminal().orElse(null), usuario.pode("VENDAS_DESCONTO"));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('CONTAS_VER')")
    List<Resumo> abertas() {
        return servico.abertas(usuario.barId());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CONTAS_VER')")
    Detalhe detalhe(@PathVariable UUID id) {
        return servico.detalhe(usuario.barId(), id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CONTAS_CRIAR')")
    ResponseEntity<Detalhe> abrir(@RequestBody ContaForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.abrir(op(), f));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CONTAS_EDITAR')")
    Detalhe atualizar(@PathVariable UUID id, @RequestBody ContaForm f) {
        return servico.atualizar(usuario.barId(), id, f);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CONTAS_EXCLUIR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/itens")
    @PreAuthorize("hasAuthority('CONTAS_CRIAR')")
    Detalhe lancar(@PathVariable UUID id, @RequestBody LancamentoForm f) {
        return servico.lancar(op(), id, f);
    }

    @PatchMapping("/{id}/itens/{itemId}")
    @PreAuthorize("hasAuthority('CONTAS_EDITAR')")
    Detalhe alterar(@PathVariable UUID id, @PathVariable UUID itemId, @RequestBody AlteracaoForm f) {
        return servico.alterarQuantidade(op(), id, itemId, f.delta());
    }

    @DeleteMapping("/{id}/itens/{itemId}")
    @PreAuthorize("hasAuthority('CONTAS_EDITAR')")
    Detalhe remover(@PathVariable UUID id, @PathVariable UUID itemId) {
        return servico.remover(op(), id, itemId);
    }

    @PostMapping("/{id}/fechar")
    @PreAuthorize("hasAuthority('CONTAS_FECHAR')")
    Fechamento fechar(@PathVariable UUID id, @RequestBody FechamentoForm f) {
        return servico.fechar(op(), id, f);
    }

    @PostMapping("/{id}/perda")
    @PreAuthorize("hasAuthority('CONTAS_EXCLUIR')")
    Detalhe perda(@PathVariable UUID id, @RequestBody PerdaForm f) {
        return servico.fecharComoPerda(op(), id, f);
    }
}
