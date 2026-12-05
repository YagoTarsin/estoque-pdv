package br.com.masmorra.impressao.application.port.out;

import br.com.masmorra.impressao.domain.model.Cupom.Linha;
import br.com.masmorra.impressao.domain.model.Impressao.Terminal;
import br.com.masmorra.impressao.domain.model.Impressao.Trabalho;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ImpressaoRepositorio {

    List<Terminal> terminais(UUID bar);

    Optional<Terminal> terminal(UUID bar, UUID id);

    Optional<Terminal> terminalPorCodigo(UUID bar, String codigo);

    boolean codigoEmUso(UUID bar, String codigo, UUID ignorar);

    void inserirTerminal(UUID bar, UUID id, String codigo, String nome, boolean principal, boolean cozinha, boolean comprovante, boolean ficha);

    void atualizarTerminal(UUID bar, UUID id, String codigo, String nome, boolean principal, boolean cozinha, boolean comprovante,
                           boolean ficha, long version);

    void excluirTerminal(UUID bar, UUID id);

    void configurarImpressoras(UUID bar, UUID id, boolean principal, String impressoraPrincipal, boolean cozinha, String impressoraCozinha);

    void gravarImpressorasDisponiveis(UUID terminalId, String impressoras);

    /** Primeiro terminal (por código) com a coluna ligada: para onde vai a comanda da cozinha de quem não imprime. */
    Optional<UUID> primeiroTerminalQue(UUID bar, String coluna);

    void gravarToken(UUID id, String hash);

    /** Terminal dono do token (o agente se identifica só por ele). Devolve [barId, terminalId]. */
    Optional<UUID[]> terminalPorToken(String hash);

    boolean existeTerminalQue(UUID bar, String coluna);

    void enfileirar(UUID bar, UUID id, String tipo, String destino, UUID terminalId, String conteudo, UUID referencia);

    /** Pega os pendentes que este terminal deve imprimir (os dele e os sem terminal dos destinos que ele atende). */
    List<Trabalho> pegarPendentes(UUID bar, UUID terminalId, int limite);

    void concluir(UUID terminalId, UUID trabalhoId, boolean ok, String erro);

    void marcarVisto(UUID terminalId);

    // dados da venda para o comprovante
    record VendaCupom(long numero, Instant quando, String operador, BigDecimal desconto, BigDecimal total, String formas,
                      BigDecimal troco, List<Linha> itens) {
    }

    Optional<VendaCupom> vendaCupom(UUID bar, UUID vendaId);

    String nomeBar(UUID bar);

    String fuso(UUID bar);
}
