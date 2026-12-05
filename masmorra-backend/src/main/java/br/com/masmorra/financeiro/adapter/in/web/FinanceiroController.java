package br.com.masmorra.financeiro.adapter.in.web;

import br.com.masmorra.financeiro.application.service.FinanceiroServico;
import br.com.masmorra.financeiro.domain.model.Financeiro.Calor;
import br.com.masmorra.financeiro.domain.model.Financeiro.ContasPagar;
import br.com.masmorra.financeiro.domain.model.Financeiro.Despesa;
import br.com.masmorra.financeiro.domain.model.Financeiro.DespesaForm;
import br.com.masmorra.financeiro.domain.model.Financeiro.Dia;
import br.com.masmorra.financeiro.domain.model.Financeiro.Fechamento;
import br.com.masmorra.financeiro.domain.model.Financeiro.MetaForm;
import br.com.masmorra.financeiro.domain.model.Financeiro.Pagamento;
import br.com.masmorra.financeiro.domain.model.Financeiro.Periodo;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorCategoria;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorProduto;
import br.com.masmorra.financeiro.domain.model.Financeiro.RelatorioPerdas;
import br.com.masmorra.financeiro.domain.model.Financeiro.ResumoMes;
import br.com.masmorra.financeiro.domain.model.Financeiro.SemMovimento;
import br.com.masmorra.financeiro.domain.model.Financeiro.TurnoCaixa;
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

/** Despesas e relatórios. Período: {@code de} e {@code ate} em ISO-8601 (ex.: 2026-12-03T03:00:00Z), fim exclusivo. */
@RestController
class FinanceiroController {

    private final FinanceiroServico servico;
    private final UsuarioAutenticado usuario;

    FinanceiroController(FinanceiroServico servico, UsuarioAutenticado usuario) {
        this.servico = servico;
        this.usuario = usuario;
    }

    private static Periodo periodo(String de, String ate) {
        try {
            return FinanceiroServico.periodo(Instant.parse(de), Instant.parse(ate));
        } catch (DateTimeParseException | NullPointerException e) {
            throw ValidacaoException.campo("periodo", "Período inválido.");
        }
    }

    @GetMapping("/despesas")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<Despesa> despesas(@RequestParam String de, @RequestParam String ate) {
        return servico.despesas(usuario.barId(), periodo(de, ate));
    }

    @PostMapping("/despesas")
    @PreAuthorize("hasAuthority('FINANCEIRO_CRIAR')")
    ResponseEntity<Despesa> criar(@RequestBody DespesaForm f) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servico.criarDespesa(usuario.barId(), f, usuario.nome()));
    }

    @PutMapping("/despesas/{id}")
    @PreAuthorize("hasAuthority('FINANCEIRO_CRIAR')")
    Despesa editar(@PathVariable UUID id, @RequestBody DespesaForm f) {
        return servico.editarDespesa(usuario.barId(), id, f);
    }

    /** Corpo opcional {@code {"pagoEm": "..."}}; sem ele, paga agora. */
    @PostMapping("/despesas/{id}/pagar")
    @PreAuthorize("hasAuthority('FINANCEIRO_CRIAR')")
    Despesa pagar(@PathVariable UUID id, @RequestBody(required = false) Pagamento pagamento) {
        return servico.pagar(usuario.barId(), id, pagamento);
    }

    @PostMapping("/despesas/{id}/desfazer-pagamento")
    @PreAuthorize("hasAuthority('FINANCEIRO_CRIAR')")
    Despesa desfazerPagamento(@PathVariable UUID id) {
        return servico.desfazerPagamento(usuario.barId(), id);
    }

    /** Pendentes (todas) + pagas no período, com os totais (vencido, próximos 7 dias, pago no período). */
    @GetMapping("/contas-pagar")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    ContasPagar contasPagar(@RequestParam String de, @RequestParam String ate) {
        return servico.contasPagar(usuario.barId(), periodo(de, ate));
    }

    /** Meta, realizado, ritmo e ponto de equilíbrio do mês ({@code mes} = AAAA-MM). */
    @GetMapping("/financeiro/mes")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    ResumoMes mes(@RequestParam String mes) {
        return servico.resumoMes(usuario.barId(), FinanceiroServico.mes(mes));
    }

    /** {@code {"mes": "2026-12", "valor": 60000}}; valor vazio ou zero apaga a meta. */
    @PutMapping("/financeiro/meta")
    @PreAuthorize("hasAuthority('FINANCEIRO_CRIAR')")
    ResumoMes meta(@RequestBody MetaForm f) {
        return servico.salvarMeta(usuario.barId(), f);
    }

    @DeleteMapping("/despesas/{id}")
    @PreAuthorize("hasAuthority('FINANCEIRO_EXCLUIR')")
    ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servico.excluirDespesa(usuario.barId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/relatorios/fechamento")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    Fechamento fechamento(@RequestParam String de, @RequestParam String ate) {
        return servico.fechamento(usuario.barId(), periodo(de, ate));
    }

    @GetMapping("/relatorios/dias")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<Dia> dias(@RequestParam String de, @RequestParam String ate) {
        return servico.porDia(usuario.barId(), periodo(de, ate));
    }

    @GetMapping("/relatorios/produtos")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<PorProduto> produtos(@RequestParam String de, @RequestParam String ate, @RequestParam(required = false) UUID categoriaId) {
        return servico.porProduto(usuario.barId(), periodo(de, ate), categoriaId);
    }

    @GetMapping("/relatorios/categorias")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<PorCategoria> categorias(@RequestParam String de, @RequestParam String ate) {
        return servico.porCategoria(usuario.barId(), periodo(de, ate));
    }

    @GetMapping("/relatorios/perdas")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    RelatorioPerdas perdas(@RequestParam String de, @RequestParam String ate) {
        return servico.perdas(usuario.barId(), periodo(de, ate));
    }

    @GetMapping("/relatorios/mapa-calor")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<Calor> mapaCalor(@RequestParam String de, @RequestParam String ate) {
        return servico.mapaCalor(usuario.barId(), periodo(de, ate));
    }

    /** Turnos de caixa abertos no período, com a diferença do fechamento. */
    @GetMapping("/relatorios/caixas")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<TurnoCaixa> caixas(@RequestParam String de, @RequestParam String ate) {
        return servico.caixas(usuario.barId(), periodo(de, ate));
    }

    @GetMapping("/relatorios/sem-movimento")
    @PreAuthorize("hasAuthority('FINANCEIRO_VER')")
    List<SemMovimento> semMovimento(@RequestParam String de, @RequestParam String ate) {
        return servico.semMovimento(usuario.barId(), periodo(de, ate));
    }
}
