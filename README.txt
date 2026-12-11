DUCARD 1.0.8 — MINECRAFT 1.21.1 / NEOFORGE 21.1.228+ / JAVA 21
Autor: arthouxyz

INSTALAÇÃO
Instale o mesmo JAR em mods/ no cliente e no servidor NeoForge 1.21.1.
Em mundos de um jogador, abra o cadastro com /ducard setup.
Este build é o port do DuCard 1.21.11 para Minecraft 1.21.1.
NEXEL é opcional. DuTTS é a referência de vozes do processo de desenvolvimento;
não é necessário instalar DuTTS, Ducky AI ou Show Your Identity para usar o DuCard.

ÁUDIOS OFFLINE
Esta versão incorpora 24 falas em inglês com Amazon US English (Salli),
provenientes de /home/arthu/Downloads/audios/en_us.
A narração permanece em inglês durante todo o setup, independentemente das
escolhas de idioma falado, legendas ou interface.
Não há geração de voz nem requisições de TTS durante o jogo.
Para atualizar somente falas modificadas: tools/gerar_audios.sh
Para incorporar os arquivos já gerados:
  python3 tools/import_audio.py --source /home/arthu/Downloads/audios
  ./gradlew build
O importador copia OGG sem recomprimir, gera sounds.json e analisa a amplitude.
As legendas recebem tempos aproximados por energia de voz e frases equivalentes.
Esses tempos não são alinhamento forçado palavra por palavra; revise-os se precisar de precisão editorial.

CONTROLES
Segure ESPAÇO fora dos campos de texto para avançar a fala e as legendas em 2×.
Solte para voltar a 1×. A velocidade acompanha o pitch do reprodutor nativo durante o avanço rápido.
Pitch e velocidade de geração das vozes permanecem normais.
Nos campos de texto, a tecla escreve espaços e não acelera a narração.
Não existem botões de pular fala ou repetir, conforme solicitado.
A foto permite rotação, zoom e enquadramento; a imagem final é persistida no servidor.
O renderer de inventário usa a aparência atual do jogador. Modelos de outros mods
só aparecem se forem suportados pelo renderer deles; compatibilidade específica não foi presumida.

IDIOMAS
Narração do Ducky: sempre inglês, voz Salli, pitch e velocidade de geração normais.
A escolha de idioma falado configura o Speak Language do NEXEL e, após as duas
escolhas iniciais, define o idioma da interface do DuCard.
A escolha de legendas configura o Subtitle Language do NEXEL e as legendas do DuCard.
O idioma das legendas é independente do idioma falado e da narração em inglês.
A interface e as legendas possuem textos em pt_br, en_us, es_es, fr_fr e de_de.
Textos sem tradução usam inglês. Os três prompts iniciais continuam em inglês.
NEXEL recebe spokenLanguage e subtitleLanguage reais, com seus callbacks de atualização.
Idiomas que o NEXEL não reconhece são informados como indisponíveis, sem gravar configurações fictícias.

FICHAS E PRIVACIDADE
As perguntas tratam de personagens fictícios, nunca da identidade real do jogador.
Nome, idade e foto são necessários. A nacionalidade é opcional. Se não quiser informar um país, escolha Continuar na etapa de nacionalidade.
O menu contém os 32 PNG de bandeiras do Show Your Identity, com pesquisa e paginação,
mais Heterossexual, Outro e Prefiro não informar. O código do mod de referência não foi importado.
Bandeiras e pronomes aparecem somente nas interfaces; não há alteração de nome acima do jogador,
TAB ou chat. Só os campos autorizados são enviados ao visualizar uma ficha pública.
Rascunhos de edição ficam separados da versão publicada até a confirmação.
Para excluir um dado opcional, apague o campo na edição e confirme a ficha.

CONFIGURAÇÃO DO SERVIDOR
Arquivo criado automaticamente: config/ducard-server.json
onboarding: habilita a entrada automática de novos jogadores.
stagingOffsetY: altura acima do spawn (padrão 80 blocos).
stagingX/Y/Z: coordenadas opcionais do cenário inicial; null usa os padrões.
spawnX/Y/Z: coordenadas opcionais do spawn definitivo; null usa o spawn do mundo.
dimension: dimensão de destino, padrão minecraft:overworld.
Durante o setup: posição fixa, gravidade temporariamente suspensa, dano bloqueado e
interações com blocos/jogadores bloqueadas. Flags originais são restauradas no encerramento.
Após a confirmação, há uma transição e proteção temporária contra dano de queda.
Progresso e fichas: <pasta-do-mundo>/ducard/<UUID>.json, com substituição atômica e fila de gravação.
Faça backup dessa pasta junto com o mundo. Um perfil corrompido causa falha explícita;
o mod não descarta dados silenciosamente.

COMANDOS
/ducard — própria ficha
/ducard edit — editar personagem
/ducard view <player> — somente os dados públicos de jogador conectado
/ducard settings — idiomas e privacidade
/ducard setup — refazer a configuração
/ducard admin reset <player> — limpar e reiniciar a ficha; permissão de comando nível 2
/ducard admin reload — recarregar configuração; permissão nível 2

TELEFONE
O sistema de telefone ainda não existe, conforme informado pelo usuário.
Há uma API server-side, sem simulação de integração:
  com.arthou.ducard.api.DuCardProfiles.nationality(UUID)
  com.arthou.ducard.api.NationalityChangedEvent
A API fornece somente nacionalidade publicada e UUID. Não fornece gênero, sexualidade ou pronomes.

DESENVOLVIMENTO E VERIFICAÇÃO
./gradlew build — compilar, testar e gerar JAR/fontes
./gradlew runPreview — capturar quatro telas reais em build/previews
./gradlew runSmokeServer — verificar boot e encerramento em servidor dedicado
As tarefas integrationServer/integrationClient são verificações locais opt-in;
não são executadas no jogo normal. O cliente de teste usa um personagem fictício.
O código não envia telemetria nem faz requisições de TTS durante o jogo.

ASSETS
Imagens do Ducky: somente boca aberta e fechada do projeto local Ducky AI.
Ícones de gênero: três PNG geométricos substituíveis, pois os arquivos personalizados
mencionados no prompt não foram anexados. Caminho: assets/ducard/textures/gender/.
Países: flag-icons, licença MIT incluída em docs e META-INF.
Bandeiras do Show Your Identity: origem e hashes em asset-provenance.json.
O upstream consultado não contém arquivo de licença; os direitos originais são mantidos.
Antes de distribuir publicamente esses assets, obtenha a permissão/licença correspondente.

ESCOLHAS DE IDENTIDADE
Gênero inclui Não binário. Pronomes e sexualidades permitem seleção múltipla.
Clique novamente para remover uma opção; Preferir não dizer limpa a seleção.
Os pronomes também podem ser escritos manualmente, separando opções com ponto e vírgula.
As fichas existentes continuam válidas, sem migração de arquivo. O limite de 64 caracteres foi mantido.
Use o mesmo build atualizado no cliente e no servidor; em lobby Paper, atualize também DuCard-Lobby.
