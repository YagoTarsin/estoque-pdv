package br.com.masmorra.shared.infra.web;

import br.com.masmorra.shared.domain.AcessoNegadoException;
import br.com.masmorra.shared.domain.ConflitoDeVersaoException;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.FalhaDeAutenticacaoException;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.ValidacaoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tradução das exceções em {@link ErroResposta}: 404 não encontrado, 422 regra de negócio / campos inválidos,
 * 403 sem permissão, 409 duplicidade / conflito / versão antiga, 400 corpo inválido.
 */
@RestControllerAdvice
public class ExcecaoHandler {

    private static final Logger log = LoggerFactory.getLogger(ExcecaoHandler.class);

    @ExceptionHandler(NaoEncontradoException.class)
    public ResponseEntity<ErroResposta> naoEncontrado(NaoEncontradoException ex) {
        return resposta(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(NegocioException.class)
    public ResponseEntity<ErroResposta> negocio(NegocioException ex) {
        return resposta(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    }

    @ExceptionHandler({AcessoNegadoException.class, AccessDeniedException.class})
    public ResponseEntity<ErroResposta> acessoNegado(RuntimeException ex) {
        return resposta(HttpStatus.FORBIDDEN, "Acesso não autorizado");
    }

    @ExceptionHandler({ConflitoDeVersaoException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ErroResposta> conflitoDeVersao(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErroResposta.comCodigo(409,
                "O registro foi alterado por outra pessoa. Recarregue e tente novamente.", "VERSAO_CONFLITANTE"));
    }

    @ExceptionHandler(ConflitoNegocioException.class)
    public ResponseEntity<ErroResposta> conflitoNegocio(ConflitoNegocioException ex) {
        return resposta(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(FalhaDeAutenticacaoException.class)
    public ResponseEntity<ErroResposta> falhaDeAutenticacao(FalhaDeAutenticacaoException ex) {
        return ResponseEntity.status(ex.getTipo().status())
                .body(ErroResposta.comCodigoEDados(ex.getTipo().status(), ex.getMessage(), ex.getTipo().name(), ex.getDados()));
    }

    @ExceptionHandler(ValidacaoException.class)
    public ResponseEntity<ErroResposta> camposInvalidos(ValidacaoException ex) {
        return ResponseEntity.unprocessableEntity().body(ErroResposta.comCampos(422, ex.getMessage(), ex.getCampos()));
    }

    @ExceptionHandler(DuplicidadeException.class)
    public ResponseEntity<ErroResposta> duplicidade(DuplicidadeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErroResposta.comCampos(409, ex.getMessage(), ex.getCampos()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErroResposta> requisicaoInvalida(Exception ex) {
        return resposta(HttpStatus.BAD_REQUEST, "Requisição inválida");
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ErroResposta> rotaInexistente(Exception ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErroResposta.de(404, "Recurso não encontrado"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErroResposta> metodoNaoSuportado(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ErroResposta.de(405, "Método não permitido"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroResposta> tipoNaoSuportado(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(ErroResposta.de(415, "Tipo de conteúdo não suportado"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErroResposta> arquivoGrande(MaxUploadSizeExceededException ex) {
        return resposta(HttpStatus.PAYLOAD_TOO_LARGE, "Arquivo maior que o permitido (5 MB)");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResposta> validacao(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> campos.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest().body(ErroResposta.comCampos(400, "Dados inválidos", campos));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResposta> inesperado(Exception ex) {
        log.error("Erro inesperado", ex);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno no servidor");
    }

    private ResponseEntity<ErroResposta> resposta(HttpStatus status, String mensagem) {
        if (status.is4xxClientError()) log.warn("{} - {}", status.value(), mensagem);
        return ResponseEntity.status(status).body(ErroResposta.de(status.value(), mensagem));
    }
}
