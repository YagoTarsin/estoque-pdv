package br.com.masmorra.estabelecimento.application.port.out;

import br.com.masmorra.estabelecimento.domain.model.Marca;

import java.util.Optional;
import java.util.UUID;

public interface MarcaRepositorio {

    Optional<Marca> marca(UUID bar);

    /** Marca exibida na tela de login, antes de saber o bar: o primeiro cadastrado (instalação local tem um só). */
    Optional<Marca> marcaPadrao();

    void gravarLogo(UUID bar, String chave);
}
