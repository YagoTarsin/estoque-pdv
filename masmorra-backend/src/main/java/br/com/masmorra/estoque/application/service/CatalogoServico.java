package br.com.masmorra.estoque.application.service;

import br.com.masmorra.estoque.application.port.out.EstoqueRepositorio;
import br.com.masmorra.estoque.domain.model.Estoque.Categoria;
import br.com.masmorra.estoque.domain.model.Estoque.CategoriaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Combo;
import br.com.masmorra.estoque.domain.model.Estoque.ComboForm;
import br.com.masmorra.estoque.domain.model.Estoque.Produto;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerdaForm;
import br.com.masmorra.estoque.domain.model.RegrasEstoque;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Parâmetros do catálogo: categorias, tipos de perda e combos. */
@Service
public class CatalogoServico {

    private final EstoqueRepositorio repo;

    public CatalogoServico(EstoqueRepositorio repo) {
        this.repo = repo;
    }

    // ------------------------------------------------------------------ categorias
    @Transactional(readOnly = true)
    public List<Categoria> categorias(UUID bar) {
        return repo.categorias(bar);
    }

    @Transactional
    public Categoria criarCategoria(UUID bar, CategoriaForm f) {
        String nome = validarCategoria(bar, f, null);
        UUID id = Ids.novo();
        repo.inserirCategoria(bar, id, nome, f.ordem() == null ? repo.categorias(bar).size() + 1 : f.ordem(),
                Boolean.TRUE.equals(f.ocultarPdv()), Boolean.TRUE.equals(f.ocultarEstoque()));
        return repo.categoria(bar, id).orElseThrow();
    }

    @Transactional
    public Categoria atualizarCategoria(UUID bar, UUID id, CategoriaForm f) {
        Categoria atual = repo.categoria(bar, id).orElseThrow(() -> new NaoEncontradoException("Categoria não encontrada"));
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        String nome = validarCategoria(bar, f, id);
        repo.atualizarCategoria(bar, id, nome, f.ordem() == null ? atual.ordem() : f.ordem(), Boolean.TRUE.equals(f.ocultarPdv()),
                Boolean.TRUE.equals(f.ocultarEstoque()), f.version());
        return repo.categoria(bar, id).orElseThrow();
    }

    @Transactional
    public void excluirCategoria(UUID bar, UUID id) {
        Categoria c = repo.categoria(bar, id).orElseThrow(() -> new NaoEncontradoException("Categoria não encontrada"));
        if (c.produtos() > 0) {
            throw new ConflitoNegocioException("A categoria tem " + c.produtos() + " item(ns). Mude a categoria deles antes de excluir.");
        }
        repo.excluirCategoria(bar, id);
    }

    private String validarCategoria(UUID bar, CategoriaForm f, UUID ignorar) {
        new Validador().texto("nome", f.nome(), 60, "Informe o nome da categoria.").lancar();
        String nome = Validador.limpo(f.nome());
        if (repo.categoriaComNome(bar, nome, ignorar)) throw new DuplicidadeException("nome", "Já existe uma categoria com este nome.");
        return nome;
    }

    // ------------------------------------------------------------------ tipos de perda
    @Transactional(readOnly = true)
    public List<TipoPerda> tiposPerda(UUID bar) {
        return repo.tiposPerda(bar);
    }

    @Transactional
    public TipoPerda criarTipoPerda(UUID bar, TipoPerdaForm f) {
        new Validador().texto("nome", f.nome(), 60, "Informe o nome do tipo de perda.").lancar();
        String nome = Validador.limpo(f.nome());
        if (repo.tipoPerdaComNome(bar, nome)) throw new DuplicidadeException("nome", "Já existe um tipo de perda com este nome.");
        UUID id = Ids.novo();
        repo.inserirTipoPerda(bar, id, nome, null, Boolean.TRUE.equals(f.consumoProprio()));
        return repo.tipoPerda(bar, id).orElseThrow();
    }

    @Transactional
    public void excluirTipoPerda(UUID bar, UUID id) {
        TipoPerda t = repo.tipoPerda(bar, id).orElseThrow(() -> new NaoEncontradoException("Tipo de perda não encontrado"));
        if (t.codigoSistema() != null) throw new ConflitoNegocioException("Este tipo é usado pelo próprio sistema e não pode ser excluído.");
        repo.excluirTipoPerda(bar, id);
    }

    // ------------------------------------------------------------------ combos
    @Transactional(readOnly = true)
    public List<Combo> combos(UUID bar) {
        return repo.combos(bar);
    }

    @Transactional
    public Combo criarCombo(UUID bar, ComboForm f) {
        String nome = validarCombo(bar, f, null);
        UUID id = Ids.novo();
        repo.inserirCombo(bar, id, nome, f.categoriaId(), f.precoVenda(), f.produtoBaseId(), f.quantidadeBase(), Validador.limpo(f.fotoKey()));
        return repo.combo(bar, id).orElseThrow();
    }

    @Transactional
    public Combo atualizarCombo(UUID bar, UUID id, ComboForm f) {
        repo.combo(bar, id).orElseThrow(() -> new NaoEncontradoException("Combo não encontrado"));
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        String nome = validarCombo(bar, f, id);
        repo.atualizarCombo(bar, id, nome, f.categoriaId(), f.precoVenda(), f.produtoBaseId(), f.quantidadeBase(),
                Validador.limpo(f.fotoKey()), f.version());
        return repo.combo(bar, id).orElseThrow();
    }

    @Transactional
    public void excluirCombo(UUID bar, UUID id) {
        repo.combo(bar, id).orElseThrow(() -> new NaoEncontradoException("Combo não encontrado"));
        repo.excluirCombo(bar, id);
    }

    private String validarCombo(UUID bar, ComboForm f, UUID ignorar) {
        RegrasEstoque.validarCombo(f);
        String nome = Validador.limpo(f.nome());
        if (repo.comboComNome(bar, nome, ignorar)) throw new DuplicidadeException("nome", "Já existe um combo com este nome.");
        Produto base = repo.produto(bar, f.produtoBaseId())
                .orElseThrow(() -> ValidacaoException.campo("produtoBaseId", "Produto base não encontrado."));
        if (!"PRODUTO".equals(base.tipo())) throw ValidacaoException.campo("produtoBaseId", "O combo precisa ser de um produto com estoque próprio.");
        if (f.categoriaId() != null && repo.categoria(bar, f.categoriaId()).isEmpty())
            throw ValidacaoException.campo("categoriaId", "Categoria não encontrada.");
        return nome;
    }
}
