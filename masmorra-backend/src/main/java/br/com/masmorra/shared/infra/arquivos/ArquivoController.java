package br.com.masmorra.shared.infra.arquivos;

import br.com.masmorra.shared.domain.ArmazenamentoArquivos;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Envio e leitura das fotos. A leitura é pública (a tag {@code <img>} não manda o token): a chave é um UUID aleatório
 * e as fotos são do cardápio. O envio exige usuário com permissão de cadastrar.
 */
@RestController
class ArquivoController {

    private final ArmazenamentoArquivos armazenamento;
    private final UsuarioAutenticado usuario;

    ArquivoController(ArmazenamentoArquivos armazenamento, UsuarioAutenticado usuario) {
        this.armazenamento = armazenamento;
        this.usuario = usuario;
    }

    @PostMapping(value = "/arquivos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('ESTOQUE_CRIAR', 'ESTOQUE_EDITAR', 'CONFIG_EDITAR')")
    Map<String, String> enviar(@RequestPart("arquivo") MultipartFile arquivo) throws IOException {
        return Map.of("chave", armazenamento.gravar(usuario.barId(), arquivo.getBytes(), arquivo.getContentType()));
    }

    @GetMapping("/arquivos")
    ResponseEntity<byte[]> ler(@RequestParam("chave") String chave) {
        return armazenamento.ler(chave)
                .map(a -> ResponseEntity.ok().contentType(MediaType.parseMediaType(a.tipo()))
                        .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePrivate()).<byte[]>body(a.conteudo()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
