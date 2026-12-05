package br.com.masmorra.financeiro.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Despesas e relatórios (aba FINANCEIRO). Períodos sempre [de, ate) em instantes; "dia" no fuso do bar. */
public final class Financeiro {

    private Financeiro() {
    }

    public static final Set<String> CATEGORIAS_DESPESA = Set.of("FIXO", "VARIAVEL", "SALARIO", "OUTRO");

    public record Periodo(Instant de, Instant ate) {
    }

    /** Situação de uma conta a pagar. */
    public static final String PAGA = "PAGA", PENDENTE = "PENDENTE", VENCIDA = "VENCIDA";

    /**
     * Despesa / conta a pagar. {@code pagoEm} nulo = pendente; {@code situacao} já vem calculada com o "hoje" do bar
     * (VENCIDA = pendente com vencimento antes de hoje).
     */
    public record Despesa(UUID id, String descricao, String categoria, BigDecimal valor, Instant ocorridaEm, String usuario,
                          LocalDate vencimento, Instant pagoEm, boolean recorrente, String observacao, String situacao, long version) {
    }

    /**
     * Lançar ou editar. Sem {@code vencimento} e sem {@code pago} = despesa já paga agora (como antes).
     * {@code pago} = true lança já paga (em {@code ocorridaEm} ou agora); false = fica pendente até pagar.
     */
    public record DespesaForm(String descricao, String categoria, BigDecimal valor, Instant ocorridaEm, LocalDate vencimento,
                              Boolean pago, Boolean recorrente, String observacao, Long version) {
    }

    public record Pagamento(Instant pagoEm) {
    }

    public record PorCategoriaDespesa(String categoria, BigDecimal valor) {
    }

    /**
     * Contas a pagar: todas as pendentes (vencidas primeiro, por vencimento) e as pagas no período.
     * {@code vencido} = pendente com vencimento antes de hoje; {@code proximos7} = vence de hoje até daqui a 7 dias.
     */
    public record ContasPagar(List<Despesa> pendentes, List<Despesa> pagas, BigDecimal vencido, long qtdVencidas,
                              BigDecimal venceHoje, BigDecimal proximos7, BigDecimal pendenteTotal, BigDecimal pagoNoPeriodo,
                              List<PorCategoriaDespesa> porCategoria) {
    }

    /** Vendas por dia da semana (1 = segunda ... 7 = domingo, ISO) e hora (0-23) no fuso do bar. */
    public record Calor(int diaSemana, int hora, long vendas, BigDecimal receita) {
    }

    /**
     * Turno de caixa no período, para conferência. Esperado em dinheiro = troco + vendas em dinheiro − sangrias + reforços;
     * cartão e Pix esperados = vendas. {@code diferenca} = soma (declarado − esperado) das três formas; nula sem fechamento.
     */
    public record TurnoCaixa(UUID id, String situacao, Instant abertoEm, Instant fechadoEm, String operador, long vendas,
                             BigDecimal totalVendas, BigDecimal dinheiro, BigDecimal cartao, BigDecimal pix, BigDecimal sangrias,
                             BigDecimal reforcos, BigDecimal esperadoDinheiro, BigDecimal declaradoDinheiro, BigDecimal diferenca,
                             String observacao) {
    }

    public record MetaForm(String mes, BigDecimal valor) {
    }

    /**
     * Resumo do mês: meta, realizado (receita líquida), ritmo e ponto de equilíbrio.
     * {@code previsao} = média por dia até hoje × dias do mês; {@code necessarioPorDia} = o que falta da meta ÷ dias restantes
     * (contando hoje). Ponto de equilíbrio = custos fixos (FIXO + SALARIO que vencem no mês) ÷ margem de contribuição
     * ((receita − CMV − perdas) ÷ receita). Nulos quando não dá para calcular.
     */
    public record ResumoMes(String mes, BigDecimal meta, BigDecimal realizado, BigDecimal percentualMeta, int diasNoMes,
                            int diasDecorridos, BigDecimal mediaDiaria, BigDecimal previsao, BigDecimal necessarioPorDia,
                            BigDecimal custosFixos, BigDecimal margemContribuicao, BigDecimal pontoEquilibrio) {
    }

