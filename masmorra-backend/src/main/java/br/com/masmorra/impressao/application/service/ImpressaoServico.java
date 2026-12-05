package br.com.masmorra.impressao.application.service;

import br.com.masmorra.impressao.application.port.out.ImpressaoRepositorio;
import br.com.masmorra.impressao.domain.model.Cupom;
import br.com.masmorra.impressao.domain.model.Impressao.ConfigImpressora;
import br.com.masmorra.impressao.domain.model.Impressao.Terminal;
import br.com.masmorra.impressao.domain.model.Impressao.TerminalForm;
import br.com.masmorra.impressao.domain.model.Impressao.TokenGerado;
import br.com.masmorra.impressao.domain.model.Impressao.Trabalho;
import br.com.masmorra.shared.domain.AcessoNegadoException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import br.com.masmorra.shared.domain.impressao.FilaImpressao;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fila de impressão térmica. Mesmas regras do app desktop, agora por terminal (cada PC escolhe as impressoras em
 * Configurações → Configurar impressora):
 * <ul>
 *   <li>Comanda geral: sai na impressora principal do terminal que vendeu; se ele não imprime (ex.: celular do garçom),
 *       em qualquer terminal com a principal habilitada.</li>
 *   <li>Itens de cozinha (centro de custo COZINHA) saem também numa segunda comanda, na impressora da cozinha. Se a da
 *       cozinha estiver desligada nesse terminal, essa comanda sai na principal dele.</li>
 *   <li>Comprovante: no terminal que fechou a venda, se a principal estiver habilitada.</li>
 * </ul>
 * O nome da impressora é resolvido quando o agente pega o trabalho (ver o repositório).
 * Cada agente pega só os trabalhos que são dele, um de cada vez (SKIP LOCKED: dois agentes não imprimem o mesmo).
 */
@Service
public class ImpressaoServico implements FilaImpressao {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final ImpressaoRepositorio repo;
    private final UsuarioAutenticado usuario;

    public ImpressaoServico(ImpressaoRepositorio repo, UsuarioAutenticado usuario) {
        this.repo = repo;
        this.usuario = usuario;
    }

    // ------------------------------------------------------------------ FilaImpressao (vendas e contas)
    @Override
    public void comandaProducao(UUID barId, String referencia, String operador, List<LinhaProducao> linhas) {
        if (linhas == null || linhas.isEmpty()) return;
        ZoneId fuso = ZoneId.of(repo.fuso(barId));
        Instant agora = Instant.now();
        List<Cupom.Linha> todas = linhas.stream().map(l -> new Cupom.Linha(l.quantidade(), l.nome(), null)).toList();
        Terminal origem = origem(barId).orElse(null);
        UUID alvo = origem != null && origem.imprimePrincipal() ? origem.id() : null;
        repo.enfileirar(barId, Ids.novo(), "COMANDA", "PRINCIPAL", alvo, Cupom.comanda(referencia, operador, agora, fuso, todas, null), null);
        List<Cupom.Linha> cozinha = linhas.stream().filter(l -> "COZINHA".equals(l.centroCusto()))
                .map(l -> new Cupom.Linha(l.quantidade(), l.nome(), null)).toList();
        if (!cozinha.isEmpty()) {
            UUID alvoCozinha = origem != null && (origem.imprimeCozinha() || origem.imprimePrincipal()) ? origem.id()
                    : repo.primeiroTerminalQue(barId, "imprime_cozinha").orElse(null);
            repo.enfileirar(barId, Ids.novo(), "COMANDA_COZINHA", "COZINHA", alvoCozinha,
                    Cupom.comanda(referencia, operador, agora, fuso, cozinha, "COZINHA"), null);
        }
    }

    @Override
    public void comprovante(UUID barId, UUID vendaId) {
        Terminal origem = origem(barId).orElse(null);
        if (origem == null || !origem.imprimePrincipal() || !origem.imprimeComprovante()) return;
        repo.vendaCupom(barId, vendaId).ifPresent(v -> repo.enfileirar(barId, Ids.novo(), "COMPROVANTE", "PRINCIPAL", origem.id(),
                Cupom.comprovante(repo.nomeBar(barId), v.numero(), v.quando(), ZoneId.of(repo.fuso(barId)), v.operador(), v.itens(),
                        v.desconto(), v.total(), v.formas(), v.troco()), vendaId));
    }

    private Optional<Terminal> origem(UUID barId) {
        return usuario.terminal().flatMap(c -> repo.terminalPorCodigo(barId, c));
    }

    // ------------------------------------------------------------------ terminais (Configurações)
    @Transactional(readOnly = true)
    public List<Terminal> terminais(UUID bar) {
        return repo.terminais(bar);
    }

    @Transactional
    public Terminal criar(UUID bar, TerminalForm f) {
        Dados d = validar(bar, f, null);
        UUID id = Ids.novo();
        repo.inserirTerminal(bar, id, d.codigo, d.nome, b(f.imprimePrincipal()), b(f.imprimeCozinha()), b(f.imprimeComprovante()), b(f.imprimeFicha()));
        return buscar(bar, id);
    }

