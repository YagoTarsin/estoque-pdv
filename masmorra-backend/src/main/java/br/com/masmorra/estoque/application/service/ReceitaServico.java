package br.com.masmorra.estoque.application.service;

import br.com.masmorra.estoque.application.port.out.EstoqueRepositorio;
import br.com.masmorra.estoque.application.port.out.ReceitaRepositorio;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.Receitas;
import br.com.masmorra.estoque.domain.model.Receitas.Adicional;
import br.com.masmorra.estoque.domain.model.Receitas.AdicionalForm;
import br.com.masmorra.estoque.domain.model.Receitas.AdicionalResumo;
import br.com.masmorra.estoque.domain.model.Receitas.CompraForm;
import br.com.masmorra.estoque.domain.model.Receitas.Consumo;
import br.com.masmorra.estoque.domain.model.Receitas.EntradaForm;
import br.com.masmorra.estoque.domain.model.Receitas.Ingrediente;
import br.com.masmorra.estoque.domain.model.Receitas.IngredienteBase;
import br.com.masmorra.estoque.domain.model.Receitas.ItemReceita;
import br.com.masmorra.estoque.domain.model.Receitas.ItemReceitaForm;
import br.com.masmorra.estoque.domain.model.Receitas.Lote;
import br.com.masmorra.estoque.domain.model.Receitas.LoteBruto;
import br.com.masmorra.estoque.domain.model.Receitas.ProducaoForm;
import br.com.masmorra.estoque.domain.model.Receitas.Receita;
import br.com.masmorra.estoque.domain.model.Receitas.ReceitaBase;
import br.com.masmorra.estoque.domain.model.Receitas.ReceitaForm;
import br.com.masmorra.estoque.domain.model.Receitas.RelatorioConsumo;
import br.com.masmorra.estoque.domain.model.RegrasEstoque;
import br.com.masmorra.estoque.domain.model.RegrasReceita;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Drinks, porções e pré-preparos com controle real: ficha em peso líquido + fator de correção (o estoque baixa o bruto),
 * quantas dá para fazer com o estoque, produção de pré-preparo (tira os ingredientes, põe o preparo com validade),
 * adicionais com ingredientes próprios, entrada pela embalagem com lote de validade, descarte do vencido e o
 * teórico x real por ingrediente.
 */
@Service
public class ReceitaServico {

    private static final Set<String> UNIDADES = Set.of("G", "ML", "UN");
    private static final BigDecimal DEZ = BigDecimal.TEN;

    private final ReceitaRepositorio repo;
    private final EstoqueRepositorio estoque;

    public ReceitaServico(ReceitaRepositorio repo, EstoqueRepositorio estoque) {
        this.repo = repo;
        this.estoque = estoque;
    }

    // ------------------------------------------------------------------ consulta
    @Transactional(readOnly = true)
    public List<Receita> listar(UUID bar, String grupo) {
        String g = grupo == null || grupo.isBlank() ? "TODOS" : grupo.trim().toUpperCase();
        if (!"TODOS".equals(g) && !Receitas.GRUPOS.contains(g)) throw ValidacaoException.campo("grupo", "Grupo inválido.");
        Map<UUID, List<AdicionalResumo>> adicionais = repo.adicionaisPorProduto(bar);
        return repo.receitas(bar, g, null).stream().map(b -> montar(b, adicionais, false)).toList();
    }

    @Transactional(readOnly = true)
    public Receita buscar(UUID bar, UUID id) {
        ReceitaBase b = repo.receitas(bar, "TODOS", id).stream().findFirst().orElseThrow(() -> new NaoEncontradoException("Receita não encontrada"));
        return montar(b, repo.adicionaisPorProduto(bar), true);
    }