    /** Somatórios brutos do período (vindos do banco). */
    public record Totais(BigDecimal receitaBruta, BigDecimal descontos, BigDecimal receitaLiquida, BigDecimal cmv, long vendas,
                         BigDecimal perdas, BigDecimal consumoProprio, BigDecimal despesas) {
    }

    public record PorMetodo(String metodo, long vendas, BigDecimal valor) {
    }

    public record PorProduto(String nome, String categoria, long quantidade, BigDecimal receita, BigDecimal custo,
                             BigDecimal margem, BigDecimal participacao) {
    }

    public record PorCategoria(String categoria, long quantidade, BigDecimal receita, BigDecimal participacao) {
    }

    /**
     * Por dia: receita, custos das vendas (CMV + perdas) e o lucro das vendas. As despesas ficam de fora do dia a dia
     * (aluguel e folha num dia só distorcem o gráfico); entram no resultado do período, no fechamento.
     */
    public record Dia(LocalDate dia, BigDecimal receita, BigDecimal custos, BigDecimal lucro) {
    }

    /**
     * Demonstrativo (P&amp;L): Receita bruta − Descontos = Receita líquida − CMV = Lucro bruto − Perdas − Consumo próprio
     * − Despesas = Resultado líquido. Margens sobre a receita líquida.
     */
    public record Fechamento(BigDecimal receitaBruta, BigDecimal descontos, BigDecimal receitaLiquida, BigDecimal cmv,
                             BigDecimal lucroBruto, BigDecimal perdas, BigDecimal consumoProprio, BigDecimal despesas,
                             BigDecimal resultado, BigDecimal margemBruta, BigDecimal margemLiquida, BigDecimal ticketMedio,
                             long vendas, List<PorMetodo> porMetodo, List<PorProduto> top5) {
    }

    public record Perda(UUID id, Instant ocorridaEm, String tipo, boolean consumoProprio, String produto, String descricao,
                        BigDecimal quantidade, String unidade, BigDecimal custo, BigDecimal receitaPotencial, String usuario) {
    }

    public record RelatorioPerdas(BigDecimal custoPerdas, BigDecimal receitaPotencial, long ocorrencias, BigDecimal consumoProprio,
                                  List<Perda> itens) {
    }

    public record SemMovimento(String nome, String categoria, BigDecimal quantidade, String unidade) {
    }

    public static Fechamento fechamento(Totais t, List<PorMetodo> metodos, List<PorProduto> top5) {
        BigDecimal lucroBruto = t.receitaLiquida().subtract(t.cmv());
        BigDecimal resultado = lucroBruto.subtract(t.perdas()).subtract(t.consumoProprio()).subtract(t.despesas());
        return new Fechamento(t.receitaBruta(), t.descontos(), t.receitaLiquida(), escala(t.cmv()), escala(lucroBruto), t.perdas(),
                t.consumoProprio(), t.despesas(), escala(resultado), percentual(lucroBruto, t.receitaLiquida()),
                percentual(resultado, t.receitaLiquida()),
                t.vendas() == 0 ? BigDecimal.ZERO.setScale(2) : t.receitaLiquida().divide(BigDecimal.valueOf(t.vendas()), 2, RoundingMode.HALF_UP),
                t.vendas(), metodos, top5);
    }