    @Transactional
    public Terminal atualizar(UUID bar, UUID id, TerminalForm f) {
        buscar(bar, id);
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        Dados d = validar(bar, f, id);
        repo.atualizarTerminal(bar, id, d.codigo, d.nome, b(f.imprimePrincipal()), b(f.imprimeCozinha()), b(f.imprimeComprovante()),
                b(f.imprimeFicha()), f.version());
        return buscar(bar, id);
    }

    /** Terminal deste computador pelo código ("01", "02"...); vazio se ainda não foi cadastrado. */
    @Transactional(readOnly = true)
    public Optional<Terminal> porCodigo(UUID bar, String codigo) {
        return repo.terminalPorCodigo(bar, Validador.limpo(codigo));
    }

    /**
     * Configurar impressora deste computador: impressora principal e da cozinha, cada uma com "Impressão habilitada".
     * Se o terminal ainda não existe, é criado ("Terminal 02").
     */
    @Transactional
    public Terminal configurarImpressoras(UUID bar, String codigo, ConfigImpressora f) {
        String cod = Validador.limpo(codigo);
        new Validador().texto("codigo", cod, 10, "Terminal inválido.")
                .texto("impressoraPrincipal", f.impressoraPrincipal(), 200, null)
                .texto("impressoraCozinha", f.impressoraCozinha(), 200, null).lancar();
        Terminal t = repo.terminalPorCodigo(bar, cod).orElseGet(() -> {
            UUID id = Ids.novo();
            repo.inserirTerminal(bar, id, cod, "Terminal " + cod, true, false, true, false);
            return buscar(bar, id);
        });
        repo.configurarImpressoras(bar, t.id(), b(f.imprimePrincipal()), Validador.limpo(f.impressoraPrincipal()),
                b(f.imprimeCozinha()), Validador.limpo(f.impressoraCozinha()));
        return buscar(bar, t.id());
    }

    @Transactional
    public void excluir(UUID bar, UUID id) {
        buscar(bar, id);
        repo.excluirTerminal(bar, id);
    }

    /** Novo token do agente deste terminal (o anterior deixa de valer). Só é mostrado agora. */
    @Transactional
    public TokenGerado gerarToken(UUID bar, UUID id) {
        buscar(bar, id);
        byte[] bytes = new byte[24];
        ALEATORIO.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repo.gravarToken(id, hash(token));
        return new TokenGerado(token);
    }

    @Transactional
    public void teste(UUID bar, UUID id) {
        Terminal t = buscar(bar, id);
        repo.enfileirar(bar, Ids.novo(), "TESTE", "PRINCIPAL", t.id(), Cupom.teste(t.codigo()), null);
    }

    // ------------------------------------------------------------------ agente local
    @Transactional
    public List<Trabalho> pendentes(String token, int limite) {
        UUID[] t = autenticar(token);
        repo.marcarVisto(t[1]);
        return repo.pegarPendentes(t[0], t[1], Math.min(Math.max(limite, 1), 20));
    }

    /** O agente avisa quais impressoras existem no Windows deste PC (para a lista de Configurar impressora). */
    @Transactional
    public void registrarImpressoras(String token, List<String> impressoras) {
        UUID[] t = autenticar(token);
        String texto = impressoras == null ? "" : String.join("\n", impressoras.stream()
                .filter(n -> n != null && !n.isBlank()).map(String::trim).distinct().limit(50).toList());
        repo.marcarVisto(t[1]);
        repo.gravarImpressorasDisponiveis(t[1], texto.length() > 8000 ? texto.substring(0, 8000) : texto);
    }

    @Transactional
    public void concluir(String token, UUID trabalhoId, boolean ok, String erro) {
        UUID[] t = autenticar(token);
        repo.concluir(t[1], trabalhoId, ok, erro == null ? null : erro.length() > 300 ? erro.substring(0, 300) : erro);
    }

    private UUID[] autenticar(String token) {
        if (token == null || token.isBlank()) throw new AcessoNegadoException("Token do terminal ausente");
        return repo.terminalPorToken(hash(token.trim())).orElseThrow(() -> new AcessoNegadoException("Token do terminal inválido"));
    }

    // ------------------------------------------------------------------ apoio
    private record Dados(String codigo, String nome) {
    }

    private Dados validar(UUID bar, TerminalForm f, UUID ignorar) {
        new Validador().texto("codigo", f.codigo(), 10, "Informe o número do terminal.").texto("nome", f.nome(), 60, "Informe o nome.").lancar();
        String codigo = Validador.limpo(f.codigo());
        if (repo.codigoEmUso(bar, codigo, ignorar)) throw new DuplicidadeException("codigo", "Já existe um terminal com este número.");
        return new Dados(codigo, Validador.limpo(f.nome()));
    }

    private Terminal buscar(UUID bar, UUID id) {
        return repo.terminal(bar, id).orElseThrow(() -> new NaoEncontradoException("Terminal não encontrado"));
    }

    private static boolean b(Boolean v) {
        return Boolean.TRUE.equals(v);
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
