package br.com.masmorra.estoque.domain.model;

import br.com.masmorra.estoque.domain.model.Estoque.BarrilForm;
import br.com.masmorra.estoque.domain.model.Estoque.ChoppForm;
import br.com.masmorra.estoque.domain.model.Estoque.ComboForm;
import br.com.masmorra.estoque.domain.model.Estoque.DoseForm;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.ProdutoForm;
import br.com.masmorra.shared.domain.Validador;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Validações e cálculos puros do estoque. */
public final class RegrasEstoque {

    private RegrasEstoque() {
    }

    public static void validarProduto(ProdutoForm f, boolean novo) {
        Validador v = new Validador()
                .texto("nome", f.nome(), 80, "Informe o nome.")
                .entre("tipo", f.tipo(), Estoque.TIPOS_CADASTRAVEIS, "Tipo inválido.");
        String tipo = f.tipo();
        if ("COMPOSTO".equals(tipo)) {
            v.positivo("precoVenda", f.precoVenda(), "Informe o preço de venda.");
            List<ItemFichaForm> ficha = f.ficha() == null ? List.of() : f.ficha();
            if (ficha.isEmpty()) v.erro("ficha", "Adicione pelo menos um insumo na ficha técnica.");
            Set<Object> vistos = new HashSet<>();
            for (ItemFichaForm i : ficha) {
                if (i.insumoId() == null || i.quantidade() == null || i.quantidade().signum() <= 0) {
                    v.erro("ficha", "Cada insumo precisa de quantidade maior que zero.");
                } else if (!vistos.add(i.insumoId())) {
                    v.erro("ficha", "O mesmo insumo aparece duas vezes na ficha.");
                }
            }
        } else {
            v.entre("unidade", f.unidade(), Estoque.UNIDADES, "Unidade inválida.");
            v.naoNegativo("precoCusto", f.precoCusto(), "Informe o preço de custo.");
            if ("PRODUTO".equals(tipo)) v.naoNegativo("precoVenda", f.precoVenda(), "Informe o preço de venda.");
            if (novo && f.quantidadeInicial() != null && f.quantidadeInicial().signum() < 0)
                v.erro("quantidadeInicial", "Não pode ser negativo.");
        }
        if (f.estoqueMinimo() != null && f.estoqueMinimo().signum() < 0) v.erro("estoqueMinimo", "Não pode ser negativo.");
        if (f.centroCusto() != null) v.entre("centroCusto", f.centroCusto(), Estoque.CENTROS, "Centro de custo inválido.");
        v.texto("fornecedor", f.fornecedor(), 80, null);
        v.lancar();
    }

    public static void validarCombo(ComboForm f) {
        new Validador()
                .texto("nome", f.nome(), 80, "Informe o nome.")
                .positivo("precoVenda", f.precoVenda(), "Informe o preço.")
                .obrigatorio("produtoBaseId", f.produtoBaseId(), "Escolha o produto base.")
                .obrigatorio("quantidadeBase", f.quantidadeBase(), "Informe quantas unidades o combo leva.")
                .lancar();
        if (f.quantidadeBase() <= 0) new Validador().erro("quantidadeBase", "Precisa ser maior que zero.").lancar();
    }

    public static void validarChopp(ChoppForm f, boolean novo) {
        Validador v = new Validador().texto("nome", f.nome(), 60, "Informe o nome do chopp.");
        if (f.perdaPct() != null && (f.perdaPct().signum() < 0 || f.perdaPct().compareTo(BigDecimal.valueOf(50)) > 0))
            v.erro("perdaPct", "Entre 0% e 50%.");
        if (f.barrilVolumeMl() == null || f.barrilVolumeMl().signum() <= 0) v.erro("barrilVolumeMl", "Informe o volume do barril.");
        if (f.barrilCusto() == null || f.barrilCusto().signum() < 0) v.erro("barrilCusto", "Informe quanto custa o barril.");
        if (f.taraKg() != null && f.taraKg().signum() < 0) v.erro("taraKg", "O peso não pode ser negativo.");
        if (f.estoqueMinimo() != null && f.estoqueMinimo().signum() < 0) v.erro("estoqueMinimo", "Não pode ser negativo.");
        List<DoseForm> doses = f.doses() == null ? List.of() : f.doses();
        for (DoseForm d : doses) {
            if (d.ml() == null || d.ml().signum() <= 0 || d.precoVenda() == null || d.precoVenda().signum() < 0) {
                v.erro("doses", "Cada copo precisa do tamanho em ml e do preço.");
                break;
            }
        }
        if (doses.stream().map(d -> d.ml() == null ? null : d.ml().stripTrailingZeros()).filter(java.util.Objects::nonNull).distinct().count()
                < doses.stream().filter(d -> d.ml() != null).count())
            v.erro("doses", "Há dois copos com o mesmo tamanho.");
        if (novo && f.barrisIniciais() != null && (f.barrisIniciais() < 0 || f.barrisIniciais() > 20))
            v.erro("barrisIniciais", "Entre 0 e 20 barris.");
        v.lancar();
    }

    public static void validarBarril(BarrilForm b, Validador v) {
        if (b.quantidade() != null && (b.quantidade() < 1 || b.quantidade() > 20)) v.erro("quantidade", "De 1 a 20 barris por vez.");
        if (b.numero() != null && b.numero() < 1) v.erro("numero", "Número inválido.");
        if (b.volumeMl() != null && b.volumeMl().signum() <= 0) v.erro("volumeMl", "Informe o volume do barril.");
        if (b.custo() != null && b.custo().signum() < 0) v.erro("custo", "O custo não pode ser negativo.");
    }

    /** Preço médio ponderado: (saldo x custo atual + entrada x custo da entrada) / (saldo + entrada). */
    public static BigDecimal precoMedio(BigDecimal saldo, BigDecimal custoAtual, BigDecimal entrada, BigDecimal custoEntrada) {
        BigDecimal base = saldo.max(BigDecimal.ZERO);
        BigDecimal total = base.add(entrada);
        if (total.signum() <= 0) return custoEntrada;
        return base.multiply(custoAtual).add(entrada.multiply(custoEntrada)).divide(total, 6, RoundingMode.HALF_UP);
    }

    /** "Chopp Pilsen 300ml" */
    public static String nomeDose(String marca, BigDecimal ml) {
        return marca.trim() + " " + ml.stripTrailingZeros().toPlainString() + "ml";
    }
}
