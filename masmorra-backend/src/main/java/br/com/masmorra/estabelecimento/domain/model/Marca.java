package br.com.masmorra.estabelecimento.domain.model;

/** Identidade visual do bar: nome e logotipo (Configurações → Modificar logotipo). */
public record Marca(String nome, String nomeSistema, String logoKey) {

    /** Envio do logotipo: chave devolvida por POST /arquivos (null = voltar ao logotipo padrão). */
    public record LogoForm(String chave) {
    }
}
