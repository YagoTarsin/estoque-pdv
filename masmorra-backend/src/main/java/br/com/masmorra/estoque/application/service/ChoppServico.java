package br.com.masmorra.estoque.application.service;

import br.com.masmorra.estoque.application.port.out.EstoqueRepositorio;
import br.com.masmorra.estoque.domain.model.Estoque.Barril;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilFechado;
import br.com.masmorra.estoque.domain.model.Estoque.BarrilForm;
import br.com.masmorra.estoque.domain.model.Estoque.Chopp;
import br.com.masmorra.estoque.domain.model.Estoque.ChoppForm;
import br.com.masmorra.estoque.domain.model.Estoque.Dose;
import br.com.masmorra.estoque.domain.model.Estoque.DoseForm;
import br.com.masmorra.estoque.domain.model.Estoque.HistoricoChopp;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.MedicaoForm;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.Estoque.Troca;
import br.com.masmorra.estoque.domain.model.Estoque.TrocaForm;
import br.com.masmorra.estoque.domain.model.Estoque.TrocaRegistrada;
import br.com.masmorra.estoque.domain.model.RegrasChopp;
import br.com.masmorra.estoque.domain.model.RegrasChopp.Fechamento;
import br.com.masmorra.estoque.domain.model.RegrasEstoque;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Chopp com controle real. A marca é um produto CHOPP (estoque em ml, custo médio por ml); cada copo é um produto COMPOSTO
 * com ficha apontando para a marca. O volume entra por barril; as vendas vão para o barril da torneira até alguém
 * registrar a TROCA, e aí o barril é fechado: volume x vendido = desperdício (normal até o % do chopp; o resto, acima
 * do normal), lançado como perda.
 */
@Service
public class ChoppServico {

    private static final Set<String> MOTIVOS = Set.of("SECOU", "PROBLEMA", "RETIRAR");

    private final EstoqueRepositorio repo;

