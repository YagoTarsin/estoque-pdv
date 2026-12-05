import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;

/**
 * Agente de impressão do Masmorra PDV (um por computador com impressora térmica).
 * Busca na API os trabalhos deste terminal e imprime na impressora do Windows pelo nome (bobina 58 mm, 32 colunas).
 * Qual impressora usar é escolhido no sistema, em Configurações → Configurar impressora (o agente envia para a API a
 * lista de impressoras instaladas neste PC). As do agente.properties só valem se nada foi escolhido lá.
 *
 * Rodar (JDK 17+, sem compilar nada):  java Agente.java agente.properties
 * Listar as impressoras instaladas:     java Agente.java --impressoras
 */
public class Agente {

    /** Trabalho no JSON da API: id, tipo, destino, impressora (null = usar a do agente.properties) e o texto do cupom. */
    static final Pattern TRABALHO = Pattern.compile("\\{\"id\":\"([0-9a-f-]+)\",\"tipo\":\"([A-Z_]+)\",\"destino\":\"([A-Z]+)\","
            + "\"impressora\":(?:null|\"((?:[^\"\\\\]|\\\\.)*)\"),\"conteudo\":\"((?:[^\"\\\\]|\\\\.)*)\"");

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--impressoras")) {
            for (PrintService s : PrintServiceLookup.lookupPrintServices(null, null)) System.out.println(" - " + s.getName());
            return;
        }
        Properties cfg = new Properties();
        try (var in = new InputStreamReader(new FileInputStream(args.length > 0 ? args[0] : "agente.properties"), StandardCharsets.UTF_8)) {
            cfg.load(in);
        }
        String api = cfg.getProperty("api", "http://localhost:8085/api").replaceAll("/$", "");
        String token = cfg.getProperty("token", "").trim();
        String principal = cfg.getProperty("impressora.principal", "").trim();
        String cozinha = cfg.getProperty("impressora.cozinha", principal).trim();
        int intervalo = Integer.parseInt(cfg.getProperty("intervalo.segundos", "3"));
        float fonte = Float.parseFloat(cfg.getProperty("fonte.tamanho", "8"));
        if (token.isEmpty()) throw new IllegalStateException("Preencha o token do terminal em agente.properties.");

        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        log("Agente iniciado. API " + api);
        long ultimoEnvio = 0;
        while (true) {
            try {
                if (System.currentTimeMillis() - ultimoEnvio > 60_000) {
                    enviarImpressoras(http, api, token);
                    ultimoEnvio = System.currentTimeMillis();
                }
                HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(api + "/agente/trabalhos?limite=5"))
                        .header("X-Token-Terminal", token).timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 403) {
                    log("Token recusado pela API. Gere um novo em Configurações → Configurar impressora → Agente de impressão.");
                } else if (r.statusCode() == 200) {
                    Matcher m = TRABALHO.matcher(r.body());
                    while (m.find()) {
                        String id = m.group(1), destino = m.group(3), texto = desescapar(m.group(5));
                        String escolhida = m.group(4) == null ? "" : desescapar(m.group(4)).trim();
                        String impressora = !escolhida.isEmpty() ? escolhida : "COZINHA".equals(destino) ? cozinha : principal;
                        try {
                            imprimir(impressora, texto, fonte);
                            post(http, api + "/agente/trabalhos/" + id + "/impresso", token, "");
                            log("Impresso " + m.group(2) + " em '" + impressora + "'");
                        } catch (Exception e) {
                            post(http, api + "/agente/trabalhos/" + id + "/falha", token, "{\"erro\":\"" + e.getMessage().replace("\"", "'") + "\"}");
                            log("FALHA ao imprimir " + m.group(2) + ": " + e.getMessage());
                        }
                    }
                }
            } catch (Exception e) {
                log("Sem conexão com a API (" + e.getClass().getSimpleName() + "). Tentando de novo...");
            }
            Thread.sleep(intervalo * 1000L);
        }
    }

    /** Manda para a API os nomes das impressoras instaladas (aparecem na lista de Configurar impressora). */
    static void enviarImpressoras(HttpClient http, String api, String token) throws Exception {
        StringBuilder json = new StringBuilder("{\"impressoras\":[");
        PrintService[] todas = PrintServiceLookup.lookupPrintServices(null, null);
        for (int i = 0; i < todas.length; i++) {
            if (i > 0) json.append(',');
            json.append('"').append(todas[i].getName().replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
        }
        post(http, api + "/agente/impressoras", token, json.append("]}").toString());
    }

    static void imprimir(String nome, String texto, float tamanho) throws Exception {
        if (nome == null || nome.isBlank()) throw new IllegalStateException("nenhuma impressora escolhida (Configurações → Configurar impressora)");
        PrintService alvo = null;
        for (PrintService s : PrintServiceLookup.lookupPrintServices(null, null)) if (s.getName().equalsIgnoreCase(nome)) alvo = s;
        if (alvo == null) throw new IllegalStateException("impressora '" + nome + "' não encontrada");
        List<String> linhas = List.of(texto.split("\n", -1));
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setPrintService(alvo);
        PageFormat pf = job.defaultPage();
        Paper papel = new Paper();
        double largura = 58 / 25.4 * 72, altura = Math.max(200, (linhas.size() + 4) * (tamanho + 3));
        papel.setSize(largura, altura);
        papel.setImageableArea(4, 4, largura - 8, altura - 8);
        pf.setPaper(papel);
        Printable p = (Graphics g, PageFormat f, int pagina) -> {
            if (pagina > 0) return Printable.NO_SUCH_PAGE;
            Graphics2D g2 = (Graphics2D) g;
            g2.translate(f.getImageableX(), f.getImageableY());
            g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.round(tamanho)));
            float y = tamanho;
            for (String l : linhas) {
                g2.drawString(l, 0, y);
                y += tamanho + 2;
            }
            return Printable.PAGE_EXISTS;
        };
        job.setPrintable(p, pf);
        job.print();
    }

    static void post(HttpClient http, String url, String token, String corpo) throws Exception {
        http.send(HttpRequest.newBuilder(URI.create(url)).header("X-Token-Terminal", token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.discarding());
    }

    static String desescapar(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n' -> b.append('\n');
                    case 't' -> b.append('\t');
                    case 'r' -> { }
                    case 'u' -> { b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); i += 4; }
                    default -> b.append(n);
                }
            } else b.append(c);
        }
        return b.toString();
    }

    static void log(String m) {
        System.out.println("[" + LocalTime.now().withNano(0) + "] " + m);
    }

}
