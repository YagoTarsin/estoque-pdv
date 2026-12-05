package br.com.masmorra.caixa.application.service;

import br.com.masmorra.caixa.application.port.out.CaixaRepositorio;
import br.com.masmorra.caixa.domain.model.Caixa;
import br.com.masmorra.caixa.domain.model.Caixa.AberturaForm;
import br.com.masmorra.caixa.domain.model.Caixa.Detalhe;
import br.com.masmorra.caixa.domain.model.Caixa.FechamentoForm;
import br.com.masmorra.caixa.domain.model.Caixa.MovimentoForm;
import br.com.masmorra.caixa.domain.model.Caixa.Turno;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Um único caixa aberto por bar (o mesmo para todos os terminais). */
@Service
public class CaixaServico {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    public static final int DIAS_HISTORICO = 7;

    private final CaixaRepositorio repo;

    public CaixaServico(CaixaRepositorio repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public Optional<Detalhe> atual(UUID bar) {
        return repo.aberto(bar).map(this::detalhar);
    }

    @Transactional(readOnly = true)
    public Detalhe detalhe(UUID bar, UUID id) {
        return detalhar(buscar(bar, id));
    }

    /** Caixas abertos desde o início do dia, {@value #DIAS_HISTORICO} dias atrás, do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<Detalhe> historico(UUID bar) {
        Instant inicio = LocalDate.now(FUSO).minusDays(DIAS_HISTORICO).atStartOfDay(FUSO).toInstant();
        return repo.desde(bar, inicio).stream().map(this::detalhar).toList();
    }

    @Transactional
    public Detalhe abrir(UUID bar, AberturaForm f, String usuario) {
        new Validador().naoNegativo("trocoInicial", f.trocoInicial(), "Informe o troco inicial (pode ser zero).").lancar();
        if (repo.aberto(bar).isPresent()) throw new ConflitoNegocioException("Já existe um caixa aberto.");
        UUID id = Ids.novo();
        String operador = Validador.limpo(f.operador()) == null ? usuario : Validador.limpo(f.operador());
        repo.abrir(bar, id, f.trocoInicial(), operador.length() > 80 ? operador.substring(0, 80) : operador, usuario);
        return detalhar(buscar(bar, id));
    }

    @Transactional
    public Detalhe movimentar(UUID bar, UUID id, MovimentoForm f, String usuario) {
        Turno t = buscar(bar, id);
        if (!"ABERTO".equals(t.situacao())) throw new NegocioException("O caixa já está fechado.");
        new Validador().entre("tipo", f.tipo(), Set.of("SANGRIA", "REFORCO"), "Escolha sangria ou reforço.")
                .positivo("valor", f.valor(), "Informe o valor.").texto("motivo", f.motivo(), 200, null).lancar();
        repo.registrarMovimento(id, Ids.novo(), f.tipo(), f.valor(), Validador.limpo(f.motivo()), usuario);
        return detalhar(buscar(bar, id));
    }

    @Transactional
    public Detalhe fechar(UUID bar, UUID id, FechamentoForm f, String usuario) {
        Turno t = buscar(bar, id);
        if (!"ABERTO".equals(t.situacao())) throw new NegocioException("O caixa já está fechado.");
        new Validador().naoNegativo("declaradoDinheiro", f.declaradoDinheiro(), "Informe o dinheiro contado.")
                .naoNegativo("declaradoCartao", f.declaradoCartao(), "Informe o total de cartão.")
                .naoNegativo("declaradoPix", f.declaradoPix(), "Informe o total de Pix.")
                .texto("observacao", f.observacao(), 500, null).lancar();
        repo.fechar(bar, id, f.declaradoDinheiro(), f.declaradoCartao(), f.declaradoPix(), Validador.limpo(f.observacao()), usuario,
                t.version());
        return detalhar(buscar(bar, id));
    }

    private Detalhe detalhar(Turno t) {
        return new Detalhe(t, Caixa.resumir(t, repo.totais(t.id())), repo.movimentos(t.id()));
    }

    private Turno buscar(UUID bar, UUID id) {
        return repo.turno(bar, id).orElseThrow(() -> new NaoEncontradoException("Caixa não encontrado"));
    }

}
