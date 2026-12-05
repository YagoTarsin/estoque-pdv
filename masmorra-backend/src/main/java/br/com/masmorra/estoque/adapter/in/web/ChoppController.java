package br.com.masmorra.estoque.adapter.in.web;

import br.com.masmorra.estoque.application.service.ChoppServico;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilForm;
import br.com.masmorra.estoque.domain.model.Estoque.CascoForm;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.ChoppForm;
import br.com.masmorra.estoque.domain.model.Estoque.DoseForm;
import br.com.masmorra.estoque.domain.model.Estoque.HistoricoChopp;
import br.com.masmorra.estoque.domain.model.Estoque.MedicaoForm;
import br.com.masmorra.estoque.domain.model.Estoque.Troca;
import br.com.masmorra.estoque.domain.model.Estoque.TrocaForm;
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
 * Chopp: cadastro (copos, barril padrão, perda normal), barris (fila e torneira), troca com o desperdício do barril,
 * medição, casco e histórico de rendimento. Ver e operar o dia a dia é do estoque; cadastrar é de configuração.
 */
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

    @GetMapping("/chopps/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    Chopp buscar(@PathVariable UUID id) {
        return servico.buscar(usuario.barId(), id);
    }

    @PostMapping("/chopps")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Chopp> criar(@RequestBody ChoppForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criar(usuario.barId(), f, usuario.nome()));
    }

    @PutMapping("/chopps/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp atualizar(@PathVariable UUID id, @RequestBody ChoppForm f) {
        return servico.atualizar(usuario.barId(), id, f);
    }

    @DeleteMapping("/chopps/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluir(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/chopps/{id}/doses")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp adicionarDose(@PathVariable UUID id, @RequestBody DoseForm f) {
        return servico.adicionarDose(usuario.barId(), id, f);
    }

    @PutMapping("/chopps/{id}/doses/{doseId}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp atualizarDose(@PathVariable UUID id, @PathVariable UUID doseId, @RequestBody DoseForm f) {
        return servico.atualizarDose(usuario.barId(), id, doseId, f);
    }

    @DeleteMapping("/chopps/{id}/doses/{doseId}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp removerDose(@PathVariable UUID id, @PathVariable UUID doseId) {
        return servico.removerDose(usuario.barId(), id, doseId);
    }

    // ------------------------------------------------------------------ dia a dia
    @PostMapping("/chopps/{id}/barris")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_CRIAR')")
    Chopp adicionarBarris(@PathVariable UUID id, @RequestBody BarrilForm f) {
        return servico.adicionarBarris(usuario.barId(), id, f, usuario.nome());
    }

    @DeleteMapping("/barris/{id}")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp removerBarril(@PathVariable UUID id) {
        return servico.removerBarril(usuario.barId(), id, usuario.nome());
    }

    @GetMapping("/chopps/{id}/troca/previa")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Troca previa(@PathVariable UUID id, @RequestParam(required = false) String motivo,
                 @RequestParam(required = false) String trocadoEm, @RequestParam(defaultValue = "false") boolean semProximo) {
        return servico.previaTroca(usuario.barId(), id, motivo, trocadoEm == null || trocadoEm.isBlank() ? null : instante(trocadoEm, "trocadoEm"),
                semProximo);
    }

    @PostMapping("/chopps/{id}/troca")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Troca trocar(@PathVariable UUID id, @RequestBody TrocaForm f) {
        return servico.trocar(usuario.barId(), id, f, usuario.nome());
    }

    @PostMapping("/chopps/{id}/desfazer-troca")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp desfazerTroca(@PathVariable UUID id) {
        return servico.desfazerTroca(usuario.barId(), id, usuario.nome());
    }

    @PostMapping("/barris/{id}/medicoes")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    Chopp medir(@PathVariable UUID id, @RequestBody MedicaoForm f) {
        return servico.medir(usuario.barId(), id, f, usuario.nome());
    }

    @PutMapping("/barris/{id}/casco")
    @PreAuthorize("hasAnyAuthority('CONFIG_EDITAR', 'ESTOQUE_EDITAR')")
    ResponseEntity<Void> casco(@PathVariable UUID id, @RequestBody CascoForm f) {
        servico.casco(usuario.barId(), id, Boolean.TRUE.equals(f.devolvido()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/chopps/historico")
    @PreAuthorize("hasAnyAuthority('CONFIG_VER', 'ESTOQUE_VER')")
    HistoricoChopp historico(@RequestParam String de, @RequestParam String ate, @RequestParam(required = false) UUID choppId) {
        return servico.historico(usuario.barId(), instante(de, "de"), instante(ate, "ate"), choppId);
    }

    private static Instant instante(String texto, String campo) {
        try {
            return Instant.parse(texto);
        } catch (DateTimeParseException e) {
            throw ValidacaoException.campo(campo, "Data inválida.");
        }
    }
}