    private Receita montar(ReceitaBase b, Map<UUID, List<AdicionalResumo>> adicionais, boolean comProducoes) {
        List<ItemReceita> itens = repo.itens(b.id());
        BigDecimal custo = itens.stream().map(ItemReceita::custo).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        Integer podeFazer = null;
        String limitante = null;
        for (ItemReceita i : itens) {
            if (i.daPara() != null && (podeFazer == null || i.daPara() < podeFazer)) {
                podeFazer = i.daPara();
                limitante = i.nome();
            }
        }
        boolean preparo = "PREPARO".equals(b.tipo());
        String grupo = preparo ? "PREPARO" : "COZINHA".equals(b.centroCusto()) ? "PORCAO" : "DRINK";
        return new Receita(b.id(), b.tipo(), grupo, b.nome(), b.categoriaId(), b.categoriaNome(), b.precoVenda(), custo,
                preparo ? RegrasReceita.custoUnidade(custo, b.rendimento()) : null, preparo ? null : RegrasReceita.margem(b.precoVenda(), custo),
                b.centroCusto(), b.fotoKey(), b.unidade(), b.rendimento(), b.validadeDias(), preparo ? b.saldo() : null,
                preparo ? b.estoqueMinimo() : null, podeFazer, limitante, itens, adicionais.getOrDefault(b.id(), List.of()),
                comProducoes && preparo ? repo.producoes(b.id(), 10) : List.of(), b.version());
    }

    // ------------------------------------------------------------------ cadastro
    @Transactional
    public Receita criar(UUID bar, ReceitaForm f) {
        String grupo = grupo(f);
        String nome = validar(bar, f, grupo, null);
        UUID id = Ids.novo();
        boolean preparo = "PREPARO".equals(grupo);
        BigDecimal custoUnidade = preparo ? RegrasReceita.custoUnidade(custoPrevisto(bar, f.itens()), f.rendimento()) : BigDecimal.ZERO;
        estoque.inserirProduto(bar, id, preparo ? "PREPARO" : "COMPOSTO", nome, f.categoriaId(), preparo ? f.unidade() : "UN",
                preparo ? BigDecimal.ZERO : f.precoVenda(), custoUnidade, BigDecimal.ZERO,
                preparo ? nz(f.estoqueMinimo()) : BigDecimal.ZERO, "PORCAO".equals(grupo) ? "COZINHA" : "BAR", null, Validador.limpo(f.fotoKey()));
        if (preparo) repo.gravarPreparo(id, f.rendimento(), f.validadeDias());
        estoque.gravarFicha(id, ficha(f.itens()));
        if (!preparo) repo.ligarAdicionais(id, adicionais(bar, f.adicionais()));
        return buscar(bar, id);
    }

    @Transactional
    public Receita atualizar(UUID bar, UUID id, ReceitaForm f) {
        ReceitaBase atual = repo.receitas(bar, "TODOS", id).stream().findFirst().orElseThrow(() -> new NaoEncontradoException("Receita não encontrada"));
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        String grupo = grupo(f);
        boolean preparo = "PREPARO".equals(atual.tipo());
        if (preparo != "PREPARO".equals(grupo)) throw ValidacaoException.campo("grupo", "Um pré-preparo não vira drink/porção (nem o contrário).");
        String nome = validar(bar, f, grupo, id);
        // pré-preparo com estoque guarda o custo médio do que foi produzido; sem estoque, segue a ficha
        BigDecimal custo = preparo
                ? (atual.saldo().signum() > 0 ? atual.custoMedio() : RegrasReceita.custoUnidade(custoPrevisto(bar, f.itens()), f.rendimento()))
                : BigDecimal.ZERO;
        estoque.atualizarProduto(bar, id, nome, f.categoriaId(), preparo ? f.unidade() : "UN", preparo ? BigDecimal.ZERO : f.precoVenda(),
                custo, preparo ? nz(f.estoqueMinimo()) : BigDecimal.ZERO, "PORCAO".equals(grupo) ? "COZINHA" : "BAR", atual.fornecedor(),
                Validador.limpo(f.fotoKey()), f.version());
        if (preparo) repo.gravarPreparo(id, f.rendimento(), f.validadeDias());
        estoque.gravarFicha(id, ficha(f.itens()));
        if (!preparo) repo.ligarAdicionais(id, adicionais(bar, f.adicionais()));
        return buscar(bar, id);
    }