    // ------------------------------------------------------------------ contas a pagar
    public static ContasPagar contasPagar(List<Despesa> pendentes, List<Despesa> pagas, LocalDate hoje) {
        BigDecimal vencido = BigDecimal.ZERO, venceHoje = BigDecimal.ZERO, proximos7 = BigDecimal.ZERO, total = BigDecimal.ZERO;
        long qtdVencidas = 0;
        for (Despesa d : pendentes) {
            total = total.add(d.valor());
            if (d.vencimento().isBefore(hoje)) {
                vencido = vencido.add(d.valor());
                qtdVencidas++;
            } else if (!d.vencimento().isAfter(hoje.plusDays(7))) {
                proximos7 = proximos7.add(d.valor());
                if (d.vencimento().isEqual(hoje)) venceHoje = venceHoje.add(d.valor());
            }
        }
        Map<String, BigDecimal> porCategoria = new LinkedHashMap<>();
        BigDecimal pago = BigDecimal.ZERO;
        for (Despesa d : pagas) {
            pago = pago.add(d.valor());
            porCategoria.merge(d.categoria(), d.valor(), BigDecimal::add);
        }
        List<PorCategoriaDespesa> categorias = new ArrayList<>();
        porCategoria.entrySet().stream().sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .forEach(e -> categorias.add(new PorCategoriaDespesa(e.getKey(), e.getValue())));
        return new ContasPagar(pendentes, pagas, vencido, qtdVencidas, venceHoje, proximos7, total, pago, categorias);
    }

    /** Próximo vencimento de uma recorrência mensal: mesmo dia no mês seguinte (ou o último dia, se o mês for menor). */
    public static LocalDate proximoVencimento(LocalDate vencimento) {
        return vencimento.plusMonths(1);
    }

    // ------------------------------------------------------------------ mês e meta
    /** Início (inclusive) e fim (exclusivo) do mês no fuso do bar. */
    public static Periodo periodoDoMes(YearMonth mes, ZoneId fuso) {
        return new Periodo(mes.atDay(1).atStartOfDay(fuso).toInstant(), mes.plusMonths(1).atDay(1).atStartOfDay(fuso).toInstant());
    }

    /**
     * @param totais      totais do mês até agora (receita líquida, CMV, perdas)
     * @param custosFixos FIXO + SALARIO com vencimento no mês
     */
    public static ResumoMes resumoMes(YearMonth mes, LocalDate hoje, BigDecimal meta, Totais totais, BigDecimal custosFixos) {
        int diasNoMes = mes.lengthOfMonth();
        YearMonth atual = YearMonth.from(hoje);
        int decorridos = mes.isBefore(atual) ? diasNoMes : mes.equals(atual) ? hoje.getDayOfMonth() : 0;
        BigDecimal realizado = totais.receitaLiquida();
        BigDecimal media = decorridos == 0 ? BigDecimal.ZERO.setScale(2)
                : realizado.divide(BigDecimal.valueOf(decorridos), 2, RoundingMode.HALF_UP);
        BigDecimal previsao = mes.equals(atual) ? media.multiply(BigDecimal.valueOf(diasNoMes)).setScale(2, RoundingMode.HALF_UP)
                : realizado.setScale(2, RoundingMode.HALF_UP);
        BigDecimal percentualMeta = meta == null ? null : percentual(realizado, meta);
        BigDecimal necessario = null;
        if (meta != null && !mes.isBefore(atual)) {
            int restantes = diasNoMes - decorridos + (mes.equals(atual) ? 1 : 0);
            BigDecimal falta = meta.subtract(realizado).max(BigDecimal.ZERO);
            necessario = restantes <= 0 ? null : falta.divide(BigDecimal.valueOf(restantes), 2, RoundingMode.HALF_UP);
        }
        BigDecimal contribuicao = realizado.subtract(totais.cmv()).subtract(totais.perdas());
        BigDecimal margem = realizado.signum() == 0 ? null : percentual(contribuicao, realizado);
        BigDecimal equilibrio = margem == null || margem.signum() <= 0 || custosFixos.signum() == 0 ? null
                : custosFixos.multiply(BigDecimal.valueOf(100)).divide(margem, 2, RoundingMode.HALF_UP);
        return new ResumoMes(mes.toString(), meta, realizado.setScale(2, RoundingMode.HALF_UP), percentualMeta, diasNoMes, decorridos,
                media, previsao, necessario, custosFixos.setScale(2, RoundingMode.HALF_UP), margem, equilibrio);
    }

    public static BigDecimal percentual(BigDecimal parte, BigDecimal todo) {
        if (todo == null || todo.signum() == 0) return BigDecimal.ZERO.setScale(1);
        return parte.multiply(BigDecimal.valueOf(100)).divide(todo, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal escala(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
