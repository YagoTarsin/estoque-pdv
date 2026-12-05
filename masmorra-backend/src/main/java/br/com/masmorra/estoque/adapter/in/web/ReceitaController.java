package br.com.masmorra.estoque.adapter.in.web;

import br.com.masmorra.estoque.application.service.ReceitaServico;
import br.com.masmorra.estoque.domain.model.Receitas.Adicional;
import br.com.masmorra.estoque.domain.model.Receitas.AdicionalForm;
import br.com.masmorra.estoque.domain.model.Receitas.CompraForm;
import br.com.masmorra.estoque.domain.model.Receitas.EntradaForm;
import br.com.masmorra.estoque.domain.model.Receitas.Ingrediente;
import br.com.masmorra.estoque.domain.model.Receitas.ProducaoForm;
import br.com.masmorra.estoque.domain.model.Receitas.Receita;
import br.com.masmorra.estoque.domain.model.Receitas.ReceitaForm;
import br.com.masmorra.estoque.domain.model.Receitas.RelatorioConsumo;
import br.com.masmorra.shared.domain.ValidacaoException;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

/**
 * Drinks, porções e pré-preparos (fichas com fator de correção, produção), adicionais, ingredientes (compra pela
 * embalagem, entrada com validade, descarte do vencido) e o consumo teórico x real.
 */
@RestController
class ReceitaController {

    private final ReceitaServico servico;
    private final UsuarioAutenticado usuario;

    ReceitaController(ReceitaServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    // ------------------------------------------------------------------ receitas
    @GetMapping("/receitas")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    List<Receita> listar(@RequestParam(required = false) String grupo) {
        return servico.listar(usuario.barId(), grupo);
    }

    @GetMapping("/receitas/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    Receita buscar(@PathVariable UUID id) {
        return servico.buscar(usuario.barId(), id);
    }

    @PostMapping("/receitas")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Receita> criar(@RequestBody ReceitaForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), f));
    }

    @PutMapping("/receitas/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Receita atualizar(@PathVariable UUID id, @RequestBody ReceitaForm f) {
        return servico.atualizar(usuario.barId(), id, f);
    }

    @DeleteMapping("/receitas/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/receitas/{id}/producoes")
    @PreAuthorize("hasAnyAuthority('ESTOQUE_CRIAR', 'ESTOQUE_EDITAR')")
    Receita produzir(@PathVariable UUID id, @RequestBody ProducaoForm f) {
        return servico.produzir(usuario.barId(), id, f, usuario.nome());
    }

    // ------------------------------------------------------------------ adicionais
    @GetMapping("/adicionais")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    List<Adicional> adicionais() {
        return servico.adicionais(usuario.barId());
    }

    @PostMapping("/adicionais")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Adicional> criarAdicional(@RequestBody AdicionalForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criarAdicional(usuario.barId(), f));
    }

    @PutMapping("/adicionais/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Adicional atualizarAdicional(@PathVariable UUID id, @RequestBody AdicionalForm f) {
        return servico.atualizarAdicional(usuario.barId(), id, f);
    }

    @DeleteMapping("/adicionais/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Void> excluirAdicional(@PathVariable UUID id) {
        servico.excluirAdicional(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ ingredientes
    @GetMapping("/ingredientes")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    List<Ingrediente> ingredientes() {
        return servico.ingredientes(usuario.barId());
    }

    @PutMapping("/ingredientes/{id}/compra")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Ingrediente compra(@PathVariable UUID id, @RequestBody CompraForm f) {
        return servico.compra(usuario.barId(), id, f);
    }

    @PostMapping("/ingredientes/{id}/entradas")
    @PreAuthorize("hasAuthority('ESTOQUE_CRIAR')")
    Ingrediente entrada(@PathVariable UUID id, @RequestBody EntradaForm f) {
        return servico.entrada(usuario.barId(), id, f, usuario.nome());
    }

    @PostMapping("/lotes/{id}/descartar")
    @PreAuthorize("hasAuthority('ESTOQUE_CRIAR')")
    Ingrediente descartar(@PathVariable UUID id) {
        return servico.descartarLote(usuario.barId(), id, usuario.nome());
    }

    @GetMapping("/relatorios/consumo")
    @PreAuthorize("hasAnyAuthority('ESTOQUE_VER', 'FINANCEIRO_VER')")
    RelatorioConsumo consumo(@RequestParam String de, @RequestParam String ate) {
        try {
            return servico.consumo(usuario.barId(), Instant.parse(de), Instant.parse(ate));
        } catch (DateTimeParseException e) {
            throw ValidacaoException.campo("de", "Período inválido.");
        }
    }
}
