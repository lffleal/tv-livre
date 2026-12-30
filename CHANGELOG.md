# Changelog

## 1.0.46

- **Recuperar favoritos ao voltar a pôr a conta** — quando apagas uma conta, a app guarda os favoritos desse fornecedor. Se voltares a adicionar uma conta do mesmo fornecedor (o mesmo servidor), quando os canais carregarem pergunta: «Tinhas N favoritos. Queres recuperá-los?». Fica guardado só neste aparelho (desinstalar a app apaga).
- **Escolher se os favoritos vão junto** — ao enviar ou receber a conta com outro aparelho (código QR + 6 números), há a opção «Enviar também os favoritos» / «Receber também os favoritos», ligada por defeito. Desliga-a para configurar a TV de outra pessoa.

## 1.0.45

- **Cadeado mais discreto** — mais pequeno, mais transparente (vê-se a imagem por trás) e em baixo no ecrã, em vez de no meio.

## 1.0.44

- **Ecrã do telemóvel aceso enquanto dá um canal — com mais garantias** — o próprio vídeo passa também a pedir ao telemóvel para não apagar o ecrã, e a app volta a confirmar esse pedido de 20 em 20 segundos. Corrigida ainda uma falha ao pôr em pausa e tirar da pausa, que trocava a ordem de ligar e desligar o «manter aceso».

## 1.0.43

- **O canal continua a dar numa janela pequena quando abres outra app** (só no telemóvel) — ao carregar em Início, abrir as apps recentes ou outra app enquanto um canal está a dar, o canal fica numa janela pequena por cima. Toca na janela para a voltar a abrir em ecrã inteiro, ou fecha-a no X para parar (a ligação da conta fica livre). Em pausa, ou se o canal falhou, a app fecha-se como antes.

## 1.0.42

- **Desbloquear o ecrã a deslizar** — um toque no cadeado já não desbloqueia: é preciso arrastá-lo até ao fim da barra, para a direita. Assim um toque sem querer não tira o bloqueio.

## 1.0.41

- **O ecrã já não escurece nem se desliga enquanto vês um canal** — ao passar entre o canal e o «Puxar atrás», um ecrã desligava o «manter aceso» do outro, e o telemóvel acabava por escurecer e bloquear. Agora fica aceso sempre que está a dar; em pausa, o telemóvel volta a poder apagar-se como de costume.
- **Cadeado no telemóvel** — na barra do leitor há «Bloquear»: o ecrã deixa de reagir a toques (e ao gesto de voltar atrás), para não mudar de canal sem querer. Toca no ecrã para ver o cadeado e toca no cadeado para desbloquear. Não aparece na Android TV.
- **Menos alarmes falsos de «conta a ser usada noutro aparelho»** — logo depois de um canal falhar, o servidor ainda conta durante uns segundos a ligação desta própria app. A app passa a esperar e a perguntar outra vez antes de dizer alguma coisa, e a mensagem explica as duas hipóteses (outro aparelho com a mesma conta, ou a ligação anterior ainda por libertar).

## 1.0.40

- **Telemóvel sem conta pode ir buscá-la à TV** — no ecrã de configurar a conta há agora o botão «Receber a conta de outro aparelho (ler código QR)». Antes só dava para escrever o link à mão.
- **Partilhar a conta em qualquer aparelho** — em Definições aparecem sempre três opções:
  - «Enviar a conta para outro aparelho» — mostra um código QR;
  - «Receber a conta de outro aparelho» — mostra um código QR (para a TV, que não tem câmara, receber de um telemóvel mesmo já tendo conta);
  - «Ler o código QR de outro aparelho» — usa a câmara do telemóvel, para receber ou enviar.
  Há boxes de TV que não se identificam como TV, e aí a opção de enviar não aparecia.
- Receber uma conta que o aparelho já tem não a duplica: atualiza-a e junta os favoritos.

## 1.0.39

- **"Puxar atrás" mais à vista** — o botão passa para logo a seguir a Retroceder / Pausa / Avançar, em vez de ficar escondido ao fundo da barra.

## 1.0.38

- **Mudar de canal volta a ser rápido** — com conta de 1 ligação, o servidor recusa o canal novo durante um instante, enquanto ainda conta a ligação do anterior. A 1.0.37 esperava 2 segundos (e depois 4) antes de tentar outra vez, e o ecrã ficava escuro. Agora volta a pedir logo meio segundo depois, um pedido de cada vez, sem abrir ligações a mais.
- O canal começa a dar mais cedo (junta 1,5 s de vídeo em vez de 2,5 s antes de arrancar).
- **"Para trás" passa a chamar-se "Puxar atrás"**.
- **"Puxar atrás" aparece em mais canais** — a app reconhece melhor as cópias do mesmo canal quando o fornecedor escreve o nome de formas diferentes (ex.: "PT | Sport TV 2 LOW", "SPORTTV 2 ᴴᴰ", "Sport TV 2 1080p").

## 1.0.37

**App simplificada** — ficou só o que usas: TV em direto (Favoritos e Todos), conta M3U, "Para trás" dentro do canal, estatísticas e enviar a conta entre telemóvel e TV. A app passou para menos de metade do tamanho.

