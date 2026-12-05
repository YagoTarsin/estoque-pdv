package br.com.masmorra.impressao.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class Impressao {

    private Impressao() {
    }

    /**
     * Um computador do bar. {@code imprimePrincipal}/{@code imprimeCozinha} são o "Impressão habilitada" de cada bloco de
     * Configurar impressora; {@code impressorasDisponiveis} vem do agente instalado nesse PC.
     */
    public record Terminal(UUID id, String codigo, String nome, boolean imprimePrincipal, String impressoraPrincipal,
                           boolean imprimeCozinha, String impressoraCozinha, boolean imprimeComprovante, boolean imprimeFicha,
                           boolean temToken, Instant vistoEm, List<String> impressorasDisponiveis, Instant impressorasVistasEm,
                           long version) {
    }

    /** Tela "Configurar impressora" deste computador (identificado pelo código do terminal). */
    public record ConfigImpressora(Boolean imprimePrincipal, String impressoraPrincipal, Boolean imprimeCozinha,
                                   String impressoraCozinha) {
    }

    /** O agente informa as impressoras instaladas no Windows deste PC. */
    public record ImpressorasDoAgente(List<String> impressoras) {
    }

    public record TerminalForm(String codigo, String nome, Boolean imprimePrincipal, Boolean imprimeCozinha,
                               Boolean imprimeComprovante, Boolean imprimeFicha, Long version) {
    }

    /** Token do agente: aparece uma única vez, na geração. */
    public record TokenGerado(String token) {
    }

    public record Trabalho(UUID id, String tipo, String destino, String impressora, String conteudo, Instant criadoEm) {
    }

    public record Falha(String erro) {
    }
}
