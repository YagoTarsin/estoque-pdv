package br.com.masmorra.estoque.adapter.in.web;

import br.com.masmorra.estoque.application.service.ProdutoServico;
import br.com.masmorra.estoque.domain.model.Estoque.EntradaForm;
import br.com.masmorra.estoque.domain.model.Estoque.CentroCustoForm;
import br.com.masmorra.estoque.domain.model.Estoque.ItemContagem;
import br.com.masmorra.estoque.domain.model.Estoque.Movimento;
import br.com.masmorra.estoque.domain.model.Estoque.PerdaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Produto;
import br.com.masmorra.estoque.domain.model.Estoque.ProdutoDetalhe;
import br.com.masmorra.estoque.domain.model.Estoque.ProdutoForm;
import br.com.masmorra.estoque.domain.model.Estoque.ResultadoContagem;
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

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Inventário: produtos, entrada de mercadoria, perdas e contagem. */
@RestController
class ProdutoController {

    record ContagemRequest(List<ItemContagem> itens) {
    }

    private final ProdutoServico servico;
    private final UsuarioAutenticado usuario;

    ProdutoController(ProdutoServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    /** {@code tipos}: lista separada por vírgula (PRODUTO, COMPOSTO, INSUMO, CHOPP); vazio = todos. */
    @GetMapping("/produtos")
    @PreAuthorize("hasAnyAuthority('ESTOQUE_VER', 'CONFIG_VER')")
    List<Produto> listar(@RequestParam(required = false) String busca, @RequestParam(required = false) UUID categoriaId,
                         @RequestParam(required = false) String tipos) {
        List<String> lista = tipos == null || tipos.isBlank() ? List.of()
                : Arrays.stream(tipos.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
        return servico.listar(usuario.barId(), busca, categoriaId, lista);
    }

    @GetMapping("/produtos/{id}")
    @PreAuthorize("hasAnyAuthority('ESTOQUE_VER', 'CONFIG_VER')")
    ProdutoDetalhe detalhe(@PathVariable UUID id) {
        return servico.detalhe(usuario.barId(), id);
    }

    @GetMapping("/produtos/{id}/movimentos")
    @PreAuthorize("hasAuthority('ESTOQUE_VER')")
    List<Movimento> movimentos(@PathVariable UUID id) {
        return servico.movimentos(usuario.barId(), id);
    }

    @PostMapping("/produtos")
    @PreAuthorize("hasAuthority('ESTOQUE_CRIAR')")
    ResponseEntity<ProdutoDetalhe> criar(@RequestBody ProdutoForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), f, usuario.nome()));
    }

    @PutMapping("/produtos/{id}")
    @PreAuthorize("hasAuthority('ESTOQUE_EDITAR')")
    ProdutoDetalhe atualizar(@PathVariable UUID id, @RequestBody ProdutoForm f) {
        return servico.atualizar(usuario.barId(), id, f);
    }

    /** Configurações → Gerenciar cozinha. */
    @PutMapping("/produtos/{id}/centro-custo")
    @PreAuthorize("hasAuthority('CONFIG_EDITAR')")
    Produto centroCusto(@PathVariable UUID id, @RequestBody CentroCustoForm f) {
        return servico.centroCusto(usuario.barId(), id, f.centroCusto());
    }

    @DeleteMapping("/produtos/{id}")
    @PreAuthorize("hasAuthority('ESTOQUE_EXCLUIR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/produtos/{id}/entradas")
    @PreAuthorize("hasAuthority('ESTOQUE_CRIAR')")
    Produto entrada(@PathVariable UUID id, @RequestBody EntradaForm f) {
        return servico.entrada(usuario.barId(), id, f, usuario.nome());
    }

    @PostMapping("/produtos/{id}/perdas")
    @PreAuthorize("hasAuthority('ESTOQUE_CRIAR')")
    Produto perda(@PathVariable UUID id, @RequestBody PerdaForm f) {
        return servico.perda(usuario.barId(), id, f, usuario.nome());
    }

    @PostMapping("/contagens")
    @PreAuthorize("hasAuthority('ESTOQUE_EDITAR')")
    ResultadoContagem contagem(@RequestBody ContagemRequest req) {
        return servico.contagem(usuario.barId(), req.itens(), usuario.nome());
    }
}