- **Canais mais estáveis** — quando um canal falha, a app tem agora uma única forma de tentar de novo (até 3 vezes, com pausas), em vez de quatro mecanismos ao mesmo tempo que se atropelavam e podiam abrir ligações a mais na conta.
- **Mudar de canal depressa já não troca canais** — se carregares várias vezes seguidas, fica sempre o último que escolheste.
- **Erros "credenciais" (401/403) deixam de ser repetidos às cegas** — a app já não insiste 15 segundos num pedido que o servidor recusou.
- **Já não muda sozinha para outra cópia do canal** — escolhes tu a cópia/qualidade.
- **"Para trás"** continua no próprio canal (menu do leitor) e funciona em qualquer cópia do canal que tenha arquivo.
- **Removido:** gravações, filmes/séries/Stremio, contas Stalker/MAG, controlo parental, lembretes, sincronização automática, diagnóstico de rede e o ecrã "Otimizar" (que podia abrir ligações escondidas de madrugada). A tarefa noturna do "Otimizar" é cancelada na atualização.
- Mensagens de erro do leitor em português.
- Os teus favoritos, canais escondidos e a conta mantêm-se depois da atualização.

## 1.0.36

- **Reprodutor atualizado** (ExoPlayer/Media3 1.5 → 1.9.4): correções na leitura de canais em direto.
- **Som Dolby (AC3/E-AC3) e MP2 em qualquer box** — se a box não tiver descodificador para o som de um canal, a app usa o FFmpeg (só para o som; a imagem continua no descodificador da box).

## 1.0.35

- **Ao sair da app, o canal pára mesmo** — antes, um "tentar de novo" automático que estivesse pendente podia voltar a ligar o canal em segundo plano (ouvia-se o som com a app minimizada) e ocupar a única ligação da conta.
- **Tentativas automáticas com limite** — um canal que falha sempre desiste ao fim de 3 tentativas, em vez de insistir sem parar (o que pode levar o fornecedor a bloquear a conta).

## 1.0.34

- **Corrigido o "servidor recusou as credenciais" e os canais a ficar a pensar na box da TV** — na lista de canais, a app estava a ver às escondidas o canal selecionado (uma pré-visualização sem imagem). Com conta de 1 ligação, o canal que abrias a seguir era recusado. Essa pré-visualização foi desligada.
- A mensagem desse erro passa a estar em português e a explicar a causa provável.

## 1.0.33

- **Quando um canal falha, a app pergunta ao fornecedor o que se passa com a conta** e diz em português: se está a ser usada noutro aparelho (ex.: "1 de 1 ligações"), se expirou, se foi bloqueada, ou se está tudo bem e o problema é do servidor.
- O erro "credenciais" (401) passa a ser tentado de novo durante uns segundos, porque muitos servidores o dão enquanto a ligação do canal anterior ainda não fechou.

## 1.0.32

- **Acabou o ecrã a piscar** — a box deixa de mudar a TV para 50 Hz e fica nos 60 Hz, como antes da 1.0.29.

## 1.0.31

- Versão de teste da atualização automática (sem alterações na app).

## 1.0.30

- **Cores normais na Sport TV HD** — alguns canais trazem etiquetas de cor que a box levava à letra (relvado azulado, bancadas roxas). A app deixa de as passar ao descodificador, como fazem as outras apps de IPTV.
- Com Estatísticas ligadas, a linha amarela mostra também o descodificador e as etiquetas de cor do canal.

## 1.0.29

- **Futebol mais fluido na box da TV** — a box passa a enviar a imagem a 50 Hz (o ritmo dos canais portugueses) em vez de 60 Hz, o que acaba com as pequenas "travadelas" constantes quando a câmara acompanha a bola. Na primeira vez a TV pode ficar preta 1–2 segundos enquanto muda. Com Estatísticas ligadas, a linha amarela mostra os Hz.

## 1.0.28

- **Corrigido: voltar de um canal em "Todos os canais" já não salta para Favoritos.** Só abre em Favoritos quando a própria app é aberta ou volta para a frente.

## 1.0.27

- **Abre sempre em Favoritos** — ao abrir a app ou ao voltar a ela, mesmo que o Android a tenha fechado em segundo plano. Voltar de um canal continua a manter Favoritos ou Todos os canais, conforme onde estavas.

## 1.0.26

- **Voltar atrás mantém o separador** — se estavas em Favoritos, voltas a Favoritos; se estavas em Todos os canais, voltas a Todos os canais (antes saltava sempre para Todos), com a seleção no canal que estava a dar.

## 1.0.25

- **Da TV para o telemóvel** — na TV: Definições → "Enviar a conta para o telemóvel" mostra um código QR. No telemóvel: Definições → "Trocar conta com a TV", lê o código e escreve os 6 números. O telemóvel fica com a conta, os favoritos e as definições da TV. Se o telemóvel já tiver a mesma conta, os favoritos passam a ser iguais aos da TV.
- **As definições também vão do telemóvel para a TV** (tamanho da imagem, PIN, categorias escondidas, legendas…), junto com a conta e os favoritos.