    public ChoppServico(EstoqueRepositorio repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<Chopp> listar(UUID bar) {
        return repo.chopps(bar);
    }

    @Transactional(readOnly = true)
    public Chopp buscar(UUID bar, UUID id) {
        return repo.chopp(bar, id).orElseThrow(() -> new NaoEncontradoException("Chopp não encontrado"));
    }

    // ------------------------------------------------------------------ cadastro
    /** Cadastro completo numa tela: chopp, barril padrão, perda normal, copos e os barris que o bar já tem. */
    @Transactional
    public Chopp criar(UUID bar, ChoppForm f, String usuario) {
        RegrasEstoque.validarChopp(f, true);
        String nome = Validador.limpo(f.nome());
        if (repo.produtoComNome(bar, nome, null)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        categoria(bar, f.categoriaId());
        UUID id = Ids.novo();
        repo.inserirProduto(bar, id, "CHOPP", nome, f.categoriaId(), "ML", BigDecimal.ZERO, custoMl(f.barrilCusto(), f.barrilVolumeMl()),
                BigDecimal.ZERO, minimo(f), "BAR", Validador.limpo(f.fornecedor()), Validador.limpo(f.fotoKey()));
        repo.gravarConfigChopp(bar, id, RegrasChopp.pct(f.perdaPct()), f.barrilVolumeMl(), f.barrilCusto(), f.taraKg());
        if (f.doses() != null) for (DoseForm d : f.doses()) criarDose(bar, id, nome, f.categoriaId(), d);
        if (f.barrisIniciais() != null && f.barrisIniciais() > 0) {
            adicionarBarris(bar, id, new BarrilForm(f.barrisIniciais(), null, null, null), usuario);
        }
        return buscar(bar, id);
    }

    /** Edita tudo do chopp; {@code doses} é a lista completa (copo que não vier é removido). */
    @Transactional
    public Chopp atualizar(UUID bar, UUID id, ChoppForm f) {
        Chopp atual = buscar(bar, id);
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        RegrasEstoque.validarChopp(f, false);
        String nome = Validador.limpo(f.nome());
        if (repo.produtoComNome(bar, nome, id)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        categoria(bar, f.categoriaId());
        // sem chopp em estoque, o custo do ml segue o barril padrão; com estoque, fica o custo médio dos barris lançados
        BigDecimal custoMl = atual.quantidadeMl().signum() > 0 ? atual.custoMl() : custoMl(f.barrilCusto(), f.barrilVolumeMl());
        repo.atualizarProduto(bar, id, nome, f.categoriaId(), "ML", BigDecimal.ZERO, custoMl, minimo(f), "BAR",
                Validador.limpo(f.fornecedor()), Validador.limpo(f.fotoKey()), f.version());
        repo.gravarConfigChopp(bar, id, RegrasChopp.pct(f.perdaPct()), f.barrilVolumeMl(), f.barrilCusto(), f.taraKg());
        if (f.doses() != null) {
            Set<UUID> mantidos = new HashSet<>();
            for (DoseForm d : f.doses()) {
                boolean existe = d.produtoId() != null && atual.doses().stream().anyMatch(x -> x.produtoId().equals(d.produtoId()));
                if (existe) {
                    mantidos.add(d.produtoId());
                    gravarDose(bar, id, nome, f.categoriaId(), d.produtoId(), d);
                } else {
                    criarDose(bar, id, nome, f.categoriaId(), d);
                }
            }
            for (Dose d : atual.doses()) if (!mantidos.contains(d.produtoId())) repo.excluirProduto(bar, d.produtoId());
        }
        return buscar(bar, id);
    }

    @Transactional
    public void excluir(UUID bar, UUID id) {
        Chopp c = buscar(bar, id);
        if (!c.barris().isEmpty()) {
            throw new ConflitoNegocioException("Este chopp ainda tem barril na torneira ou na fila. Troque ou remova os barris antes de excluir.");
        }
        for (Dose d : c.doses()) repo.excluirProduto(bar, d.produtoId());
        repo.excluirProduto(bar, id);
    }

    @Transactional
    public Chopp adicionarDose(UUID bar, UUID choppId, DoseForm d) {
        Chopp c = buscar(bar, choppId);
        validarDose(d);
        criarDose(bar, choppId, c.nome(), c.categoriaId(), d);
        return buscar(bar, choppId);
    }

    @Transactional
    public Chopp atualizarDose(UUID bar, UUID choppId, UUID doseId, DoseForm d) {
        Chopp c = buscar(bar, choppId);
        if (c.doses().stream().noneMatch(x -> x.produtoId().equals(doseId))) throw new NaoEncontradoException("Copo não encontrado");
        validarDose(d);
        gravarDose(bar, choppId, c.nome(), c.categoriaId(), doseId, d);
        return buscar(bar, choppId);
    }

    @Transactional
    public Chopp removerDose(UUID bar, UUID choppId, UUID doseId) {
        Chopp c = buscar(bar, choppId);
        if (c.doses().stream().noneMatch(d -> d.produtoId().equals(doseId))) throw new NaoEncontradoException("Copo não encontrado");
        repo.excluirProduto(bar, doseId);
        return buscar(bar, choppId);
    }

    // ------------------------------------------------------------------ barris
    /**
     * Barris que chegaram (padrão do chopp quando não informado). Se a torneira estiver vazia, o primeiro já vai para ela.
     * O volume soma no estoque com custo médio; o barril padrão do chopp passa a ser o do último lançamento.
     */
    @Transactional
    public Chopp adicionarBarris(UUID bar, UUID choppId, BarrilForm b, String usuario) {
        Chopp c = buscar(bar, choppId);
        Validador v = new Validador();
        RegrasEstoque.validarBarril(b, v);
        v.lancar();
        int qtd = b.quantidade() == null ? 1 : b.quantidade();
        BigDecimal volume = b.volumeMl() != null ? b.volumeMl() : c.barrilVolumeMl();
        BigDecimal custo = b.custo() != null ? b.custo() : c.barrilCusto();
        int numero = b.numero() != null ? b.numero() : repo.proximoNumeroBarril(choppId);
        BigDecimal saldo = c.quantidadeMl();
        BigDecimal custoMedio = c.custoMl();
        for (int i = 0; i < qtd; i++, numero++) {
            if (repo.numeroBarrilEmUso(choppId, numero)) throw new DuplicidadeException("numero", "Já existe um barril ativo com o nº " + numero + ".");
            inserirBarril(bar, choppId, numero, volume, custo, usuario, repo.torneira(choppId).isEmpty() ? "NA_TORNEIRA" : "CHEIO",
                    saldo, custoMedio);
            custoMedio = RegrasEstoque.precoMedio(saldo, custoMedio, volume, custoMl(custo, volume));
            saldo = saldo.add(volume);
        }
        repo.gravarConfigChopp(bar, choppId, c.perdaPct(), volume, custo, c.taraKg());
        return buscar(bar, choppId);
    }

    /** Barril cheio lançado por engano: sai da fila e o volume sai do estoque. */
    @Transactional
    public Chopp removerBarril(UUID bar, UUID barrilId, String usuario) {
        UUID[] dono = new UUID[1];
        Barril b = repo.barrilDoBar(bar, barrilId, dono).orElseThrow(() -> new NaoEncontradoException("Barril não encontrado"));
        if (!"CHEIO".equals(b.situacao()) || b.vendidoMl().signum() > 0) {
            throw new NegocioException("Só dá para remover barril cheio, que ainda não foi para a torneira.");
        }
        repo.apagarBarril(barrilId);
        repo.movimentar(bar, dono[0], "AJUSTE", b.volumeMl().negate(), null, null, "Barril nº " + b.numero() + " removido (lançado por engano)", usuario);
        return buscar(bar, dono[0]);
    }

    // ------------------------------------------------------------------ troca
    /**
     * O que a troca daria (sem gravar): rendimento, desperdício e quanto passa para o próximo barril. {@code semProximo} =
     * vai ficar sem barril na torneira (aí as vendas depois do horário não têm para onde ir e ficam neste).
     */
    @Transactional(readOnly = true)
    public Troca previaTroca(UUID bar, UUID choppId, String motivo, Instant trocadoEm, boolean semProximo) {
        Chopp c = buscar(bar, choppId);
        Barril t = repo.torneira(choppId).orElseThrow(() -> new NegocioException("Não há barril na torneira deste chopp."));
        String m = motivo == null ? "SECOU" : motivo;
        Instant quando = quando(t, trocadoEm);
        BigDecimal movido = movido(choppId, t, quando);
        BigDecimal vendido = t.vendidoMl().subtract(movido);
        Integer proximo = repo.proximoDaFila(choppId).map(Barril::numero).orElse(null);
        if (semProximo) movido = BigDecimal.ZERO;   // sem próximo barril, as vendas ficam neste
        vendido = t.vendidoMl().subtract(movido);
        if ("RETIRAR".equals(m)) return retirada(t, vendido, movido, c.perdaPct(), proximo);
        Fechamento f = RegrasChopp.fechar(t.volumeMl(), vendido, c.perdaPct(), t.custo(),
                repo.precoMlReferencia(choppId).orElse(null), "PROBLEMA".equals(m));
        return troca(t, m, vendido, movido, c.perdaPct(), f, proximo);
    }

    /**
     * Registra a troca do barril da torneira. SECOU/PROBLEMA fecham o barril e lançam o desperdício; RETIRAR manda para a
     * reserva (com a medição do que sobrou, se informada). Troca no passado passa as vendas depois do horário para o
     * próximo barril.
     */
    @Transactional
    public Troca trocar(UUID bar, UUID choppId, TrocaForm f, String usuario) {
        repo.travarChopp(bar, choppId);
        Chopp c = buscar(bar, choppId);
        Barril t = repo.torneira(choppId).orElseThrow(() -> new NegocioException("Não há barril na torneira deste chopp."));
        String motivo = f.motivo() == null ? "SECOU" : f.motivo();
        if (!MOTIVOS.contains(motivo)) throw ValidacaoException.campo("motivo", "Escolha o que aconteceu com o barril.");
        String obs = Validador.limpo(f.observacao());
        if (obs != null && obs.length() > 200) throw ValidacaoException.campo("observacao", "Máximo de 200 caracteres.");
        Instant quando = quando(t, f.trocadoEm());

        // próximo barril: o escolhido, um novo que chegou agora, o primeiro da fila ou nenhum
        Barril prox = null;
        String era = null;
        if (Boolean.TRUE.equals(f.semProximo())) {
            prox = null;
        } else if (f.novoBarril() != null) {
            Validador v = new Validador();
            RegrasEstoque.validarBarril(f.novoBarril(), v);
            v.lancar();
            BigDecimal vol = f.novoBarril().volumeMl() != null ? f.novoBarril().volumeMl() : c.barrilVolumeMl();
            BigDecimal custo = f.novoBarril().custo() != null ? f.novoBarril().custo() : c.barrilCusto();
            int numero = f.novoBarril().numero() != null ? f.novoBarril().numero() : repo.proximoNumeroBarril(choppId);
            if (repo.numeroBarrilEmUso(choppId, numero)) throw new DuplicidadeException("numero", "Já existe um barril ativo com o nº " + numero + ".");
            UUID novoId = inserirBarril(bar, choppId, numero, vol, custo, usuario, "CHEIO", c.quantidadeMl(), c.custoMl());
            repo.gravarConfigChopp(bar, choppId, c.perdaPct(), vol, custo, c.taraKg());
            prox = repo.barrilAtivo(choppId, novoId).orElseThrow();
            era = "NOVO";
        } else if (f.proximoId() != null) {
            prox = repo.barrilAtivo(choppId, f.proximoId())
                    .filter(b -> "CHEIO".equals(b.situacao()) || "RESERVA".equals(b.situacao()))
                    .orElseThrow(() -> ValidacaoException.campo("proximoId", "Escolha um barril da fila."));
            era = prox.situacao();
        } else {
            prox = repo.proximoDaFila(choppId).orElse(null);
            era = prox == null ? null : prox.situacao();
        }

        BigDecimal movido = prox == null ? BigDecimal.ZERO : movido(choppId, t, quando);
        BigDecimal vendido = t.vendidoMl().subtract(movido);
        BigDecimal proxVendido = prox == null ? null : prox.vendidoMl();
        UUID proxId = prox == null ? null : prox.id();
        if (movido.signum() > 0) repo.somarVendido(t.id(), movido.negate());

        Troca resultado;
        if ("RETIRAR".equals(motivo)) {
            BigDecimal restante = restanteInformado(c, t, f.restanteMl(), f.pesoKg());
            if (restante != null) repo.inserirMedicao(bar, Ids.novo(), t.id(), restante, vendido, f.pesoKg(), usuario);
            repo.retirarBarril(t.id(), quando, usuario, proxId, era, proxVendido, movido);
            resultado = retirada(t, vendido, movido, c.perdaPct(), prox == null ? null : prox.numero());
            if (restante != null) {
                BigDecimal[] parcial = RegrasChopp.parcial(t.volumeMl(), restante, vendido);
                resultado = new Troca(t.id(), t.numero(), "RETIRAR", t.volumeMl(), vendido, movido, parcial[2], parcial[1], null, null,
                        null, null, c.perdaPct(), "RETIRADO", resultado.proximoNumero());
            }
        } else {
            boolean problema = "PROBLEMA".equals(motivo);
            Fechamento fe = RegrasChopp.fechar(t.volumeMl(), vendido, c.perdaPct(), t.custo(), repo.precoMlReferencia(choppId).orElse(null), problema);
            lancarDesperdicio(bar, choppId, t, fe, problema ? obs : null, usuario);
            repo.fecharBarril(t.id(), motivo, obs, quando, c.perdaPct(), fe.desperdicioMl(), fe.perdaNormalMl(), fe.perdaExcessoMl(),
                    fe.custoDesperdicio(), usuario, proxId, era, proxVendido, movido);
            resultado = troca(t, motivo, vendido, movido, c.perdaPct(), fe, prox == null ? null : prox.numero());
        }
        if (prox != null) {
            repo.colocarNaTorneira(prox.id(), quando);
            if (movido.signum() > 0) repo.somarVendido(prox.id(), movido);
        }
        return resultado;
    }

    /**
     * Desfaz a última troca do chopp (feita há menos de 2 dias, com o barril que entrou ainda na torneira): o barril antigo
     * volta para a torneira com as vendas que tinham ido para o novo, as perdas lançadas saem e o novo volta para a fila.
     */
    @Transactional
    public Chopp desfazerTroca(UUID bar, UUID choppId, String usuario) {
        repo.travarChopp(bar, choppId);
        buscar(bar, choppId);
        TrocaRegistrada u = repo.ultimaTroca(choppId)
                .filter(x -> x.trocadoEm() != null && x.trocadoEm().isAfter(Instant.now().minus(Duration.ofDays(2))))
                .orElseThrow(() -> new NegocioException("Não há troca recente para desfazer."));
        Barril t = repo.torneira(choppId).orElse(null);
        boolean confere = u.proximoId() == null ? t == null : t != null && t.id().equals(u.proximoId());
        if (!confere) throw new NegocioException("O barril que entrou nessa troca já não está na torneira; não dá para desfazer.");

        if (t != null) {
            BigDecimal antes = u.proximoVendidoMl() == null ? BigDecimal.ZERO : u.proximoVendidoMl();
            BigDecimal devolver = t.vendidoMl().subtract(antes).max(BigDecimal.ZERO);
            repo.somarVendido(t.id(), devolver.negate());
            repo.somarVendido(u.barrilId(), devolver);
            repo.voltarParaFila(t.id(), "RESERVA".equals(u.proximoEra()) ? "RESERVA" : "CHEIO");
        }
        String obs = "Troca do barril nº " + u.numero() + " desfeita";
        if ("ESGOTADO".equals(u.situacao())) {
            for (BigDecimal q : repo.perdasDoBarril(u.barrilId())) {
                repo.movimentar(bar, choppId, "AJUSTE", q, null, u.barrilId(), obs, usuario);
            }
            repo.apagarPerdasDoBarril(u.barrilId());
            if (u.desperdicioMl() != null && u.desperdicioMl().signum() < 0) {
                repo.movimentar(bar, choppId, "AJUSTE", u.desperdicioMl(), null, u.barrilId(), obs, usuario);
            }
            repo.reabrirBarril(u.barrilId());
        } else {
            repo.colocarNaTorneira(u.barrilId(), null);
        }
        return buscar(bar, choppId);
    }

    // ------------------------------------------------------------------ medição, casco e histórico
    /** Quanto resta no barril (em ml, ou pesando: precisa da tara do chopp). */
    @Transactional
    public Chopp medir(UUID bar, UUID barrilId, MedicaoForm f, String usuario) {
        UUID[] dono = new UUID[1];
        Barril b = repo.barrilDoBar(bar, barrilId, dono).orElseThrow(() -> new NaoEncontradoException("Barril não encontrado"));
        if ("CHEIO".equals(b.situacao())) throw new NegocioException("Este barril ainda está fechado na fila.");
        Chopp c = buscar(bar, dono[0]);
        BigDecimal restante = restanteInformado(c, b, f.restanteMl(), f.pesoKg());
        if (restante == null) throw ValidacaoException.campo("restanteMl", "Informe quantos litros restam ou o peso do barril.");
        repo.inserirMedicao(bar, Ids.novo(), barrilId, restante, b.vendidoMl(), f.pesoKg(), usuario);
        return buscar(bar, dono[0]);
    }

    @Transactional
    public void casco(UUID bar, UUID barrilId, boolean devolvido) {
        repo.marcarCasco(bar, barrilId, devolvido);
    }

    @Transactional(readOnly = true)
    public HistoricoChopp historico(UUID bar, Instant de, Instant ate, UUID choppId) {
        if (de == null || ate == null || !de.isBefore(ate)) throw ValidacaoException.campo("de", "Período inválido.");
        List<BarrilFechado> barris = repo.historicoChopp(bar, de, ate, choppId);
        BigDecimal comprado = BigDecimal.ZERO, vendido = BigDecimal.ZERO, desperdicio = BigDecimal.ZERO, normal = BigDecimal.ZERO;
        BigDecimal excesso = BigDecimal.ZERO, custo = BigDecimal.ZERO, receita = BigDecimal.ZERO;
        for (BarrilFechado b : barris) {
            comprado = comprado.add(b.volumeMl());
            vendido = vendido.add(b.vendidoMl().min(b.volumeMl()));
            if (b.desperdicioMl() != null) desperdicio = desperdicio.add(b.desperdicioMl().max(BigDecimal.ZERO));
            if (b.perdaNormalMl() != null) normal = normal.add(b.perdaNormalMl());
            if (b.perdaExcessoMl() != null) excesso = excesso.add(b.perdaExcessoMl());
            if (b.custoDesperdicio() != null) custo = custo.add(b.custoDesperdicio());
            if (b.receitaPerdida() != null) receita = receita.add(b.receitaPerdida());
        }
        return new HistoricoChopp(barris, barris.size(), comprado, vendido, desperdicio, normal, excesso, custo, receita,
                RegrasChopp.rendimento(vendido, comprado), repo.cascosPendentes(bar));
    }

    // ------------------------------------------------------------------ apoio
    private void lancarDesperdicio(UUID bar, UUID choppId, Barril t, Fechamento fe, String problema, String usuario) {
        String barril = "Barril nº " + t.numero();
        if (fe.perdaNormalMl().signum() > 0) {
            TipoPerda tipo = tipoSistema(bar, "SOBRA_BARRIL", "Espuma e limpeza do chopp");
            UUID id = Ids.novo();
            repo.inserirPerda(bar, id, tipo.id(), choppId, barril + ": espuma e limpeza (normal)", fe.perdaNormalMl(), "ML",
                    fe.custoNormal(), BigDecimal.ZERO, "BARRIL", t.id(), usuario);
            repo.movimentar(bar, choppId, "PERDA", fe.perdaNormalMl().negate(), null, id, barril + ": perda normal", usuario);
        }
        if (fe.perdaExcessoMl().signum() > 0) {
            TipoPerda tipo = tipoSistema(bar, "CHOPP_EXCESSO", "Desperdício de chopp");
            UUID id = Ids.novo();
            String desc = problema != null ? barril + ": problema - " + problema : barril + ": desperdício acima do normal";
            if (desc.length() > 200) desc = desc.substring(0, 200);
            repo.inserirPerda(bar, id, tipo.id(), choppId, desc, fe.perdaExcessoMl(), "ML", fe.custoExcesso(), fe.receitaPerdida(),
                    "BARRIL", t.id(), usuario);
            repo.movimentar(bar, choppId, "PERDA", fe.perdaExcessoMl().negate(), null, id, barril + ": desperdício acima do normal", usuario);
        }
        // saiu mais copo do que cabia: o saldo baixou além do barril, devolve a diferença
        if (fe.excedenteMl().signum() > 0) {
            repo.movimentar(bar, choppId, "AJUSTE", fe.excedenteMl(), null, t.id(), barril + ": vendido além do volume", usuario);
        }
    }

    private TipoPerda tipoSistema(UUID bar, String codigo, String nome) {
        return repo.tipoPerdaDoSistema(bar, codigo).orElseGet(() -> {
            UUID id = Ids.novo();
            String livre = repo.tipoPerdaComNome(bar, nome) ? nome + " (sistema)" : nome;
            repo.inserirTipoPerda(bar, id, livre, codigo, false);
            return new TipoPerda(id, livre, codigo, false);
        });
    }

    private UUID inserirBarril(UUID bar, UUID choppId, int numero, BigDecimal volume, BigDecimal custo, String usuario, String situacao,
                               BigDecimal saldo, BigDecimal custoMedio) {
        UUID id = Ids.novo();
        repo.inserirBarril(bar, id, choppId, numero, volume, custo, situacao);
        BigDecimal novoCusto = RegrasEstoque.precoMedio(saldo, custoMedio, volume, custoMl(custo, volume));
        repo.movimentar(bar, choppId, "BARRIL", volume, novoCusto, id, "Barril nº " + numero, usuario);
        return id;
    }

    private static Instant quando(Barril t, Instant informado) {
        Instant agora = Instant.now();
        if (informado == null) return agora;
        if (informado.isAfter(agora.plus(Duration.ofMinutes(5)))) throw ValidacaoException.campo("trocadoEm", "O horário da troca não pode ser no futuro.");
        if (t.abertoEm() != null && informado.isBefore(t.abertoEm())) {
            throw ValidacaoException.campo("trocadoEm", "Esse horário é de antes de o barril ir para a torneira.");
        }
        return informado.isAfter(agora) ? agora : informado;
    }

    /** Vendas registradas depois do horário da troca (só se ele for mais de 1 minuto atrás), no máximo o vendido do barril. */
    private BigDecimal movido(UUID choppId, Barril t, Instant quando) {
        if (!quando.isBefore(Instant.now().minus(Duration.ofMinutes(1)))) return BigDecimal.ZERO;
        BigDecimal consumo = repo.consumoDepois(choppId, quando);
        return RegrasChopp.ml(consumo.max(BigDecimal.ZERO).min(t.vendidoMl()));
    }

    private BigDecimal restanteInformado(Chopp c, Barril b, BigDecimal restanteMl, BigDecimal pesoKg) {
        BigDecimal restante = null;
        if (pesoKg != null) {
            if (pesoKg.signum() <= 0) throw ValidacaoException.campo("pesoKg", "Informe o peso do barril.");
            if (c.taraKg() == null) throw ValidacaoException.campo("pesoKg", "Cadastre o peso do barril vazio no chopp para medir pesando.");
            restante = RegrasChopp.restanteDoPeso(pesoKg, c.taraKg());
        } else if (restanteMl != null) {
            if (restanteMl.signum() < 0) throw ValidacaoException.campo("restanteMl", "Não pode ser negativo.");
            restante = RegrasChopp.ml(restanteMl);
        }
        if (restante != null && restante.compareTo(b.volumeMl()) > 0) {
            throw ValidacaoException.campo(pesoKg != null ? "pesoKg" : "restanteMl", "Dá mais do que cabe no barril (" + litros(b.volumeMl()) + " L).");
        }
        return restante;
    }

    private static Troca troca(Barril t, String motivo, BigDecimal vendido, BigDecimal movido, BigDecimal pct, Fechamento f, Integer proximo) {
        return new Troca(t.id(), t.numero(), motivo, t.volumeMl(), vendido, movido, f.rendimento(), f.desperdicioMl(), f.perdaNormalMl(),
                f.perdaExcessoMl(), f.custoDesperdicio(), f.receitaPerdida(), pct, f.avaliacao(), proximo);
    }

    private static Troca retirada(Barril t, BigDecimal vendido, BigDecimal movido, BigDecimal pct, Integer proximo) {
        return new Troca(t.id(), t.numero(), "RETIRAR", t.volumeMl(), vendido, movido, null, null, null, null, null, null, pct,
                "RETIRADO", proximo);
    }

    private void criarDose(UUID bar, UUID choppId, String marca, UUID categoriaChopp, DoseForm d) {
        validarDose(d);
        String nome = Validador.limpo(d.nome()) != null ? Validador.limpo(d.nome()) : RegrasEstoque.nomeDose(marca, d.ml());
        if (nome.length() > 80) throw ValidacaoException.campo("doses", "Nome do copo com mais de 80 caracteres.");
        if (repo.produtoComNome(bar, nome, null)) throw new DuplicidadeException("doses", "Já existe um produto chamado " + nome + ".");
        UUID categoriaId = d.categoriaId() != null ? d.categoriaId() : categoriaChopp;
        categoria(bar, categoriaId);
        UUID doseId = Ids.novo();
        repo.inserirProduto(bar, doseId, "COMPOSTO", nome, categoriaId, "UN", d.precoVenda(), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, "BAR", null, null);
        repo.gravarFicha(doseId, List.of(new ItemFichaForm(choppId, d.ml())));
    }

    /** Atualiza o copo; nome vazio = gerado, e o nome gerado acompanha a troca de nome do chopp ou do tamanho. */
    private void gravarDose(UUID bar, UUID choppId, String marca, UUID categoriaChopp, UUID doseId, DoseForm d) {
        validarDose(d);
        String nome = Validador.limpo(d.nome()) != null ? Validador.limpo(d.nome()) : RegrasEstoque.nomeDose(marca, d.ml());
        if (nome.length() > 80) throw ValidacaoException.campo("doses", "Nome do copo com mais de 80 caracteres.");
        if (repo.produtoComNome(bar, nome, doseId)) throw new DuplicidadeException("doses", "Já existe um produto chamado " + nome + ".");
        UUID categoria = d.categoriaId() != null ? d.categoriaId() : categoriaChopp;
        categoria(bar, categoria);
        repo.atualizarDose(bar, doseId, nome, categoria, d.precoVenda());
        repo.gravarFicha(doseId, List.of(new ItemFichaForm(choppId, d.ml())));
    }

    private static void validarDose(DoseForm d) {
        if (d.ml() == null || d.ml().signum() <= 0 || d.precoVenda() == null || d.precoVenda().signum() < 0)
            throw ValidacaoException.campo("doses", "Cada copo precisa do tamanho em ml e do preço.");
    }

    private void categoria(UUID bar, UUID categoriaId) {
        if (categoriaId != null && repo.categoria(bar, categoriaId).isEmpty()) throw ValidacaoException.campo("categoriaId", "Categoria não encontrada.");
    }

    private static BigDecimal custoMl(BigDecimal custoBarril, BigDecimal volumeMl) {
        return custoBarril.divide(volumeMl, 6, RoundingMode.HALF_UP);
    }

    private static BigDecimal minimo(ChoppForm f) {
        return f.estoqueMinimo() == null ? BigDecimal.ZERO : f.estoqueMinimo();
    }

    private static String litros(BigDecimal ml) {
        return ml.divide(BigDecimal.valueOf(1000), 1, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}