    @Transactional
    public void excluir(UUID bar, UUID id) {
        buscar(bar, id);
        List<String> usos = new ArrayList<>(estoque.usos(bar, id));
        usos.addAll(repo.adicionaisQueUsam(id));
        if (!usos.isEmpty()) throw new ConflitoNegocioException("É usado em: " + String.join(", ", usos) + ".");
        repo.ligarAdicionais(id, List.of());
        estoque.excluirProduto(bar, id);
    }

    // ------------------------------------------------------------------ produção de pré-preparo
    /**
     * Produz o pré-preparo: tira os ingredientes (bruto x receitas) e põe o produzido no estoque, com custo médio pelo
     * custo real da produção (custo dos ingredientes / o que rendeu de verdade) e lote de validade.
     */
    @Transactional
    public Receita produzir(UUID bar, UUID id, ProducaoForm f, String usuario) {
        Receita r = buscar(bar, id);
        if (!"PREPARO".equals(r.tipo())) throw new NegocioException("Só pré-preparo é produzido; drink e porção saem na venda.");
        if (r.itens().isEmpty()) throw new NegocioException("Cadastre os ingredientes da receita antes de produzir.");
        BigDecimal receitas = f.receitas() == null ? BigDecimal.ONE : f.receitas();
        if (receitas.signum() <= 0 || receitas.compareTo(BigDecimal.valueOf(1000)) > 0) throw ValidacaoException.campo("receitas", "De 0,1 a 1000 receitas.");
        BigDecimal previsto = r.rendimento().multiply(receitas).setScale(3, RoundingMode.HALF_UP);
        BigDecimal produzido = f.produzido() == null ? previsto : f.produzido();
        if (produzido.signum() <= 0) throw ValidacaoException.campo("produzido", "Informe quanto rendeu.");
        if (produzido.compareTo(previsto.multiply(DEZ)) > 0) throw ValidacaoException.campo("produzido", "Rendeu mais de 10 vezes o previsto: confira.");
        String obs = Validador.limpo(f.observacao());
        if (obs != null && obs.length() > 200) throw ValidacaoException.campo("observacao", "Máximo de 200 caracteres.");

        UUID producaoId = Ids.novo();
        BigDecimal custo = BigDecimal.ZERO;
        for (ItemReceita i : r.itens()) {
            BigDecimal qtd = i.bruta().multiply(receitas).setScale(3, RoundingMode.HALF_UP);
            custo = custo.add(qtd.multiply(i.custoUnitario()));
            estoque.movimentar(bar, i.insumoId(), "PRODUCAO", qtd.negate(), null, producaoId, "Produção: " + r.nome(), usuario);
        }
        custo = custo.setScale(2, RoundingMode.HALF_UP);
        BigDecimal custoUnidade = RegrasReceita.custoUnidade(custo, produzido);
        BigDecimal novoCusto = RegrasEstoque.precoMedio(r.saldo(), custoAtual(bar, id), produzido, custoUnidade);
        estoque.movimentar(bar, id, "PRODUCAO", produzido, novoCusto, producaoId,
                "Produção: " + receitas.stripTrailingZeros().toPlainString().replace('.', ',') + " receita(s)", usuario);
        LocalDate validade = r.validadeDias() == null ? null : repo.hoje(bar).plusDays(r.validadeDias());
        if (validade != null) repo.inserirLote(bar, Ids.novo(), id, produzido, validade, "PRODUCAO", producaoId);
        repo.inserirProducao(bar, producaoId, id, receitas, previsto, produzido, custo, validade, obs, usuario);
        return buscar(bar, id);
    }

