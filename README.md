# NXT_HOME 1.1.0 — código-fonte em implementação

Plugin de proteção de terrenos para Paper 1.21.11 / Java 21.

## Implementado nesta revisão
- Menus funcionais `/homeclaim`, `/claimadmin` e painel de configuração do terreno.
- Seleção de área por `/nxtclaim pos1` e `/nxtclaim pos2`, criação por `/nxtclaim criar`.
- Claims retangulares no plano X/Z, persistidas em `plugins/NXT_HOME/claims.yml`.
- Bloqueio de sobreposição, validação de mundo, limite de área por jogador e limite de quantidade de terrenos.
- Permissões de construção, PvP, Ender Pearl e voo por terreno.
- Membros com `/nxtclaim addmember <jogador>` e `/nxtclaim delmember <jogador>`.
- Proteção contra quebra/colocação, interação, baldes, explosões, pistões, fogo e alteração de blocos por entidades.
- Limites por grupo via LuckPerms (grupo primário) e nós `nxthome.limit.<grupo>`.
- Compra opcional de blocos via Vault, somente quando `claims.purchase-price` for configurado acima de zero; compras ficam em `purchases.yml`.
- Borda de partículas roxas, dimensões no actionbar e holograma TextDisplay persistente gerenciado pelo plugin.
- Salvamento automático e ao desligar.
- Painel administrativo para ajustar limites `default` e `vip` em passos de 300 blocos.

## Comandos
- `/homeclaim` — menu do jogador.
- `/nxtclaim pos1` e `/nxtclaim pos2` — marca os cantos da seleção.
- `/nxtclaim criar` — cria o terreno selecionado.
- `/nxtclaim info` — abre as configurações do terreno atual.
- `/nxtclaim remover` — remove o terreno atual (dono ou admin).
- `/nxtclaim addmember <jogador>` / `/nxtclaim delmember <jogador>` — gerencia membros (jogador precisa estar online para adicionar).
- `/claimadmin` — painel administrativo.
- `/claimadmin reload` — recarrega o config.yml.

## Dependências
- Paper 1.21.11
- Java 21
- Vault + provedor de economia (opcional até configurar preço)
- LuckPerms (opcional; sem ele usa os limites padrão/configurados)

## Compilar
`mvn clean verify`

O JAR será `target/NXT_HOME.jar`. O workflow `.github/workflows/build.yml` também compila com Java 21.

## Configuração importante
- `limits.groups.default.blocks` e `limits.groups.vip.blocks`: limites-base.
- `claims.blocks-per-purchase`: pacote de blocos (300 por padrão, respeitando a regra de multiplicador x3 já definida).
- `claims.purchase-price`: permanece `0.0` até o proprietário definir o preço final. Compras ficam bloqueadas nesse estado.
- `settings.claim-worlds`: vazio permite todos os mundos; preenchido limita os mundos permitidos.

## Migração ClaimPlus — bloqueio de segurança
O ZIP recebido nesta conversa é apenas a estrutura inicial do NXT_HOME. Ele **não contém a pasta de dados real do ClaimPlus nem registros de claims**. Portanto, esta revisão não importa nem altera dados do ClaimPlus. A migração deve ser feita somente após receber o diretório/arquivo de dados real, identificar seu esquema, criar backup verificável e validar proprietários, coordenadas, mundos, membros e permissões. Não desinstale/desative o ClaimPlus antes dessa validação.

## Validação desta entrega
A estrutura e os fontes foram revisados estaticamente. Não foi possível executar `mvn clean verify` neste ambiente: Maven não está instalado e o ambiente não conseguiu acessar os repositórios para baixar dependências. Portanto, este ZIP é código-fonte para compilação no GitHub Actions ou em uma máquina com Maven; não é um JAR compilado nem uma confirmação de teste dentro de servidor.