## 1.0.24

- **Religa sozinha quando a emissão não arranca** — se um canal fica a carregar mais de 12 segundos (ao abrir ou a meio), a app volta a ligar automaticamente, até 3 vezes, em vez de teres de sair e entrar.
- **Menos travagens em Full HD** — depois de uma paragem, junta mais vídeo de reserva antes de continuar; ligações mortas são detetadas mais depressa; se o descodificador da box falhar, tenta outro.
- Respostas estranhas do servidor ("demasiadas ligações") passam a ser tentadas de novo.

## 1.0.23

- **Voltar atrás continua no canal** — ao sair do leitor, a seleção fica no canal que estava a dar (mesmo que tenhas mudado de canal no leitor), em vez de saltar para "Favoritos" no topo. O separador onde estavas também se mantém.

## 1.0.22

- **Endereço com https corrigido sozinho** — se o servidor só aceitar http e o endereço for escrito com "https://", a app troca para "http://" em vez de dar o erro "Unable to parse TLS packet header".

## 1.0.21

- **"Para trás" em todas as cópias de um canal** — o fornecedor só grava uma cópia de cada canal (ex.: Sport TV 1 HD). Agora o botão "Para trás" aparece também nas outras cópias (LOW, HQ, Full HD…) e vai buscar a gravação à cópia gravada.

## 1.0.20

- **Favoritos vão junto** — ao enviar a conta do telemóvel para a TV, os favoritos ★ também passam; a TV abre logo nos mesmos favoritos.

## 1.0.19

- **Enviar a conta para uma TV** — no telemóvel, Definições → "Enviar a conta para uma TV": lês com a câmara o código QR que a TV Livre mostra na TV, escreves os 6 números, e a TV fica configurada com a mesma conta. Telemóvel e TV na mesma rede Wi-Fi.

## 1.0.18

- **Configurar a TV pelo telemóvel com o link M3U** — na página que a TV abre no telemóvel (pelo código QR), colar o link M3U completo passa a configurar a conta Xtream sozinho.

## 1.0.17

- Retirada a parte do Android Auto: o Android Auto não aceita este tipo de app fora da Play Store. A app fica mais leve.

## 1.0.16

- **Mudar de canal no leitor** — setas grandes ▲▼ à direita (como na TVStar) e botão "Canais" na barra para abrir a lista.

## 1.0.15

- **Abre sempre nos Favoritos** — também quando voltas à app depois de a deixares nas apps recentes (desde que haja favoritos). Voltar de um canal mantém o separador onde estavas.

## 1.0.14

- **TV no ecrã do Android Auto** — a TV Livre aparece no carro com os Favoritos; ao escolher um, o canal dá no ecrã do carro, com o som nas colunas. Botões para canal anterior, seguinte e voltar à lista. **A imagem só aparece com o carro parado**: a andar, fica só o som e um aviso, e a imagem volta ao parar.
- Retirado o modo "só som" da 1.0.13.

## 1.0.13

- **Android Auto (só som)** — a TV Livre aparece no carro como app de rádio, com a pasta "Favoritos". Escolhes um canal e ouves a emissão (o relato do jogo, por exemplo), com o programa que está a dar; os botões do volante passam de favorito em favorito. O Android Auto não permite vídeo a conduzir.

## 1.0.12

- Igual à 1.0.10 (a linha de diagnóstico continua nas Estatísticas). Nova publicação.

## 1.0.10

- **Imagem centrada (de vez)** — o leitor estica-se por cima da margem que ficava do lado da câmara e ocupa a janela toda, de ponta a ponta.

## 1.0.9

- **Favoritos certos** — a ★ no leitor passa a marcar só o canal que estás a ver (antes marcava também outros canais parecidos). "Remover dos favoritos" limpa esses extra.
- "★ Favoritos" sem estrela repetida.
- **Diagnóstico de ecrã** — com "Estatísticas" ligado no leitor, aparece em cima a posição real da imagem no ecrã, para acertar a centragem.

## 1.0.8

- **Imagem centrada** — no telemóvel deitado, a imagem já não fica empurrada para a direita pela zona da câmara: o leitor usa o ecrã de ponta a ponta e centra a imagem.

## 1.0.7

- **Ícone novo** — televisão branca com a bola de futebol no ecrã, sobre fundo azul. O mesmo desenho no banner da Android TV e no logótipo dentro da app.

## 1.0.6

- **Imagem automática** — novo modo "Automático", que passa a ser o normal: na TV a imagem fica exata; num telemóvel comprido enche o ecrã quando isso corta só uma faixa fina, e senão ajusta, para nunca cortar o resultado nem o logótipo do canal. Os outros modos continuam no botão "Imagem".

## 1.0.5

- **Tamanhos de imagem como na TVStar** — o botão "Imagem" na barra do leitor muda a cada toque: Ajustar → Preencher → Esticar → 16:9 → 4:3 → Tamanho original. Aparece o nome do modo no ecrã e a app lembra-se da escolha.

