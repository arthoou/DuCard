# DuCard

Cadastro e documento de personagem para Minecraft 1.21.1, NeoForge e Java 21.

O cadastro permite definir nome, idade, nacionalidade, foto e informações
opcionais do personagem. Pronomes e sexualidades aceitam várias escolhas;
os pronomes também podem ser escritos manualmente. O gênero inclui Não binário. O jogador controla os campos da ficha pública;
rascunhos e versões publicadas permanecem separados.

DuOS 1.10.1 pode consultar o próprio documento pelo app ID, com a foto salva,
carteira digital e aba de dados completos. A API `DuCardProfiles.ownDocument`
recebe o jogador autenticado no servidor e retorna uma cópia da própria ficha.

## Instalação e build

Instale o mesmo JAR no cliente e no servidor NeoForge 1.21.1.

```sh
./gradlew :build
```

O resultado fica em `build/libs/`. Não é necessário instalar outros mods
para o cadastro funcionar. A integração com NEXEL é opcional.

Consulte `README.txt` para configuração, narração, idiomas e controles,
e `docs/THIRD-PARTY-NOTICES.txt` para os avisos dos recursos incorporados.

## DuSMP lobby setup for Minecraft 1.21.1

The DuCard mod and Paper companion both target Minecraft 1.21.1 exclusively.
With Arthou's Skin Manager installed, **Change skin** on the photo step opens
the wardrobe. Apply the skin, return to DuCard, then choose **Take photo**.

Build both artifacts with `gradlew.bat :check :lobby:build`. Use the NeoForge
JAR from `build/libs` in the client pack and on Islands and Adventure. Install
the JAR from `lobby/build/libs` on the Paper lobby with AuthMe. The Paper build
uses the DuSMP workspace's AuthMe JAR by default. Use `-PauthMeJar=<absolute path>`
when building from a standalone checkout.

Point these private properties files at the DuSMP Network Service, using the
token for each process's existing role:

| Process | Properties file | Service role |
|---|---|---|
| Paper lobby | `plugins/DuCard-Lobby/service.properties` | `lobby` |
| Islands and Adventure | `config/ducard-service.properties` | `islands` or `adventure` |
| Velocity | `plugins/dusmp-routing/ducard-service.properties` | `proxy` |

Each properties file needs `service-url` and `service-token`. On Islands and
Adventure set `"profileReader": true` in `config/ducard-server.json` before
starting the backend. This mode loads completed cards for DuOS and skips the
standalone onboarding lifecycle. The Velocity settings file enables the gate
on its next start. Keep Velocity's initial destination set to the lobby.

Use the fresh shared profile store for production. The old test-world files
are outside this setup. Stage all four components and check the client pack
through Velocity before installing the gate on production.

Para compilar o componente de lobby Paper, informe o JAR do AuthMe instalado:

```sh
./gradlew :lobby:build -PauthMeJar=/caminho/para/AuthMe.jar
```
