-- Configurações > Modificar logotipo: imagem do bar (chave do armazenamento de arquivos).
alter table estabelecimento.bar add column logo_key varchar(200);

-- Configurações > Configurar impressora (por computador/terminal), como no app desktop:
--   imprime_principal / imprime_cozinha  = "Impressão habilitada" de cada bloco
--   impressora_principal / _cozinha      = nome da impressora do Windows escolhida
--   impressoras_disponiveis              = as que o agente encontrou neste PC (uma por linha)
-- Se a cozinha estiver desligada (ou sem impressora), a comanda da cozinha sai na principal.
alter table impressao.terminal
    add column impressora_principal    varchar(200),
    add column impressora_cozinha      varchar(200),
    add column impressoras_disponiveis text,
    add column impressoras_vistas_em   timestamptz;

-- Trabalho guarda o nome da impressora resolvido no momento em que o agente pega o trabalho.
alter table impressao.trabalho add column impressora varchar(200);
