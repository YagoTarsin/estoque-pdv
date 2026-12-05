package br.com.masmorra.impressao.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Texto da bobina de 58 mm (32 colunas, SEM acento: convenção validada nos testes da impressora POS-58).
 * Os modelos são os de docs/templates_impressao do sistema antigo.
 */
public final class Cupom {

    public static final int COLUNAS = 32;
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private Cupom() {
    }

    public record Linha(int quantidade, String nome, BigDecimal valor) {
    }

    /** Comanda de produção (sem preço). {@code rotulo}: null ou "COZINHA". */
    public static String comanda(String referencia, String operador, Instant quando, ZoneId fuso, List<Linha> itens, String rotulo) {
        List<String> l = new ArrayList<>();
        if (rotulo != null) l.add(centro("*** " + rotulo + " ***"));
        l.add(corta(texto(referencia)));
        l.add("Hora: " + HORA.withZone(fuso).format(quando));
        l.add(corta("Garcom: " + texto(operador)));
        l.add("=".repeat(COLUNAS));
        for (Linha i : itens) quebrar("- " + i.quantidade() + "x " + texto(i.nome()), l);
        l.add("");
        return String.join("\n", l);
    }

    public static String comprovante(String nomeBar, long numero, Instant quando, ZoneId fuso, String operador, List<Linha> itens,
                                     BigDecimal desconto, BigDecimal total, String formas, BigDecimal troco) {
        List<String> l = new ArrayList<>();
        l.add(centro(texto(nomeBar).toUpperCase(Locale.ROOT)));
        l.add(centro("Comprovante nao fiscal"));
        l.add("-".repeat(COLUNAS));
        l.add(colunas("Data:", DATA_HORA.withZone(fuso).format(quando)));
        l.add(colunas("Venda:", String.valueOf(numero)));
        l.add(colunas("Operador:", texto(operador)));
        l.add("-".repeat(COLUNAS));
        for (Linha i : itens) l.add(colunas(i.quantidade() + "x " + texto(i.nome()), moeda(i.valor())));
        l.add("=".repeat(COLUNAS));
        if (desconto != null && desconto.signum() > 0) l.add(colunas("DESCONTO", "-" + moeda(desconto)));
        l.add(colunas("TOTAL", moeda(total)));
        quebrar("Pagamento: " + texto(formas), l);
        if (troco != null && troco.signum() > 0) l.add(colunas("TROCO", moeda(troco)));
        l.add("-".repeat(COLUNAS));
        l.add(centro("Obrigado pela preferencia!"));
        l.add(centro("Este cupom nao possui valor fiscal"));
        l.add("");
        return String.join("\n", l);
    }

    public static String teste(String terminal) {
        return String.join("\n", centro("TESTE DE IMPRESSAO"), centro("Terminal " + texto(terminal)), "-".repeat(COLUNAS),
                "0123456789012345678901234567890 1", centro("Masmorra PDV"), "");
    }

    /** Sem acento e sem caracteres fora do ASCII imprimível. */
    public static String texto(String s) {
        if (s == null) return "";
        String semAcento = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.replaceAll("[^\\x20-\\x7E]", "");
    }

    static String moeda(BigDecimal v) {
        return "R$ " + v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Nome à esquerda, valor à direita (nome cortado se não couber). */
    static String colunas(String esquerda, String direita) {
        int espaco = COLUNAS - direita.length() - 1;
        String e = esquerda.length() > espaco ? esquerda.substring(0, Math.max(0, espaco)) : esquerda;
        return e + " ".repeat(Math.max(1, COLUNAS - e.length() - direita.length())) + direita;
    }

    static String centro(String s) {
        String t = corta(s);
        return " ".repeat((COLUNAS - t.length()) / 2) + t;
    }

    private static String corta(String s) {
        return s.length() > COLUNAS ? s.substring(0, COLUNAS) : s;
    }

    private static void quebrar(String s, List<String> linhas) {
        String resto = s;
        while (resto.length() > COLUNAS) {
            linhas.add(resto.substring(0, COLUNAS));
            resto = "  " + resto.substring(COLUNAS);
        }
        linhas.add(resto);
    }
}
