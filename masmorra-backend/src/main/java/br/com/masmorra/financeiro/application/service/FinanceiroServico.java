package br.com.masmorra.financeiro.application.service;

import br.com.masmorra.financeiro.application.port.out.FinanceiroRepositorio;
import br.com.masmorra.financeiro.domain.model.Financeiro;
import br.com.masmorra.financeiro.domain.model.Financeiro.Calor;
import br.com.masmorra.financeiro.domain.model.Financeiro.ContasPagar;
import br.com.masmorra.financeiro.domain.model.Financeiro.Despesa;
import br.com.masmorra.financeiro.domain.model.Financeiro.DespesaForm;
import br.com.masmorra.financeiro.domain.model.Financeiro.Dia;
import br.com.masmorra.financeiro.domain.model.Financeiro.Fechamento;
import br.com.masmorra.financeiro.domain.model.Financeiro.MetaForm;
import br.com.masmorra.financeiro.domain.model.Financeiro.Pagamento;
import br.com.masmorra.financeiro.domain.model.Financeiro.Perda;
import br.com.masmorra.financeiro.domain.model.Financeiro.Periodo;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorCategoria;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorProduto;
import br.com.masmorra.financeiro.domain.model.Financeiro.RelatorioPerdas;
import br.com.masmorra.financeiro.domain.model.Financeiro.ResumoMes;
import br.com.masmorra.financeiro.domain.model.Financeiro.SemMovimento;
import br.com.masmorra.financeiro.domain.model.Financeiro.TurnoCaixa;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

@Service
public class FinanceiroServico {

    private static final Duration MAXIMO = Duration.ofDays(400);

    private final FinanceiroRepositorio repo;

    public FinanceiroServico(FinanceiroRepositorio repo) {
        this.repo = repo;
    }

    public static Periodo periodo(Instant de, Instant ate) {
        if (de == null || ate == null) throw ValidacaoException.campo("periodo", "Informe o início e o fim do período.");
        if (!ate.isAfter(de)) throw ValidacaoException.campo("periodo", "O fim precisa ser depois do início.");
        if (Duration.between(de, ate).compareTo(MAXIMO) > 0) throw ValidacaoException.campo("periodo", "Período máximo de 400 dias.");
        return new Periodo(de, ate);
    }

    // ------------------------------------------------------------------ despesas
    @Transactional(readOnly = true)
    public List<Despesa> despesas(UUID bar, Periodo p) {
        return repo.despesas(bar, p);
    }

    @Transactional(readOnly = true)
    public ContasPagar contasPagar(UUID bar, Periodo p) {
        return Financeiro.contasPagar(repo.pendentes(bar), repo.despesas(bar, p), repo.hoje(bar));
    }

    /**
     * Sem vencimento e sem "pago" = despesa paga agora (como antes). Com {@code pago} = false fica pendente até pagar.
     * Recorrente: a própria despesa abre a recorrência (recorrencia_id = id).
     */
    @Transactional
    public Despesa criarDespesa(UUID bar, DespesaForm f, String usuario) {
        validar(f);
        UUID id = Ids.novo();
        Instant agora = Instant.now();
        boolean pago = f.pago() == null ? f.vencimento() == null : f.pago();
        Instant pagoEm = pago ? (f.ocorridaEm() == null ? agora : f.ocorridaEm()) : null;
        LocalDate vencimento = f.vencimento() != null ? f.vencimento()
                : LocalDate.ofInstant(pagoEm != null ? pagoEm : agora, fuso(bar));
        boolean recorrente = Boolean.TRUE.equals(f.recorrente());
        repo.inserirDespesa(bar, id, Validador.limpo(f.descricao()), f.categoria(), f.valor(),
                f.ocorridaEm() == null ? agora : f.ocorridaEm(), vencimento, pagoEm, recorrente, recorrente ? id : null,
                Validador.limpo(f.observacao()), usuario);
        if (pagoEm != null && recorrente) gerarProxima(bar, id);
        return repo.despesa(bar, id).orElseThrow();
    }

    @Transactional
    public Despesa editarDespesa(UUID bar, UUID id, DespesaForm f) {
        repo.despesa(bar, id).orElseThrow(() -> new NaoEncontradoException("Despesa não encontrada"));
        validar(f);
        new Validador().obrigatorio("vencimento", f.vencimento(), "Informe o vencimento.")
                .obrigatorio("version", f.version(), "Versão ausente.").lancar();
        repo.atualizarDespesa(bar, id, Validador.limpo(f.descricao()), f.categoria(), f.valor(), f.vencimento(),
                Boolean.TRUE.equals(f.recorrente()), Validador.limpo(f.observacao()), f.version());
        return repo.despesa(bar, id).orElseThrow();
    }

    /** Marca como paga (agora ou na data informada). Recorrente: já deixa a do mês seguinte pendente. */
    @Transactional
    public Despesa pagar(UUID bar, UUID id, Pagamento pagamento) {
        Despesa d = repo.despesa(bar, id).orElseThrow(() -> new NaoEncontradoException("Despesa não encontrada"));
        if (d.pagoEm() != null) throw new NegocioException("Esta despesa já está paga.");
        Instant quando = pagamento == null || pagamento.pagoEm() == null ? Instant.now() : pagamento.pagoEm();
        if (quando.isAfter(Instant.now().plusSeconds(60))) throw ValidacaoException.campo("pagoEm", "O pagamento não pode ser no futuro.");
        repo.pagar(bar, id, quando);
        if (d.recorrente()) gerarProxima(bar, id);
        return repo.despesa(bar, id).orElseThrow();
    }

