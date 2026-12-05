package br.com.masmorra.estoque.application.service;

import br.com.masmorra.estoque.application.port.out.EstoqueRepositorio;
import br.com.masmorra.estoque.domain.model.Estoque.Barril;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilForm;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.ChoppForm;
import br.com.masmorra.estoque.domain.model.Estoque.Dose;
import br.com.masmorra.estoque.domain.model.Estoque.DoseForm;
import br.com.masmorra.estoque.domain.model.Estoque.Encerramento;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.RegrasEstoque;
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
import java.util.List;
import java.util.UUID;

/**
 * Chopp: a marca é um produto CHOPP (estoque em ml, custo médio por ml); cada tamanho de copo é um produto COMPOSTO
 * com ficha apontando para a marca; o volume entra por barril (fila: um na torneira, os outros cheios).
 */
@Service
public class ChoppServico {

    private final EstoqueRepositorio repo;

    public ChoppServico(EstoqueRepositorio repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<Chopp> listar(UUID bar) {
        return repo.chopps(bar);
    }

    /** Wizard "Criar chopp completo": marca + tamanhos + primeiro barril (opcional). */
    @Transactional
    public Chopp criar(UUID bar, ChoppForm f, String usuario) {
        RegrasEstoque.validarChopp(f, true);
        String nome = Validador.limpo(f.nome());
        if (repo.produtoComNome(bar, nome, null)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        categoria(bar, f.categoriaId());
        UUID id = Ids.novo();
        repo.inserirProduto(bar, id, "CHOPP", nome, f.categoriaId(), "ML", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                f.estoqueMinimo() == null ? BigDecimal.ZERO : f.estoqueMinimo(), "BAR", Validador.limpo(f.fornecedor()),
                Validador.limpo(f.fotoKey()));
        if (f.custoBarril() != null && f.barril() == null) repo.definirCustoMl(bar, id, custoMl(f.custoBarril()));
        if (f.doses() != null) for (DoseForm d : f.doses()) criarDose(bar, id, nome, f.categoriaId(), d);
        if (f.barril() != null) adicionarBarril(bar, id, f.barril(), usuario);
        return buscar(bar, id);
    }

    @Transactional
    public Chopp atualizar(UUID bar, UUID id, ChoppForm f) {
        Chopp atual = buscar(bar, id);
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        RegrasEstoque.validarChopp(f, false);
        String nome = Validador.limpo(f.nome());
        if (repo.produtoComNome(bar, nome, id)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        categoria(bar, f.categoriaId());
        repo.atualizarProduto(bar, id, nome, f.categoriaId(), "ML", BigDecimal.ZERO, atual.custoMl(),
                f.estoqueMinimo() == null ? BigDecimal.ZERO : f.estoqueMinimo(), "BAR", Validador.limpo(f.fornecedor()),
                Validador.limpo(f.fotoKey()), f.version());
        if (f.custoBarril() != null) repo.definirCustoMl(bar, id, custoMl(f.custoBarril()));
        return buscar(bar, id);
    }

    /** Edita um tamanho (nome, categoria, ml e preço), como o "Editar dose" do app antigo. */
    @Transactional
    public Chopp atualizarDose(UUID bar, UUID choppId, UUID doseId, DoseForm d) {
        Chopp c = buscar(bar, choppId);
        if (c.doses().stream().noneMatch(x -> x.produtoId().equals(doseId))) throw new NaoEncontradoException("Tamanho não encontrado");
        validarDose(d);
        String nome = Validador.limpo(d.nome()) != null ? Validador.limpo(d.nome()) : RegrasEstoque.nomeDose(c.nome(), d.ml());
        if (nome.length() > 80) throw ValidacaoException.campo("nome", "Máximo de 80 caracteres.");
        if (repo.produtoComNome(bar, nome, doseId)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        UUID categoria = d.categoriaId() != null ? d.categoriaId() : c.categoriaId();
        categoria(bar, categoria);
        repo.atualizarDose(bar, doseId, nome, categoria, d.precoVenda());
        repo.gravarFicha(doseId, List.of(new ItemFichaForm(choppId, d.ml())));
        return buscar(bar, choppId);
    }

    /** Custo/ml a partir do custo de um barril padrão de 50 L (regra do app antigo quando não há barril). */
    private static BigDecimal custoMl(BigDecimal custoBarril) {
        return custoBarril.divide(BigDecimal.valueOf(50_000), 6, RoundingMode.HALF_UP);
    }

    private static void validarDose(DoseForm d) {
        if (d.ml() == null || d.ml().signum() <= 0 || d.precoVenda() == null || d.precoVenda().signum() < 0)
            throw ValidacaoException.campo("ml", "Informe o tamanho em ml e o preço.");
    }

    @Transactional
    public void excluir(UUID bar, UUID id) {
        Chopp c = buscar(bar, id);
        if (c.barris().stream().anyMatch(b -> "NA_TORNEIRA".equals(b.situacao()) && b.restanteMl().signum() > 0)) {
            throw new ConflitoNegocioException("Encerre o barril que está na torneira antes de excluir o chopp.");
        }
        for (Dose d : c.doses()) repo.excluirProduto(bar, d.produtoId());
        repo.excluirProduto(bar, id);
    }

    @Transactional
    public Chopp adicionarDose(UUID bar, UUID choppId, DoseForm d) {
        Chopp c = buscar(bar, choppId);
        validarDose(d);
        criarDose(bar, choppId, c.nome(), c.categoriaId(), d);
        return buscar(bar, choppId);
    }

    @Transactional
    public Chopp removerDose(UUID bar, UUID choppId, UUID doseId) {
        Chopp c = buscar(bar, choppId);
        if (c.doses().stream().noneMatch(d -> d.produtoId().equals(doseId))) throw new NaoEncontradoException("Tamanho não encontrado");
        repo.excluirProduto(bar, doseId);
        return buscar(bar, choppId);
    }

    /** Barril novo: vai para a torneira se não houver nenhum; senão entra na fila. O volume soma no estoque com custo médio. */
    @Transactional
    public Chopp adicionarBarril(UUID bar, UUID choppId, BarrilForm b, String usuario) {
        Chopp c = buscar(bar, choppId);
        Validador v = new Validador();
        RegrasEstoque.validarBarril(b, v);
        v.lancar();
        if (repo.numeroBarrilEmUso(choppId, b.numero())) throw new DuplicidadeException("numero", "Já existe um barril ativo com este número.");
        UUID id = Ids.novo();
        repo.inserirBarril(bar, id, choppId, b.numero(), b.volumeMl(), b.custo(), repo.temTorneira(choppId) ? "CHEIO" : "NA_TORNEIRA");
        BigDecimal custoMl = b.custo().divide(b.volumeMl(), 6, RoundingMode.HALF_UP);
        BigDecimal novoCusto = RegrasEstoque.precoMedio(c.quantidadeMl(), c.custoMl(), b.volumeMl(), custoMl);
        repo.movimentar(bar, choppId, "BARRIL", b.volumeMl(), novoCusto, id, "Barril nº " + b.numero(), usuario);
        return buscar(bar, choppId);
    }

    /**
     * Encerra o barril: o que sobrou vira perda "Sobra de barril" (custo pelo custo/ml do barril; receita potencial pela
     * menor dose) e sai do estoque; o próximo barril cheio vai para a torneira.
     */
    @Transactional
    public Encerramento encerrarBarril(UUID bar, UUID barrilId, String usuario) {
        UUID[] dono = new UUID[1];
        Barril b = repo.barril(bar, barrilId, dono).orElseThrow(() -> new NaoEncontradoException("Barril não encontrado"));
        if ("ESGOTADO".equals(b.situacao())) throw new NegocioException("Este barril já foi encerrado.");
        UUID choppId = dono[0];
        BigDecimal vendido = b.vendidoMl().min(b.volumeMl());
        BigDecimal residuo = b.volumeMl().subtract(vendido).max(BigDecimal.ZERO);
        BigDecimal custoMl = b.volumeMl().signum() > 0 ? b.custo().divide(b.volumeMl(), 6, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal custoPerda = residuo.multiply(custoMl).setScale(2, RoundingMode.HALF_UP);
        BigDecimal receita = repo.menorDose(choppId)
                .filter(d -> d[0].signum() > 0)
                .map(d -> residuo.divide(d[0], 6, RoundingMode.HALF_UP).multiply(d[1]).setScale(2, RoundingMode.HALF_UP))
                .orElse(BigDecimal.ZERO.setScale(2));
        // vendido além do volume (arredondamento das doses no último barril): o saldo baixou a mais, devolve a diferença
        BigDecimal excedente = b.vendidoMl().subtract(b.volumeMl());
        if (excedente.signum() > 0) repo.movimentar(bar, choppId, "AJUSTE", excedente, null, barrilId, "Excedente do barril nº " + b.numero(), usuario);
        if (residuo.signum() > 0) {
            TipoPerda sobra = repo.tipoPerdaDoSistema(bar, "SOBRA_BARRIL")
                    .orElseThrow(() -> new NegocioException("Tipo de perda 'Sobra de barril' não cadastrado."));
            UUID perdaId = Ids.novo();
            repo.inserirPerda(bar, perdaId, sobra.id(), choppId, "Resíduo ao encerrar o barril nº " + b.numero(), residuo, "ML",
                    custoPerda, receita, "BARRIL", barrilId, usuario);
            repo.movimentar(bar, choppId, "PERDA", residuo.negate(), null, perdaId, "Sobra do barril nº " + b.numero(), usuario);
        }
        repo.encerrarBarril(barrilId);
        repo.abrirProximoBarril(choppId);
        return new Encerramento(residuo, custoPerda, receita);
    }

    private void criarDose(UUID bar, UUID choppId, String marca, UUID categoriaChopp, DoseForm d) {
        String nome = Validador.limpo(d.nome()) != null ? Validador.limpo(d.nome()) : RegrasEstoque.nomeDose(marca, d.ml());
        if (repo.produtoComNome(bar, nome, null)) throw new DuplicidadeException("doses", "Já existe o tamanho " + nome + ".");
        UUID categoriaId = d.categoriaId() != null ? d.categoriaId() : categoriaChopp;
        categoria(bar, categoriaId);
        UUID doseId = Ids.novo();
        repo.inserirProduto(bar, doseId, "COMPOSTO", nome, categoriaId, "UN", d.precoVenda(), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, "BAR", null, null);
        repo.gravarFicha(doseId, List.of(new ItemFichaForm(choppId, d.ml())));
    }

    private void categoria(UUID bar, UUID categoriaId) {
        if (categoriaId != null && repo.categoria(bar, categoriaId).isEmpty()) throw ValidacaoException.campo("categoriaId", "Categoria não encontrada.");
    }

    private Chopp buscar(UUID bar, UUID id) {
        return repo.chopp(bar, id).orElseThrow(() -> new NaoEncontradoException("Chopp não encontrado"));
    }
}
