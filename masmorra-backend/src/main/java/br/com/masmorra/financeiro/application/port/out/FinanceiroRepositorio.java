package br.com.masmorra.financeiro.application.port.out;

import br.com.masmorra.financeiro.domain.model.Financeiro.Calor;
import br.com.masmorra.financeiro.domain.model.Financeiro.Despesa;
import br.com.masmorra.financeiro.domain.model.Financeiro.Dia;
import br.com.masmorra.financeiro.domain.model.Financeiro.Perda;
import br.com.masmorra.financeiro.domain.model.Financeiro.Periodo;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorCategoria;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorMetodo;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorProduto;
import br.com.masmorra.financeiro.domain.model.Financeiro.SemMovimento;
import br.com.masmorra.financeiro.domain.model.Financeiro.Totais;
import br.com.masmorra.financeiro.domain.model.Financeiro.TurnoCaixa;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FinanceiroRepositorio {

    /** Despesas pagas no período (pago_em dentro dele), da mais recente para a mais antiga. */
    List<Despesa> despesas(UUID bar, Periodo p);

    /** Todas as pendentes (pago_em nulo), por vencimento. */
    List<Despesa> pendentes(UUID bar);

    Optional<Despesa> despesa(UUID bar, UUID id);

    /** {@code pagoEm} nulo = pendente; {@code recorrenciaId} nulo = não recorrente. */
    void inserirDespesa(UUID bar, UUID id, String descricao, String categoria, BigDecimal valor, Instant quando, LocalDate vencimento,
                        Instant pagoEm, boolean recorrente, UUID recorrenciaId, String observacao, String usuario);

    void atualizarDespesa(UUID bar, UUID id, String descricao, String categoria, BigDecimal valor, LocalDate vencimento,
                          boolean recorrente, String observacao, long version);

    void pagar(UUID bar, UUID id, Instant pagoEm);

    void desfazerPagamento(UUID bar, UUID id);

    /** recorrencia_id da despesa (nulo se não for recorrente). */
    UUID recorrencia(UUID bar, UUID id);

    boolean existeParcela(UUID bar, UUID recorrenciaId, LocalDate vencimento);

    void excluirDespesa(UUID bar, UUID id);

    /** Soma das despesas FIXO e SALARIO com vencimento em [ini, fim). */
    BigDecimal custosFixos(UUID bar, LocalDate ini, LocalDate fim);

    Optional<BigDecimal> meta(UUID bar, LocalDate mes);

    void salvarMeta(UUID bar, LocalDate mes, BigDecimal valor);

    void excluirMeta(UUID bar, LocalDate mes);

    /** Hoje no fuso do bar. */
    LocalDate hoje(UUID bar);

    List<Calor> mapaCalor(UUID bar, Periodo p, String fuso);

    /** Turnos abertos no período, do mais recente para o mais antigo. */
    List<TurnoCaixa> caixas(UUID bar, Periodo p);

    Totais totais(UUID bar, Periodo p);

    List<PorMetodo> porMetodo(UUID bar, Periodo p);

    /** {@code categoriaId} nulo = todas. */
    List<PorProduto> porProduto(UUID bar, Periodo p, UUID categoriaId);

    List<PorCategoria> porCategoria(UUID bar, Periodo p);

    List<Dia> porDia(UUID bar, Periodo p, String fuso);

    List<Perda> perdas(UUID bar, Periodo p);

    List<SemMovimento> semMovimento(UUID bar, Periodo p);

    String fuso(UUID bar);
}