## 1.0.4

- **Favoritos à vista** — botões "★ Favoritos" e "Todos os canais" no topo da lista. A app abre nos favoritos quando há algum; os canais favoritos têm uma ★ no canto. A ver um favorito, as setas mudam só entre favoritos.

## 1.0.3

- **Imagem em ecrã inteiro** — no leitor, as barras do telemóvel escondem-se e a imagem pode ocupar também a zona da câmara, por isso o jogo fica do tamanho máximo. Um deslizar a partir da margem mostra as barras por um momento.

## 1.0.2

- **Mais simples** — só TV em direto: sem Filmes, Séries, Gravações, Pesquisa nem Perfis no menu.
- **Fica nas apps recentes** — a app já não se fecha sozinha ao sair; a ligação ao servidor é libertada logo, para a conta (1 ligação) ficar livre noutro aparelho.

## 1.0.1

- **Ícone novo** — fundo azul em toda a forma do ícone, com uma bola de futebol; banner da Android TV a condizer.

## 1.0.0 — TV Livre

- **TV Livre** — nome, ícone azul e identificador próprios (`pt.lffleal.tvlivre`), assinada sempre com a mesma chave (guardada nos Secrets do GitHub) para as atualizações instalarem por cima.
- **Colar o link M3U** — ao colar um link `.../get.php?username=…&password=…`, a app preenche sozinha o servidor, o utilizador e a palavra-passe (ligação Xtream).
- **A dar agora / A seguir** — ao mudar de canal, a faixa mostra o programa, pedido ao servidor só para esse canal quando o guia não o tem.
- **Favoritos no leitor** — botão ★ na barra do leitor (ou tecla amarela do comando) adiciona ou tira o canal sem parar a imagem.
- **Favoritos que acompanham trocas de canal** — quando o fornecedor substitui um canal, o favorito passa para o novo; se não houver substituto seguro, aparece um aviso.
- **Campainha de atualizações** — no topo (telemóvel) ou no menu lateral (TV). Fica com um ponto vermelho quando há versão nova; ao abrir a app aparece também o aviso "Atualização disponível". Procura de 30 em 30 minutos.
- **Para trás** — nos canais com arquivo, botão "Para trás" no leitor com os programas dos últimos dias para ver desde o início.

## 0.15.3

- **Sem gravações** — saem o botão Gravar do leitor, as opções de gravar do menu do canal e a entrada
  Gravações nas Definições. O menu do canal passa a ter Favorito e Ocultar canal.

## 0.15.2

- **Fecha ao sair** — ao sair do XutosTV (botão Início, outra app, TV em espera) a app fecha-se e
  volta a abrir do início. As gravações em curso continuam. Durante uma atualização, o instalador não
  conta como sair.

## 0.15.1

- Junta tudo desde a 0.14.3: **sair sem confirmação**, **sem reprodução em segundo plano** e
  **releases publicadas automaticamente**. (A release 0.15.0 tinha o código da 0.14.3.)

## 0.14.4

- **Sair sem confirmação** — Voltar no ecrã inicial fecha logo a app, sem a pergunta "Sair do XutosTV?".
- **Sem reprodução em segundo plano** — ao sair da app (botão Início, outra app, ecrã desligado) o canal
  para; ao voltar, o mesmo canal recomeça em direto. Os filmes ficam em pausa. Sai também a janela
  flutuante (imagem na imagem).

## 0.14.3

- **Tudo em português** — traduzidos os 253 textos que faltavam (sair, transferências, biblioteca,
  diagnóstico, otimização…), e a app abre em português mesmo numa TV configurada noutra língua
  (pode mudar em Definições → Idioma).

## 0.14.2

- **Atualizações do XutosTV** — a app procura versões novas nas releases do repositório XutosTV e
  oferece "Atualizar" para descarregar e instalar. Também em Definições → Sobre → Procurar atualizações.

## 0.14.1

- **Grelha de canais** — a TV em direto mostra sempre todos os canais, em quadrados com o logótipo,
  várias colunas. OK para ver; OK longo (ou a tecla Menu) para o menu do canal (favorito, ocultar…).
- **Sem categorias, pré-visualização nem guia** no ecrã de TV em direto.
- **Nome XutosTV**.

## 0.14.0 — Xutos TV

- **Xutos TV** — novo nome, ícone e banner de TV (bola de futebol sobre relva) e identificador
  próprio (`pt.sangriaman.xutostv`), por isso instala ao lado do OpenTV original.
- **Todos os canais** — a lista deixa de juntar ou descartar canais considerados repetidos; canais M3U
  com o mesmo `tvg-id` passam todos a ser importados, e o nome mostra o país e a qualidade.
- **Ocultar vários canais de uma vez** — em Definições → Canais, "Selecionar", escolher vários com OK
  e carregar em "Ocultar" ou "Mostrar".
- **Só TV em direto** — filmes, séries e biblioteca vêm desligados; podem ser ligados em
  Definições → Conteúdo.
- **APK com o nome Xutos TV** — as releases passam a ter `XutosTV.apk`.

## 0.13.0