    // ------------------------------------------------------------------ adicionais
    @Transactional(readOnly = true)
    public List<Adicional> adicionais(UUID bar) {
        return repo.adicionais(bar);
    }

    @Transactional
    public Adicional criarAdicional(UUID bar, AdicionalForm f) {
        String nome = validarAdicional(bar, f, null);
        UUID id = Ids.novo();
        repo.inserirAdicional(bar, id, nome, f.precoVenda());
        repo.gravarItensAdicional(id, itensValidos(bar, f.itens(), null));
        repo.gravarProdutosAdicional(id, produtos(bar, f.produtoIds()));
        return repo.adicional(bar, id).orElseThrow();
    }

    @Transactional
    public Adicional atualizarAdicional(UUID bar, UUID id, AdicionalForm f) {
        repo.adicional(bar, id).orElseThrow(() -> new NaoEncontradoException("Adicional não encontrado"));
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        String nome = validarAdicional(bar, f, id);
        repo.atualizarAdicional(bar, id, nome, f.precoVenda(), f.version());
        repo.gravarItensAdicional(id, itensValidos(bar, f.itens(), null));
        repo.gravarProdutosAdicional(id, produtos(bar, f.produtoIds()));
        return repo.adicional(bar, id).orElseThrow();
    }

    @Transactional
    public void excluirAdicional(UUID bar, UUID id) {
        repo.adicional(bar, id).orElseThrow(() -> new NaoEncontradoException("Adicional não encontrado"));
        repo.excluirAdicional(bar, id);
    }

    // ------------------------------------------------------------------ ingredientes, entrada e validade
    @Transactional(readOnly = true)
    public List<Ingrediente> ingredientes(UUID bar) {
        return ingredientes(bar, null);
    }

    private List<Ingrediente> ingredientes(UUID bar, UUID id) {
        List<IngredienteBase> base = repo.ingredientes(bar, id);
        Map<UUID, List<LoteBruto>> lotes = repo.lotes(base.stream().map(IngredienteBase::id).toList());
        LocalDate hoje = repo.hoje(bar);
        return base.stream().map(b -> new Ingrediente(b.id(), b.nome(), b.tipo(), b.unidade(), b.categoriaNome(), b.saldo(), b.estoqueMinimo(),
                b.custoUnitario(), b.embalagemNome(), b.embalagemQtd(), b.fatorCorrecao(), b.validadeDias(), b.usadoEm(),
                RegrasReceita.lotes(lotes.getOrDefault(b.id(), List.of()), b.saldo(), hoje),
                b.estoqueMinimo() != null && b.estoqueMinimo().signum() > 0 && b.saldo().compareTo(b.estoqueMinimo()) <= 0, b.version()))
                .toList();
    }

    private Ingrediente ingrediente(UUID bar, UUID id) {
        return ingredientes(bar, id).stream().findFirst().orElseThrow(() -> new NaoEncontradoException("Ingrediente não encontrado"));
    }

    /** Como o ingrediente é comprado (embalagem), o fator de correção padrão e a validade sugerida. */
    @Transactional
    public Ingrediente compra(UUID bar, UUID id, CompraForm f) {
        Ingrediente atual = ingrediente(bar, id);
        String nome = Validador.limpo(f.embalagemNome());
        Validador v = new Validador();
        if (nome != null && nome.length() > 30) v.erro("embalagemNome", "Máximo de 30 caracteres.");
        if ((nome == null) != (f.embalagemQtd() == null)) v.erro("embalagemQtd", "Informe a embalagem e quanto vem nela.");
        if (f.embalagemQtd() != null && f.embalagemQtd().signum() <= 0) v.erro("embalagemQtd", "Precisa ser maior que zero.");
        if (f.fatorCorrecao() != null && (f.fatorCorrecao().compareTo(BigDecimal.ONE) < 0 || f.fatorCorrecao().compareTo(DEZ) > 0))
            v.erro("fatorCorrecao", "Entre 1 e 10 (1 = sem perda no preparo).");
        if (f.validadeDias() != null && (f.validadeDias() < 0 || f.validadeDias() > 3650)) v.erro("validadeDias", "Entre 0 e 3650 dias.");
        v.lancar();
        if ("PREPARO".equals(atual.tipo())) throw new NegocioException("Pré-preparo não é comprado: a validade fica na receita.");
        repo.gravarCompra(bar, id, nome, f.embalagemQtd(), f.fatorCorrecao(), f.validadeDias());
        return ingrediente(bar, id);
    }

