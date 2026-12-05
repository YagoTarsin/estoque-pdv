package br.com.masmorra.shared.domain.impressao;

import java.util.List;
import java.util.UUID;

/**
 * Pedidos de impressão térmica (implementado pelo contexto impressao). Quem vende ou lança só avisa o que aconteceu; a
 * impressão decide os destinos pela configuração dos terminais e grava o texto pronto na fila do agente.
 */
public interface FilaImpressao {

    /** Linha da comanda de produção (sem preço). {@code centroCusto} COZINHA também sai na impressora da cozinha. */
    record LinhaProducao(int quantidade, String nome, String centroCusto) {
    }

    /** Comanda de produção: sai sempre que algo é vendido ou lançado numa conta. */
    void comandaProducao(UUID barId, String referencia, String operador, List<LinhaProducao> linhas);

    /** Comprovante não fiscal da venda (sai nos terminais que imprimem comprovante). */
    void comprovante(UUID barId, UUID vendaId);
}