- **Portrait mode on phones.** Hold the phone upright and OpenTV now lays itself out for it: a
  top bar with search, profile and settings, the categories as a strip you swipe sideways, a
  channel list with what's on now, and the Live TV / Movies / Shows / Library tabs along the
  bottom. Film and show pages, search, settings and the first-run screens all fit the narrow
  screen. Anything that plays — a channel, a film, an episode — turns the phone to landscape
  for the full screen and turns back when you leave. TVs and tablets are unchanged. (#49)
- **Downloads: choose the copy, see the size, take a whole season.** Download on a film now asks
  first, showing the file's real size and the space free on the device; when your provider lists
  the film in more than one quality (4K, FHD, HD, SD) each copy is offered with its own size, so
  you can take the small one for a phone. A show's page gains **Download season** beside each
  season, with an estimate for the lot. Downloads now run one after another rather than all at
  once, so a season doesn't trip a provider's one-connection limit, and removing a download
  while it is still running stops it. Files are saved exactly as the provider sends them, so
  audio and subtitle tracks inside the file keep working offline. (#50)
- **Downloads go where your recordings go — this device, a USB drive or a NAS.** The download
  box now says where the file will be saved and how much room that place has (a network share
  and a USB drive report their own free space), and selecting it opens the storage setting to
  change it. Each episode on a show's page shows whether it is downloaded or on its way, and
  Download season only counts and fetches the ones you don't have yet.
- **Open a search from outside the app.** `opentv://search?q=…` opens OpenTV's search with the
  words already filled in, which lets a voice-search helper (or any launcher or automation app)
  send "search for …" straight to it. (#48)

## 0.12.0

- **Playback diagnostics: find out why it buffers, and get moved to a stream that doesn't.**
  Every channel you watch is now measured in the background — how long it took to start, how often
  it buffered, how often the provider dropped the connection, whether the picture jumped back and
  replayed, whether the stream arrived with pieces missing. **Settings → Playback diagnostics**
  turns that into plain answers: a neutral internet speed test, a response test of each provider's
  server, a per-provider scorecard, and a verdict that says whose side the problem is on ("your
  internet is fine — this provider is not keeping up"). **Test every copy** downloads a few
  seconds of each copy of a channel across all your providers and ranks them. A **VPN
  comparison** puts the same measurements side by side with your VPN off and on, so you can see
  whether your ISP is throttling the provider (OpenTV does not include a VPN; it measures yours).
  In the player, a **Stats** button shows the live numbers, and when a stream keeps buffering
  OpenTV offers — or, if you turn it on, automatically switches to — the copy of that channel
  with the best record on this device. Everything stays on the device; nothing is uploaded.
- **Optimise streams: open the copy of each channel that actually plays.** Providers carry the
  same channel several times (4K, FHD, HD, SD), often on servers of very different strength.
  **Settings → Playback diagnostics → Optimise streams** tests each copy for a few seconds —
  your favourites, the categories you choose, or everything — and from then on a channel opens on
  the best quality that keeps up, passing over copies that buffer or do not open. It tests one
  stream at a time and pauses whenever you watch or record, so it can also **run every night at
  3 am**. The screen lists every channel that now opens differently and why; **Use the results**
  turns it all off again. What you watch feeds the same record, and the buffering rescue uses it
  to pick a copy that has been measured rather than guessed at.
- **Fix my streams: one button, one answer.** At the top of Playback diagnostics, one press tests
  your internet, each provider's server and every copy of the channels you watch most, moves each
  of those channels onto the copy that plays best, and finishes with a single sentence saying what
  it found and whose side any problem is on.
- **A score out of 100 beside every channel that has been tested or watched.** It is how much
  faster the stream arrives here than it needs to: 80 and over (green) plays with room to spare,
  50–79 (amber) may buffer, under 50 (red) struggles. No score means the channel has not been
  measured yet. Each copy in Playback diagnostics carries the same score.
- **Buffering rescue is now on by default, and you can undo it.** When a channel keeps buffering
  OpenTV moves you to a steadier copy on its own and says so; press OK within ten seconds to go
  straight back. Turn it off under *When a stream struggles* to be asked first instead.
- **OpenTV learns when a copy is weak.** Measurements are now also kept by time of day (morning,
  afternoon, evening, night), so a copy that is fine at lunchtime but falls over on a busy
  evening is passed over in the evening and still used at lunchtime.
- **Weekly provider report card.** Each provider gets a letter, A to E, for the week's actual
  viewing — buffering per hour, how fast channels start, dropped connections — next to how it did
  the week before.
- **Test every copy of any channel, not just the last one you watched.** The copy test now starts
  on the channel you watch most, and **Choose a different channel** searches for any other by
  name. The copy marked **Best** is the highest quality that arrives with room to spare; it used
  to be whichever had the most headroom, which was always the SD one.
- **The speed test now shows what your connection can play.** Under the result is a bar for SD,
  HD, Full HD and 4K: a full green bar means that quality should stream perfectly, amber means it
  fits but may buffer when the connection is shared, red means too slow. The bars climb live
  while the test runs.
- The speed test's response time and jitter are now measured as plain network round trips. They
  used to include the test server's own thinking time, which made a good connection look
  "unsteady".
- The stats overlay no longer says "Unsteady" for the second or two a channel takes to start; it
  says "Starting…" until there is a picture to judge.
- **A channel banner when you zap, and full programme detail on Info.** Changing channel now
  flashes a compact banner — channel number, logo, name, what's on with its times and a progress
  bar, and what's next. It appears the instant you press the key, before the picture loads and
  even if the stream fails, so you can keep zapping without waiting for each channel to come up.
  Press **Info** (or the Info button on the player bar, for remotes without one) to expand it into
  the full synopsis, series/episode and genre. Channel surfing is also debounced now, so holding
  channel-up only opens the channel you settle on instead of starting a stream for every one you
  pass through.
- **Download films and shows for offline viewing, in a new Library.** Open a film or episode and
  choose **Download** — it saves to your recording storage (internal, USB or NAS) and appears in the
  new **Library** tab, which brings your downloaded **Films** (grouped by genre), **TV Shows**
  (grouped by series) and your **Recordings** together in one place — each with artwork, year, genre
  and download date. Downloads run in the background with a progress bar, keep their resume point,
  and the poster is saved too so the Library looks right even fully offline.
- **Smoother NAS playback.** Recordings and downloads stored on a NAS now reuse a single SMB
  connection while you watch, instead of reconnecting on every seek — fixing the constant buffering
  that random-access seeking a movie over the network used to cause.

## 0.11.10

- **Fire TV: app row fix, take two.** v0.11.9 replaced the placeholder artwork but the stick still
  wouldn't list OpenTV. Fire OS reads a sideloaded app's launcher icon straight out of the APK by
  path, and it only looks in `res/drawable…` folders (a known Fire OS 7/8 quirk that leaves apps
  with icons under `res/mipmap…` broken or missing). The icon now lives in `drawable-*dpi` and is
  referenced as `@drawable/ic_launcher`, and the release build keeps real resource paths instead
  of aapt2-shortened ones, so the stick can find it. After updating, uninstall OpenTV, restart the
  stick and install it again from Downloader so the launcher re-reads the APK.

## 0.11.9

- **OpenTV now shows up on the TV home screen.** The app was built with a placeholder vector
  banner and an adaptive-only (XML) launcher icon, which the Fire TV and Google TV launchers
  either rendered as a blank dark tile with no name on it or failed to render at all, so a
  sideloaded install only appeared under Settings → Applications. The APK now ships a proper
  320×180 **banner with the OpenTV wordmark** (Google TV / Android TV home screen) and plain
  **PNG launcher icons at every density** (Fire TV app row, phones), which is what both
  launchers expect. Install the update and the OpenTV tile appears in the apps row — on the
  new Fire TV layout it lands at the end of the row, so hold Select → Move to bring it forward.

## 0.11.8

- **Edit a saved provider.** Settings → Providers now has an **Edit** button on each provider, so you
  can fix a server address, password, MAC or name in place instead of removing and re-adding it —
  your favourites, hidden channels and per-provider settings are kept.
- **Stalker portals: fewer dropped sessions.** A portal that occasionally rejected a call
  mid-session (channels loading only "sometimes") now gets one automatic re-handshake and retry, so
  an intermittent refusal becomes a silent re-auth rather than an empty channel list or a channel
  that won't tune.
- **Player controls stay clear of the system bar off-TV.** On phones and tablets the bottom control
  bar (subtitles, audio, quality, aspect ratio) could be drawn under the navigation bar and cut off;
  it's now inset above it. No change on Android TV.

## 0.11.7

- **Stalker portals: closer to a real box.** Building on v0.11.6, OpenTV now sends the rest of the
  identity a real MAG set-top box presents at login — the auth token in the session cookie (not just
  the header), a hardware-version hash, a timestamp and the box's API signature — and it probes a
  couple more portal paths. Some Ministra/Stalker panels only return the channel list when they see
  all of this, so lines that connected but showed no channels have a better chance of loading. If a
  portal still comes up empty, please open an issue and say which panel software it runs.

## 0.11.6

- **Stalker portals: full set-top-box identity.** OpenTV now authenticates to Stalker/Ministra
  portals the way a real MAG box does — sending the device serial, `device_id`, a signature and a
  metrics blob derived from your MAC, instead of the MAC on its own. Many portals won't hand over
  the channel list or stream links to a box that only presents a MAC, which is why some lines that
  worked in other apps came up empty in OpenTV. This lets those portals authorise OpenTV. If a
  portal still fails, please open an issue and say which one — it helps a lot.

## 0.11.5

- **Add a provider from your phone or laptop.** The "Manage on phone or laptop" web page now has an
  **Add a provider** section — pick Xtream, M3U or Stalker portal, fill it in with a real keyboard,
  then Test and Add. Channels load straight onto the TV, so you never have to type a server address
  or a MAC on the remote again.
- **Fixed the "camera won't scan it?" web address.** The manage screen was printing that link without
  its access token, so typing it into a browser hit a dead "Not found". It now shows the full working
  URL, and the token is short enough to type.


## 0.11.4

The big DVR release. Recordings behave like Sky Q, you can record straight to a NAS, watch a
recording while it's still taping, and the whole interface now speaks 30 languages.

### Recording & DVR

- **Watch a recording while it's still recording.** Start playing something the moment it begins
  taping — OpenTV reads the growing file straight off disk, so it costs **zero extra connections**
  to your provider. On a single-stream account that's the difference between "wait until it's
  finished" and "watch now". Fast-forward and rewind work within whatever's been taped so far.
- **Record straight to a NAS.** Point recordings at a network share over SMB (Settings →
  Recordings → NAS, or set it up from the phone/laptop web manager) so a cheap box isn't boxed in
  by its own storage — and every OpenTV in the house can reach the same recordings.
- **Single-connection auto-switch.** On a one-stream provider, if a recording is due to start on
  another channel, OpenTV moves the screen onto that recording as it begins — with a **30-second
  warning** first and a *Keep watching* button if you'd rather not. No more "why did my live stream
  just cut out?" (Recordings → Recording behaviour → *Auto-switch when recording starts*.)
- **Clash handling with multi-provider fallback.** Book two overlapping recordings and, if more
  than one of your providers carries that channel, OpenTV records each from a **different provider**
  so neither is cut. On a single provider it flags the clash instead.
- **Recording padding.** Start each recording a minute early and run a few minutes past the listed
  end, so a late kick-off or an overrun isn't clipped. Adjustable per side.
- **Series links show the next episode.** A series link now tells you exactly when it next records.
- **Storage readout.** See how much space recordings use and how much is left.

### Live TV

- **Pause & rewind live TV** *(experimental, opt-in).* Holds the last couple of minutes so you can
  pause and jump back. Off by default — it uses more memory.

### Languages

- **30 languages.** The whole interface is translated into Spanish, French, German, Italian,
  Portuguese, Dutch, Polish, Russian, Turkish, Arabic, Simplified Chinese, Japanese, Korean, Hindi,
  Swedish, Danish, Finnish, Norwegian, Czech, Greek, Romanian, Hungarian, Ukrainian, Indonesian,
  Thai, Vietnamese, Bulgarian, Slovak, Croatian and Persian. Settings → Language (each listed in
  its own name), or leave it on *System* to follow your device.

### Fixes & polish

- Smoother watch-while-recording, especially from a NAS: playback now keeps a buffer behind the
  live edge so a network share doesn't stutter at the write head.
- Back never lands you on a stray live channel or drops you out by accident — coming back from a
  recording returns to your recordings, and Back on the home screen asks before it exits.
- Password fields are masked, with a show/hide toggle.
- Recording stability: NAS write timeouts and reconnect handling, so a quiet network doesn't
  silently freeze a capture.

### Notes

- Everything stays on your device — provider logins never leave the box.
- Free and open source (GPL-3.0): https://github.com/opentvproject/opentv


## 0.10.0

- **Movies & Shows, redesigned.** A Plex-style layout with big artwork, cast & director, "more with
  this cast" rows, and cleaned-up titles (no more "NF -" / "(KR)" junk). Optional: add your own free
  TMDB key in Settings → Metadata and OpenTV fills in any posters, backdrops, cast or synopses your
  provider left blank — the key stays on your device.
- **No more stuck "Loading movies & shows".** The movies/series catalogue is cached, so it loads
  instantly on later launches instead of re-downloading every time — and the live preview no longer
  stutters while it loads.
- **Record to a USB / external drive.** Settings → Recordings → USB, pick a folder on a plugged-in
  drive, and recordings write straight there (no storage permission needed) and play back in-app.
- **Recordings screen overhaul.** Scheduled recordings show *when* they'll record and sit in their
  own "Scheduled" section; failed ones have a **Retry**; each is tagged to a profile; and bookings
  re-arm on every launch so a force-stop or app update can't quietly drop them.

## 0.9.0

- **Manage your channels from a phone or laptop.** A new "Manage on phone or laptop" screen in
  Settings shows a QR code and a link — open it on any device on your wifi and you get a proper web
  page to browse, **rename**, hide, favourite and **reorder** channels with a real keyboard and
  mouse. Changes apply to the TV instantly. Local-only: the TV is the server, nothing touches a
  cloud.
- **Recording keeps going when you leave the app or the box sleeps.** OpenTV can now ask Android to
  exempt it from battery optimisation (Settings → Recording → "Recording in the background"), which
  is what keeps recordings running in standby and when you switch away — swiping OpenTV out of
  recents no longer stops a recording either.
- **Rename channels.** Give a channel your own name; it sticks and survives a guide refresh (from
  the web manager for now).
- **Tidier update notes.** The "update available" prompt shows a clean summary of what's new instead
  of build metadata.

## 0.8.0

- **No more endless "Loading channels".** If a provider fails to load or comes back empty (a wrong
  login, a dead server), the guide now shows a clear error with **Retry** and **Provider setup**
  buttons instead of spinning forever.
- **Set up on a phone without the QR dance.** Installing on a phone now shows the login form
  directly so you can type your details in; the QR code is only offered on a TV, where typing is the
  painful part.
- **Paste into the setup fields.** The URL, username and password fields — and the on-screen
  keyboard — now have a **Paste** button, so a copied Xtream line drops straight in.
- **MPEG-TS or HLS, your choice.** Each Xtream provider now has a **Stream format** toggle. If your
  panel only serves `.ts` and channels wouldn't play, switch to MPEG-TS and they will. Defaults to
  HLS, so nothing changes unless you need it.
- **Parental controls scrolls.** The hidden-categories list is reachable to the bottom now, however
  many categories your provider has.
- **A real Channel Manager.** Settings → Channels is now a browsable, two-pane manager: pick a
  category on the left, see its channels on the right, hide or favourite each one — including
  hidden channels so you can bring them back. With more than one provider, a **source filter** keeps
  them separate instead of merged into one list.

## 0.3.0

- **Profiles.** Add local profiles (just a name — no accounts) from the person icon in the top
  menu, and switch between them. Each profile keeps its own resume points and watched state, so
  your half-watched film doesn't show as watched on someone else's profile. Existing resume points
  become the default "Me" profile's — nothing is lost.
- **Continue Watching.** Movies and Shows now open with a "Continue watching" shelf for the active
  profile — pick up your last film or episode where you left off, with a progress bar on each.
- **Local sync (no servers).** Settings → Sync copies your continue-watching between two OpenTV
  devices over your own wifi: one device shares behind a six-digit code, the other receives. It's
  local-only — nothing leaves the house — the household answer to the cloud sync that died with
  Viewella.

- **Proper player controls.** A single control bar slides up from the bottom with play/pause,
  rewind/forward (where the stream allows it), and pickers for **subtitles, audio track, quality
  and aspect ratio**. It hides after a few seconds and any remote button brings it back —
  nothing is ever left painted permanently over the picture.
- **Captions that actually show.** Subtitles are now chosen from the real tracks in the stream
  (and can be turned off), instead of a blind on/off that often left the renderer enabled but
  nothing on screen. Audio-track switching works the same way for multi-language streams.
- **Page through the guide.** Earlier / Now / Later buttons above the guide move the timeline
  forward and back, so you can see what's on later this evening with a remote.
- **Live preview in the guide.** The highlighted channel now plays, muted, inside the preview
  pane. It uses a single player that stops the instant you go full-screen or leave the guide —
  no second decoder — and it can be turned off in Display & playback for older boxes.
- **Channel manager.** Settings → Channels: search for a channel and hide it from the guide (or
  favourite it). Hidden channels drop out of Live TV and search but stay here, greyed, so you can
  bring them back. Hiding covers every quality variant of a channel at once.
- **Parental controls.** Set a 4-digit PIN and mark categories as hidden — they drop out of the
  guide, All channels and search until you unlock them (and with a PIN set, the parental screen
  itself is locked). In Settings → Parental controls.
- **Unified search with an on-screen keyboard.** Search now has its own screen with a d-pad
  keyboard (no more "type on your phone") and covers **channels, movies and shows** together, with
  live results as you type. Reachable from the top menu.
- **Loading indicators for Movies and Shows.** Both now show a spinner while the catalogue is
  syncing instead of a premature "nothing here".
- **Settings and Search in the top menu.** Both now live top-right, next to Live TV / Movies /
  Shows, instead of being buried behind the guide's icons.
- **A single Settings screen.** One Settings hub — Providers (add / remove / re-test sources), TV
  guide, Display & playback, Parental controls, and About (version, a manual update check,
  licence and links).
- **Dark / light / follow-system.** A new appearance setting. TV still defaults to dark; pick
  Dark or Light to force it on any device.
- **Quality picker only when there's a choice.** No more "Quality: Standard" on single-quality
  channels; the picker appears only when a channel actually has multiple qualities.
- New **Display & playback** settings screen (the sliders icon in the guide).

## 0.2.0

- **Guide detail pane** — highlighting a channel now shows its logo, what's on now with
  start/end times and a live progress bar, a synopsis when the guide carries one, and what's
  on next. Press to watch full-screen.
- **Live progress fill** on the current programme in the guide grid, and a focus highlight on
  the highlighted channel.
- **Fix: never asks for your provider again.** A cold launch could briefly decide "first run"
  before your saved sources had loaded and drop you on the setup screen — it now waits for the
  sources to load before deciding what to show.
- **Fix: no second video decoder on the guide**, which was locking up low-end boxes (a
  Chromecast could freeze). The detail pane is logo + guide info; the one decoder lives
  full-screen.

## 0.1.0

First public release.

- Xtream Codes and M3U/M3U8 sources
- Streaming XMLTV guide parsing with incremental, non-destructive sync
- Live TV playback on Media3/ExoPlayer with IPTV-tuned retry behaviour
- Movies and series catalogue
- Favourites, categories, search
- In-app self-update for sideloaded installs
- Single APK for Android TV, Fire TV, phones and tablets