    /** Entrada pela embalagem (ou na unidade), com custo médio e lote de validade. */
    @Transactional
    public Ingrediente entrada(UUID bar, UUID id, EntradaForm f, String usuario) {
        Ingrediente ing = ingrediente(bar, id);
        if ("PREPARO".equals(ing.tipo())) throw new NegocioException("Pré-preparo entra pela produção.");
        BigDecimal quantidade;
        BigDecimal custoUnitario;
        String obs;
        if (f.embalagens() != null) {
            if (ing.embalagemQtd() == null) throw ValidacaoException.campo("embalagens", "Cadastre como o ingrediente é comprado (embalagem).");
            if (f.embalagens().signum() <= 0) throw ValidacaoException.campo("embalagens", "Informe quantas embalagens chegaram.");
            if (f.custoEmbalagem() != null && f.custoEmbalagem().signum() < 0) throw ValidacaoException.campo("custoEmbalagem", "Não pode ser negativo.");
            quantidade = f.embalagens().multiply(ing.embalagemQtd()).setScale(3, RoundingMode.HALF_UP);
            custoUnitario = f.custoEmbalagem() == null ? null : f.custoEmbalagem().divide(ing.embalagemQtd(), 6, RoundingMode.HALF_UP);
            obs = "Entrada: " + f.embalagens().stripTrailingZeros().toPlainString().replace('.', ',') + " x " + ing.embalagemNome();
        } else {
            new Validador().positivo("quantidade", f.quantidade(), "Informe a quantidade.").lancar();
            if (f.custoUnitario() != null && f.custoUnitario().signum() < 0) throw ValidacaoException.campo("custoUnitario", "Não pode ser negativo.");
            quantidade = f.quantidade();
            custoUnitario = f.custoUnitario();
            obs = "Entrada de mercadoria";
        }
        if (f.validade() != null && f.validade().isBefore(repo.hoje(bar))) throw ValidacaoException.campo("validade", "Essa validade já passou.");
        if (Validador.limpo(f.observacao()) != null) obs = Validador.limpo(f.observacao());
        BigDecimal novoCusto = custoUnitario == null ? null : RegrasEstoque.precoMedio(ing.saldo(), ing.custoUnitario(), quantidade, custoUnitario);
        UUID ref = Ids.novo();
        estoque.movimentar(bar, id, "ENTRADA", quantidade, novoCusto, ref, obs.length() > 200 ? obs.substring(0, 200) : obs, usuario);
        if (f.validade() != null) repo.inserirLote(bar, ref, id, quantidade, f.validade(), "ENTRADA", null);
        return ingrediente(bar, id);
    }