    @Transactional
    public Despesa desfazerPagamento(UUID bar, UUID id) {
        Despesa d = repo.despesa(bar, id).orElseThrow(() -> new NaoEncontradoException("Despesa não encontrada"));
        if (d.pagoEm() == null) throw new NegocioException("Esta despesa não está paga.");
        repo.desfazerPagamento(bar, id);
        return repo.despesa(bar, id).orElseThrow();
    }

    /** Cria a parcela do mês seguinte, pendente, se ainda não existir. */
    private void gerarProxima(UUID bar, UUID id) {
        Despesa d = repo.despesa(bar, id).orElseThrow();
        UUID recorrencia = repo.recorrencia(bar, id);
        if (recorrencia == null) return;
        LocalDate proximo = Financeiro.proximoVencimento(d.vencimento());
        if (repo.existeParcela(bar, recorrencia, proximo)) return;
        repo.inserirDespesa(bar, Ids.novo(), d.descricao(), d.categoria(), d.valor(), Instant.now(), proximo, null, true, recorrencia,
                d.observacao(), d.usuario());
    }

    private static void validar(DespesaForm f) {
        new Validador().texto("descricao", f.descricao(), 200, "Informe a descrição.")
                .entre("categoria", f.categoria(), Financeiro.CATEGORIAS_DESPESA, "Escolha a categoria.")
                .positivo("valor", f.valor(), "Informe o valor.")
                .texto("observacao", f.observacao(), 200, null).lancar();
    }

    private ZoneId fuso(UUID bar) {
        return ZoneId.of(repo.fuso(bar));
    }

    @Transactional
    public void excluirDespesa(UUID bar, UUID id) {
        repo.despesa(bar, id).orElseThrow(() -> new NaoEncontradoException("Despesa não encontrada"));
        repo.excluirDespesa(bar, id);
    }

    // ------------------------------------------------------------------ mês e meta
    public static YearMonth mes(String texto) {
        try {
            return YearMonth.parse(texto);
        } catch (DateTimeParseException | NullPointerException e) {
            throw ValidacaoException.campo("mes", "Mês inválido (use AAAA-MM).");
        }
    }

    @Transactional(readOnly = true)
    public ResumoMes resumoMes(UUID bar, YearMonth mes) {
        ZoneId zona = fuso(bar);
        Periodo p = Financeiro.periodoDoMes(mes, zona);
        LocalDate hoje = repo.hoje(bar);
        BigDecimal meta = repo.meta(bar, mes.atDay(1)).orElse(null);
        BigDecimal fixos = repo.custosFixos(bar, mes.atDay(1), mes.plusMonths(1).atDay(1));
        return Financeiro.resumoMes(mes, hoje, meta, repo.totais(bar, p), fixos);
    }

    /** Valor vazio ou zero apaga a meta do mês. */
    @Transactional
    public ResumoMes salvarMeta(UUID bar, MetaForm f) {
        YearMonth mes = mes(f.mes());
        if (f.valor() == null || f.valor().signum() == 0) repo.excluirMeta(bar, mes.atDay(1));
        else if (f.valor().signum() < 0) throw ValidacaoException.campo("valor", "A meta não pode ser negativa.");
        else repo.salvarMeta(bar, mes.atDay(1), f.valor());
        return resumoMes(bar, mes);
    }

    // ------------------------------------------------------------------ relatórios
    @Transactional(readOnly = true)
    public Fechamento fechamento(UUID bar, Periodo p) {
        List<PorProduto> produtos = repo.porProduto(bar, p, null);
        return Financeiro.fechamento(repo.totais(bar, p), repo.porMetodo(bar, p), produtos.subList(0, Math.min(5, produtos.size())));
    }

    @Transactional(readOnly = true)
    public List<Dia> porDia(UUID bar, Periodo p) {
        return repo.porDia(bar, p, repo.fuso(bar));
    }

    @Transactional(readOnly = true)
    public List<PorProduto> porProduto(UUID bar, Periodo p, UUID categoriaId) {
        return repo.porProduto(bar, p, categoriaId);
    }

    @Transactional(readOnly = true)
    public List<PorCategoria> porCategoria(UUID bar, Periodo p) {
        return repo.porCategoria(bar, p);
    }

    /** Perdas do período; consumo próprio (tipo marcado como tal) sai somado à parte, não como prejuízo. */
    @Transactional(readOnly = true)
    public RelatorioPerdas perdas(UUID bar, Periodo p) {
        List<Perda> itens = repo.perdas(bar, p);
        BigDecimal custo = BigDecimal.ZERO, receita = BigDecimal.ZERO, consumo = BigDecimal.ZERO;
        long ocorrencias = 0;
        for (Perda x : itens) {
            if (x.consumoProprio()) {
                consumo = consumo.add(x.custo());
            } else {
                custo = custo.add(x.custo());
                receita = receita.add(x.receitaPotencial());
                ocorrencias++;
            }
        }
        return new RelatorioPerdas(custo, receita, ocorrencias, consumo, itens);
    }

    @Transactional(readOnly = true)
    public List<Calor> mapaCalor(UUID bar, Periodo p) {
        return repo.mapaCalor(bar, p, repo.fuso(bar));
    }

    @Transactional(readOnly = true)
    public List<TurnoCaixa> caixas(UUID bar, Periodo p) {
        return repo.caixas(bar, p);
    }

    @Transactional(readOnly = true)
    public List<SemMovimento> semMovimento(UUID bar, Periodo p) {
        return repo.semMovimento(bar, p);
    }
}
