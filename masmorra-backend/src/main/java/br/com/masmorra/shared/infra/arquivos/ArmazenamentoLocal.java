package br.com.masmorra.shared.infra.arquivos;

import br.com.masmorra.shared.domain.ArmazenamentoArquivos;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NegocioException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Fotos em disco ({@code app.arquivos.pasta}). Só JPG, PNG e WEBP, até 5 MB. */
@Component
class ArmazenamentoLocal implements ArmazenamentoArquivos {

    private static final Map<String, String> EXTENSOES = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");
    private static final Pattern CHAVE = Pattern.compile("^bar/[0-9a-f-]{36}/[0-9a-f-]{36}\\.(jpg|png|webp)$");
    private static final int MAXIMO = 5 * 1024 * 1024;

    private final Path raiz;

    ArmazenamentoLocal(@Value("${app.arquivos.pasta:./dados/arquivos}") String pasta) {
        this.raiz = Path.of(pasta).toAbsolutePath().normalize();
    }

    @Override
    public String gravar(UUID barId, byte[] conteudo, String tipo) {
        String ext = EXTENSOES.get(tipo);
        if (ext == null) throw new NegocioException("Envie uma imagem JPG, PNG ou WEBP.");
        if (conteudo.length == 0 || conteudo.length > MAXIMO) throw new NegocioException("A imagem precisa ter até 5 MB.");
        String chave = "bar/" + barId + "/" + Ids.novo() + "." + ext;
        try {
            Path destino = raiz.resolve(chave);
            Files.createDirectories(destino.getParent());
            Files.write(destino, conteudo);
            return chave;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<Arquivo> ler(String chave) {
        if (chave == null || !CHAVE.matcher(chave).matches()) return Optional.empty();
        Path arquivo = raiz.resolve(chave).normalize();
        if (!arquivo.startsWith(raiz) || !Files.isRegularFile(arquivo)) return Optional.empty();
        try {
            String ext = chave.substring(chave.lastIndexOf('.') + 1);
            String tipo = ext.equals("jpg") ? "image/jpeg" : "image/" + ext;
            return Optional.of(new Arquivo(Files.readAllBytes(arquivo), tipo));
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
