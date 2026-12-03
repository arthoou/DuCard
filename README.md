# DuCard

Cadastro e documento de personagem para Minecraft 1.21.1, NeoForge e Java 21.

O cadastro permite definir nome, idade, nacionalidade, foto e informações
opcionais do personagem. O jogador controla os campos da ficha pública;
rascunhos e versões publicadas permanecem separados.

DuOS 1.10.1 pode consultar o próprio documento pelo app ID, com a foto salva,
carteira digital e aba de dados completos. A API `DuCardProfiles.ownDocument`
recebe o jogador autenticado no servidor e retorna uma cópia da própria ficha.

## Instalação e build

Instale o mesmo JAR no cliente e no servidor NeoForge 1.21.1.

```sh
./gradlew build
```

O resultado fica em `build/libs/`. Não é necessário instalar outros mods
para o cadastro funcionar. A integração com NEXEL é opcional.

Consulte `README.txt` para configuração, narração, idiomas e controles,
e `docs/THIRD-PARTY-NOTICES.txt` para os avisos dos recursos incorporados.