    /** Descarta o que resta do lote (vencido ou estragado): perda "Produto vencido" pelo custo médio. */
    @Transactional
    public Ingrediente descartarLote(UUID bar, UUID loteId, String usuario) {
        UUID produtoId = repo.produtoDoLote(bar, loteId).orElseThrow(() -> new NaoEncontradoException("Lote não encontrado"));
        Ingrediente ing = ingrediente(bar, produtoId);
        Lote lote = ing.lotes().stream().filter(l -> l.id().equals(loteId)).findFirst()
                .orElseThrow(() -> new NegocioException("Este lote já foi todo usado; não há o que descartar."));
        TipoPerda tipo = estoque.tipoPerdaDoSistema(bar, "VENCIDO").orElseGet(() -> {
            UUID t = Ids.novo();
            String nome = estoque.tipoPerdaComNome(bar, "Produto vencido") ? "Produto vencido (sistema)" : "Produto vencido";
            estoque.inserirTipoPerda(bar, t, nome, "VENCIDO", false);
            return new TipoPerda(t, nome, "VENCIDO", false);
        });
        UUID perdaId = Ids.novo();
        BigDecimal custo = lote.restante().multiply(ing.custoUnitario()).setScale(2, RoundingMode.HALF_UP);
        String desc = ing.nome() + ": lote com validade " + lote.validade().getDayOfMonth() + "/" + lote.validade().getMonthValue();
        estoque.inserirPerda(bar, perdaId, tipo.id(), produtoId, desc, lote.restante(), ing.unidade(), custo, BigDecimal.ZERO, "LOTE", loteId, usuario);
        estoque.movimentar(bar, produtoId, "PERDA", lote.restante().negate(), null, perdaId, tipo.nome(), usuario);
        repo.descartarLote(loteId);
        return ingrediente(bar, produtoId);
    }

    // ------------------------------------------------------------------ teórico x real
    @Transactional(readOnly = true)
    public RelatorioConsumo consumo(UUID bar, Instant de, Instant ate) {
        if (de == null || ate == null || !de.isBefore(ate)) throw ValidacaoException.campo("de", "Período inválido.");
        if (Duration.between(de, ate).toDays() > 400) throw ValidacaoException.campo("de", "Período máximo de 400 dias.");
        List<Consumo> itens = repo.consumo(bar, de, ate);
        BigDecimal desvio = BigDecimal.ZERO, perdas = BigDecimal.ZERO;
        for (Consumo c : itens) {
            desvio = desvio.add(c.custoDesvio());
            perdas = perdas.add(c.custoPerdas());
        }
        BigDecimal teorico = BigDecimal.ZERO;
        for (Consumo c : itens) teorico = teorico.add(c.vendas().add(c.usoPreparo()).multiply(c.custoUnitario()));
        return new RelatorioConsumo(itens, desvio, perdas, teorico.setScale(2, RoundingMode.HALF_UP));
    }

    // ------------------------------------------------------------------ apoio
    private static String grupo(ReceitaForm f) {
        String g = f.grupo() == null ? null : f.grupo().trim().toUpperCase();
        if (g == null || !Receitas.GRUPOS.contains(g)) throw ValidacaoException.campo("grupo", "Escolha drink, porção ou pré-preparo.");
        return g;
    }

