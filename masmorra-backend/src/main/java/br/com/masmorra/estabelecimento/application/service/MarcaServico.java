package br.com.masmorra.estabelecimento.application.service;

import br.com.masmorra.estabelecimento.application.port.out.MarcaRepositorio;
import br.com.masmorra.estabelecimento.domain.model.Marca;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class MarcaServico {

    private static final Marca PADRAO = new Marca("Masmorra", "Masmorra", null);

    private final MarcaRepositorio repo;

    public MarcaServico(MarcaRepositorio repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public Marca publica() {
        return repo.marcaPadrao().orElse(PADRAO);
    }

    @Transactional(readOnly = true)
    public Marca doBar(UUID bar) {
        return repo.marca(bar).orElseThrow(() -> new NaoEncontradoException("Bar não encontrado"));
    }

    /** A chave tem de ser um arquivo deste bar (enviado por POST /arquivos). */
    @Transactional
    public Marca trocarLogo(UUID bar, String chave) {
        String c = Validador.limpo(chave);
        if (c != null && (!c.startsWith("bar/" + bar + "/") || c.contains("..") || c.length() > 200)) {
            throw ValidacaoException.campo("chave", "Imagem inválida.");
        }
        repo.gravarLogo(bar, c);
        return doBar(bar);
    }
}
