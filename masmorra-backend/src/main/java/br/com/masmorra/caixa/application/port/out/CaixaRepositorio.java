package br.com.masmorra.caixa.application.port.out;

import br.com.masmorra.caixa.domain.model.Caixa.Movimento;
import br.com.masmorra.caixa.domain.model.Caixa.Totais;
import br.com.masmorra.caixa.domain.model.Caixa.Turno;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CaixaRepositorio {

    Optional<Turno> aberto(UUID bar);

    Optional<Turno> turno(UUID bar, UUID id);

    List<Turno> desde(UUID bar, Instant inicio);

    void abrir(UUID bar, UUID id, BigDecimal troco, String operador, String abertoPor);

    void registrarMovimento(UUID turnoId, UUID id, String tipo, BigDecimal valor, String motivo, String usuario);

    List<Movimento> movimentos(UUID turnoId);

    Totais totais(UUID turnoId);

    void fechar(UUID bar, UUID id, BigDecimal dinheiro, BigDecimal cartao, BigDecimal pix, String observacao, String fechadoPor, long version);
}
