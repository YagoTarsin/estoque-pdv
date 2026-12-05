package br.com.masmorra.shared.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * Fotos de produtos e combos. O banco guarda só a chave ({@code foto_key}); o arquivo fica fora dele (antes era BYTEA no
 * Supabase). Implementação local em disco por enquanto; S3 (padrão Sereno) entra trocando o adaptador.
 */
public interface ArmazenamentoArquivos {

    record Arquivo(byte[] conteudo, String tipo) {
    }

    /** Grava e devolve a chave ({@code bar/<barId>/<uuid>.<ext>}). */
    String gravar(UUID barId, byte[] conteudo, String tipo);

    Optional<Arquivo> ler(String chave);
}
