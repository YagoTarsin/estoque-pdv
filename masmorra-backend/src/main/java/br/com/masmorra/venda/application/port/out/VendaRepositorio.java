package br.com.masmorra.venda.application.port.out;

import br.com.masmorra.venda.domain.model.Venda.Catalogo;
import br.com.masmorra.venda.domain.model.Venda.Detalhe;
import br.com.masmorra.venda.domain.model.Venda.Precificado;
import br.com.masmorra.venda.domain.model.Venda.Resumo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VendaRepositorio {

    Catalogo catalogo(UUID bar);

    Optional<Precificado> precoProduto(UUID bar, UUID produtoId);

    Optional<Precificado> precoCombo(UUID bar, UUID comboId);

    Optional<Detalhe> detalhe(UUID bar, UUID id);

    List<Resumo> ultimas(UUID bar, int limite);

    List<Resumo> doTurno(UUID bar, UUID turnoId);

    /** Cancela só se ainda estiver concluída; false = outro terminal cancelou antes (não devolver o estoque de novo). */
    boolean cancelar(UUID bar, UUID id, String usuario, String motivo);
}