    /** Valida o formulário e devolve o nome limpo. */
    private String validar(UUID bar, ReceitaForm f, String grupo, UUID id) {
        Validador v = new Validador().texto("nome", f.nome(), 80, "Informe o nome.");
        boolean preparo = "PREPARO".equals(grupo);
        if (preparo) {
            if (f.unidade() == null || !UNIDADES.contains(f.unidade())) v.erro("unidade", "Escolha em que o preparo é medido (g, ml ou unidade).");
            if (f.rendimento() == null || f.rendimento().signum() <= 0) v.erro("rendimento", "Informe quanto uma receita rende.");
            if (f.validadeDias() != null && (f.validadeDias() < 0 || f.validadeDias() > 3650)) v.erro("validadeDias", "Entre 0 e 3650 dias.");
            if (f.estoqueMinimo() != null && f.estoqueMinimo().signum() < 0) v.erro("estoqueMinimo", "Não pode ser negativo.");
        } else if (f.precoVenda() == null || f.precoVenda().signum() < 0) {
            v.erro("precoVenda", "Informe o preço de venda.");
        }
        if (f.itens() == null || f.itens().isEmpty()) v.erro("itens", "Coloque pelo menos um ingrediente.");
        v.lancar();
        String nome = Validador.limpo(f.nome());
        if (estoque.produtoComNome(bar, nome, id)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        if (f.categoriaId() != null && estoque.categoria(bar, f.categoriaId()).isEmpty()) throw ValidacaoException.campo("categoriaId", "Categoria não encontrada.");
        itensValidos(bar, f.itens(), id);
        return nome;
    }

    /** Cada ingrediente: do bar, que pode entrar em receita, sem repetir, quantidade > 0 e fator entre 1 e 10. */
    private List<ItemReceitaForm> itensValidos(UUID bar, List<ItemReceitaForm> itens, UUID propria) {
        if (itens == null) return List.of();
        Set<UUID> vistos = new LinkedHashSet<>();
        for (ItemReceitaForm i : itens) {
            if (i.insumoId() == null) throw ValidacaoException.campo("itens", "Escolha o ingrediente.");
            if (i.insumoId().equals(propria)) throw ValidacaoException.campo("itens", "A receita não pode ser ingrediente dela mesma.");
            if (!vistos.add(i.insumoId())) throw ValidacaoException.campo("itens", "Ingrediente repetido na receita.");
            if (repo.tipoIngrediente(bar, i.insumoId()).isEmpty()) throw ValidacaoException.campo("itens", "Ingrediente não encontrado.");
            if (i.quantidade() == null || i.quantidade().signum() <= 0) throw ValidacaoException.campo("itens", "Informe a quantidade de cada ingrediente.");
            if (i.fator() != null && (i.fator().compareTo(BigDecimal.ONE) < 0 || i.fator().compareTo(DEZ) > 0))
                throw ValidacaoException.campo("itens", "O fator de correção vai de 1 a 10.");
        }
        return itens;
    }

    private static List<ItemFichaForm> ficha(List<ItemReceitaForm> itens) {
        return itens.stream().map(i -> new ItemFichaForm(i.insumoId(), i.quantidade(), i.fator() == null ? BigDecimal.ONE : i.fator())).toList();
    }

    /** Custo de uma receita pela ficha do formulário (para o custo do pré-preparo ainda sem produção). */
    private BigDecimal custoPrevisto(UUID bar, List<ItemReceitaForm> itens) {
        BigDecimal total = BigDecimal.ZERO;
        for (ItemReceitaForm i : itens) {
            BigDecimal custoUn = estoque.produto(bar, i.insumoId()).map(p -> p.custoUnitario()).orElse(BigDecimal.ZERO);
            total = total.add(RegrasReceita.bruta(i.quantidade(), i.fator()).multiply(custoUn));
        }
        return total;
    }

    private BigDecimal custoAtual(UUID bar, UUID id) {
        return estoque.produto(bar, id).map(p -> p.custoUnitario()).orElse(BigDecimal.ZERO);
    }

    private List<UUID> adicionais(UUID bar, List<UUID> ids) {
        if (ids == null) return List.of();
        Set<UUID> validos = new LinkedHashSet<>();
        for (UUID a : ids) {
            if (repo.adicional(bar, a).isEmpty()) throw ValidacaoException.campo("adicionais", "Adicional não encontrado.");
            validos.add(a);
        }
        return List.copyOf(validos);
    }

    private String validarAdicional(UUID bar, AdicionalForm f, UUID id) {
        Validador v = new Validador().texto("nome", f.nome(), 60, "Informe o nome do adicional.");
        if (f.precoVenda() == null || f.precoVenda().signum() < 0) v.erro("precoVenda", "Informe o preço (0 se for grátis).");
        v.lancar();
        String nome = Validador.limpo(f.nome());
        if (repo.adicionalComNome(bar, nome, id)) throw new DuplicidadeException("nome", "Já existe um adicional com este nome.");
        return nome;
    }

    private List<UUID> produtos(UUID bar, List<UUID> ids) {
        if (ids == null) return List.of();
        Set<UUID> ok = new LinkedHashSet<>();
        for (UUID p : ids) {
            if (!repo.produtoVendavel(bar, p)) throw ValidacaoException.campo("produtoIds", "Item do cardápio não encontrado.");
            ok.add(p);
        }
        return List.copyOf(ok);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
