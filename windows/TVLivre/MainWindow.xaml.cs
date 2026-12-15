/*
 * TV Livre para Windows.
 * Licensed under the GNU General Public License v3.0 or later.
 */
using System.Diagnostics;
using System.Globalization;
using System.Net.Http;
using System.Text.Json;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Threading;
using Vlc = LibVLCSharp.Shared;

namespace TVLivre;

public partial class MainWindow : Window
{
    private static readonly CultureInfo Pt = new("pt-PT");
    private const double SideWidth = 360;

    private Account _account;
    private Vlc.LibVLC? _vlc;
    private Vlc.MediaPlayer? _mp;

    private readonly AppState _state = Store.LoadState();
    private readonly List<FavoriteRef> _favorites = Store.LoadFavorites();
    private List<ChannelItem> _all = [];
    private List<ChannelItem> _viewList = [];
    private ChannelItem? _current;

    private bool _inCatchup;
    private Programme? _catchupProgramme;
    private List<Programme> _epg = [];
    private DateTime _epgFetched = DateTime.MinValue;
    private CancellationTokenSource? _epgCts;

    private int _playVersion;
    private Task _playChain = Task.CompletedTask;

    // Religar: um só caminho para erros, quedas e encravamentos (como no Android). Até 3
    // tentativas seguidas, com pausas a crescer, e nunca duas ao mesmo tempo — com conta de
    // 1 ligação, dois pedidos sobrepostos fazem o servidor recusar o canal.
    private const int BaseCaching = 1500;
    private static readonly TimeSpan StallLimit = TimeSpan.FromSeconds(12);
    private static readonly TimeSpan FrozenLimit = TimeSpan.FromSeconds(15);
    private static readonly TimeSpan StableAfter = TimeSpan.FromMinutes(1);
    private const int MaxRecoveries = 3;
    private bool _watching;
    private bool _recovering;
    private DateTime? _loadingSince;
    private DateTime _lastProgress = DateTime.Now;
    private long _lastTime = -1;
    private int _failures;
    private DateTime? _playingSince;
    private int _caching = BaseCaching;

    private bool _fullscreen;
    private bool _listHidden;
    private WindowState _prevState;
    private WindowStyle _prevStyle;
    private ResizeMode _prevResize;
    private bool _seeking;
    private Point _lastMouse;
    private string? _updateUrl;
    private bool _ready;

    private readonly DispatcherTimer _hideTimer = new() { Interval = TimeSpan.FromSeconds(4) };
    private readonly DispatcherTimer _toastTimer = new() { Interval = TimeSpan.FromSeconds(2) };
    private readonly DispatcherTimer _clock = new() { Interval = TimeSpan.FromSeconds(1) };

    public MainWindow(Account account)
    {
        _account = account;
        InitializeComponent();

        _hideTimer.Tick += (_, _) => HideControls();
        _toastTimer.Tick += (_, _) => { _toastTimer.Stop(); Toast.Visibility = Visibility.Collapsed; };
        _clock.Tick += (_, _) => Tick();

        Loaded += OnLoaded;
        Closing += OnClosing;
        PreviewKeyDown += OnKey;

        // A camada por cima do vídeo é uma janela à parte: as teclas também têm de lá ser ouvidas.
        Overlay.Loaded += (_, _) =>
        {
            var overlayWindow = GetWindow(Overlay);
            if (overlayWindow != null && overlayWindow != this)
            {
                overlayWindow.PreviewKeyDown -= OnKey;
                overlayWindow.PreviewKeyDown += OnKey;
            }
        };
    }

    // =====================================================================================
    // Arranque e fecho
    // =====================================================================================

    private async void OnLoaded(object sender, RoutedEventArgs e)
    {
        try
        {
            Vlc.Core.Initialize();
            _vlc = new Vlc.LibVLC("--no-video-title-show", "--deinterlace=-1", "--deinterlace-mode=yadif");
            _mp = new Vlc.MediaPlayer(_vlc)
            {
                EnableHardwareDecoding = true,
                EnableKeyInput = false,
                EnableMouseInput = false,
            };
            Video.MediaPlayer = _mp;

            _mp.Playing += (_, _) => Dispatcher.InvokeAsync(OnPlaying);
            _mp.Buffering += (_, a) => { var cache = a.Cache; Dispatcher.InvokeAsync(() => OnBuffering(cache)); };
            _mp.EncounteredError += (_, _) => Dispatcher.InvokeAsync(OnStreamProblem);
            _mp.EndReached += (_, _) => Dispatcher.InvokeAsync(OnEnded);
            _mp.Vout += (_, _) => Dispatcher.InvokeAsync(ApplyPicture);
        }
        catch (Exception ex)
        {
            MessageBox.Show("Não foi possível iniciar o leitor de vídeo:\n\n" + ex.Message, "TV Livre",
                MessageBoxButton.OK, MessageBoxImage.Error);
        }

        VolumeSlider.Value = _state.Volume;
        MuteIcon.Text = _state.Muted ? "" : "";
        PictureLabel.Text = " " + PictureModes.Label(_state.Picture);
        ClockText.Text = DateTime.Now.ToString("HH:mm");

        // Abre logo com a última lista guardada; a lista nova chega a seguir, em segundo plano.
        ShowCatalog(Store.LoadChannels());
        if (_favorites.Count > 0) FavTab.IsChecked = true; else AllTab.IsChecked = true;
        PlayInitial();

        _clock.Start();
        ShowControls();
        _ready = true;

        await RefreshChannelsAsync();
        _ = CheckForUpdateAsync();
    }

    private void OnClosing(object? sender, System.ComponentModel.CancelEventArgs e)
    {
        _clock.Stop();
        _recovering = false; // uma tentativa à espera já não volta a ligar o canal
        _watching = false;
        Interlocked.Increment(ref _playVersion);
        Store.SaveState(_state);
        var mp = _mp;
        if (mp != null)
        {
            try { Task.Run(() => mp.Stop()).Wait(1500); } catch { /* a sair de qualquer forma */ }
        }
    }

    // =====================================================================================
    // Lista de canais e favoritos
    // =====================================================================================

    private async Task RefreshChannelsAsync()
    {
        StatusText.Text = "A atualizar a lista de canais…";
        try
        {
            List<Channel> list;
            try
            {
                list = await Xtream.LiveStreamsAsync(_account);
            }
            catch (TlsException)
            {
                // Endereço com https num servidor que só fala http: corrige e guarda.
                _account = await Xtream.AuthenticateAsync(_account);
                Store.SaveAccount(_account);
                list = await Xtream.LiveStreamsAsync(_account);
            }
            if (list.Count == 0)
            {
                StatusText.Text = "O servidor não devolveu canais.";
                return;
            }
            Store.SaveChannels(list);
            ShowCatalog(list);
            StatusText.Text = $"{list.Count} canais · {_favorites.Count} favoritos";
            if (_current == null)
            {
                if (_favorites.Count == 0) AllTab.IsChecked = true;
                PlayInitial();
            }
        }
        catch (Exception ex)
        {
            StatusText.Text = _all.Count > 0
                ? "Sem ligação ao servidor — a mostrar a última lista guardada."
                : ex.Message;
        }
    }

    private void ShowCatalog(List<Channel> channels)
    {
        _all = channels.Select(c => new ChannelItem(c)).ToList();
        LinkArchivedCopies();
        ResolveFavorites();

        if (_current != null)
        {
            var same = _all.FirstOrDefault(i => i.Channel.StreamId == _current.Channel.StreamId);
            if (same != null)
            {
                same.IsPlaying = true;
                _current = same;
            }
        }
        RefreshView();
    }

    /// <summary>
    /// «Para trás» em todas as cópias de um canal: o fornecedor costuma gravar só uma (ex.: Sport TV 1
    /// HD); as outras (LOW, HQ, Full HD…) vão buscar a gravação a essa — pelo id do guia, senão pelo
    /// nome sem as palavras de qualidade. Igual à app Android.
    /// </summary>
    private void LinkArchivedCopies()
    {
        var archived = _all.Where(i => i.Channel.HasArchive).ToList();
        var byGuide = archived.Where(i => !string.IsNullOrWhiteSpace(i.Channel.EpgChannelId))
            .GroupBy(i => i.Channel.EpgChannelId!)
            .ToDictionary(g => g.Key, g => g.First().Channel);
        var byBase = archived.Select(i => (key: Store.BaseChannelName(i.Name), i.Channel))
            .Where(x => x.key.Length > 0)
            .GroupBy(x => x.key)
            .ToDictionary(g => g.Key, g => g.First().Channel);

        foreach (var item in _all)
        {
            if (item.Channel.HasArchive) { item.ArchiveSource = item.Channel; continue; }
            if (archived.Count == 0) continue;
            var guide = item.Channel.EpgChannelId;
            if (!string.IsNullOrWhiteSpace(guide) && byGuide.TryGetValue(guide, out var byId)) { item.ArchiveSource = byId; continue; }
            var key = Store.BaseChannelName(item.Name);
            if (key.Length > 0 && byBase.TryGetValue(key, out var byName)) item.ArchiveSource = byName;
        }
    }

    /// <summary>
    /// Liga os favoritos aos canais. Se o fornecedor trocou um canal por outro com o mesmo nome
    /// (número novo), o favorito passa para o canal novo.
    /// </summary>
    private void ResolveFavorites()
    {
        if (_all.Count == 0) return;
        var byId = _all.GroupBy(i => i.Channel.StreamId).ToDictionary(g => g.Key, g => g.First());
        var byName = _all.GroupBy(i => Store.NormalizeName(i.Name)).ToDictionary(g => g.Key, g => g.First());
        var changed = false;

        foreach (var fav in _favorites)
        {
            if (byId.TryGetValue(fav.StreamId, out var item))
            {
                item.IsFavorite = true;
                if (item.Name != fav.Name) { fav.Name = item.Name; changed = true; }
            }
            else if (!string.IsNullOrWhiteSpace(fav.Name) &&
                     byName.TryGetValue(Store.NormalizeName(fav.Name), out var replacement) && !replacement.IsFavorite)
            {
                replacement.IsFavorite = true;
                fav.StreamId = replacement.Channel.StreamId;
                fav.Name = replacement.Name;
                changed = true;
            }
        }
        if (changed) Store.SaveFavorites(_favorites);
    }

    private void RefreshView()
    {
        var query = Store.Fold(SearchBox.Text.Trim());
        var favs = FavTab.IsChecked == true;
        IEnumerable<ChannelItem> items = favs ? _all.Where(i => i.IsFavorite) : _all;
        if (query.Length > 0) items = items.Where(i => i.SearchKey.Contains(query));
        _viewList = items.ToList();
        ChannelList.ItemsSource = _viewList;

        SearchHint.Visibility = SearchBox.Text.Length == 0 ? Visibility.Visible : Visibility.Collapsed;

        if (_viewList.Count == 0)
        {
            EmptyText.Text = query.Length > 0
                ? $"Nenhum canal com «{SearchBox.Text.Trim()}»."
                : favs
                    ? "Ainda não tens favoritos.\n\nEm «Todos os canais», carrega na ☆ ao lado de um canal (ou na ☆ Favorito em baixo, no vídeo)."
                    : _all.Count == 0 ? "A carregar os canais…" : "";
            EmptyText.Visibility = Visibility.Visible;
        }
        else
        {
            EmptyText.Visibility = Visibility.Collapsed;
        }

        if (_current != null && _viewList.Contains(_current))
        {
            ChannelList.SelectedItem = _current;
            ChannelList.ScrollIntoView(_current);
        }
    }

    private void Tab_Checked(object sender, RoutedEventArgs e)
    {
        if (!IsInitialized) return;
        RefreshView();
    }

    private void Search_TextChanged(object sender, TextChangedEventArgs e) => RefreshView();

    private void ChannelList_Click(object sender, MouseButtonEventArgs e)
    {
        // Carregar na estrela não muda de canal.
        for (var d = e.OriginalSource as DependencyObject; d != null && d != ChannelList; d = UpOne(d))
        {
            if (d is ButtonBase) return;
            if (d is ListBoxItem { DataContext: ChannelItem item })
            {
                Play(item);
                return;
            }
        }
    }

    private void ChannelList_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Enter && ChannelList.SelectedItem is ChannelItem item)
        {
            Play(item);
            e.Handled = true;
        }
    }

    private void Star_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.DataContext is ChannelItem item) ToggleFavorite(item);
        e.Handled = true;
    }

    private void FavButton_Click(object sender, RoutedEventArgs e)
    {
        if (_current != null) ToggleFavorite(_current);
    }

    private void ToggleFavorite(ChannelItem item)
    {
        item.IsFavorite = !item.IsFavorite;
        _favorites.RemoveAll(f => f.StreamId == item.Channel.StreamId);
        if (item.IsFavorite) _favorites.Add(new FavoriteRef { StreamId = item.Channel.StreamId, Name = item.Name });
        Store.SaveFavorites(_favorites);

        if (FavTab.IsChecked == true) RefreshView();
        if (item == _current) UpdateFavButton();
        StatusText.Text = $"{_all.Count} canais · {_favorites.Count} favoritos";
        ShowToast(item.IsFavorite ? $"★ {item.Name} nos favoritos" : $"{item.Name} saiu dos favoritos");
    }

    private void UpdateFavButton()
    {
        var fav = _current?.IsFavorite == true;
        FavStar.Text = fav ? "★" : "☆";
        FavLabel.Text = fav ? " Nos favoritos" : " Favorito";
    }

    // =====================================================================================
    // Ver
    // =====================================================================================

    private void PlayInitial()
    {
        if (_current != null || _all.Count == 0) return;
        var last = _state.LastStreamId == null ? null : _all.FirstOrDefault(i => i.Channel.StreamId == _state.LastStreamId);
        var pick = last ?? _viewList.FirstOrDefault() ?? _all.FirstOrDefault();
        if (pick != null) Play(pick);
    }

    private void Play(ChannelItem item)
    {
        if (_current != null) _current.IsPlaying = false;
        _current = item;
        item.IsPlaying = true;
        _inCatchup = false;
        _catchupProgramme = null;
        _failures = 0;
        _recovering = false;
        _playingSince = null;
        _caching = BaseCaching;
        _watching = true;
        _state.LastStreamId = item.Channel.StreamId;
        Store.SaveState(_state);

        if (_viewList.Contains(item))
        {
            ChannelList.SelectedItem = item;
            ChannelList.ScrollIntoView(item);
        }

        CatchupPanel.Visibility = Visibility.Collapsed;
        StartMedia(Xtream.LiveUrl(_account, item.Channel.StreamId));
        UpdateBanner();
        ShowControls();
        _ = LoadEpgAsync(item);
    }

    private void PlayCatchup(Programme p)
    {
        var source = _current?.ArchiveSource;
        if (_current == null || source == null) return;
        _inCatchup = true;
        _catchupProgramme = p;
        _recovering = false;
        _watching = false;
        CatchupPanel.Visibility = Visibility.Collapsed;
        StartMedia(Xtream.CatchupUrl(_account, source.StreamId, p));
        UpdateBanner();
        ShowControls();
    }

    /// <summary>
    /// Muda o que está a dar fora do fio da janela: o VLC pode demorar a largar o canal anterior,
    /// e a janela não deve congelar. Se se mudar várias vezes seguidas, só o último conta.
    /// </summary>
    private void StartMedia(string url)
    {
        var vlc = _vlc;
        var mp = _mp;
        if (vlc == null || mp == null) return;

        var version = Interlocked.Increment(ref _playVersion);
        ShowCenter("A carregar…");
        _loadingSince = DateTime.Now;
        _lastProgress = DateTime.Now;
        _lastTime = -1;
        // Depois de um encravamento junta mais vídeo de reserva antes de começar (como no Android).
        var caching = _inCatchup ? Math.Max(_caching, 3000) : _caching;
        _playChain = _playChain.ContinueWith(_ =>
        {
            if (Volatile.Read(ref _playVersion) != version) return;
            try
            {
                using var media = new Vlc.Media(vlc, new Uri(url),
                    ":http-user-agent=" + Xtream.UserAgent,
                    ":network-caching=" + caching,
                    ":http-reconnect");
                mp.Play(media);
            }
            catch (Exception ex)
            {
                Dispatcher.InvokeAsync(() => ShowCenter("Não foi possível abrir: " + ex.Message));
            }
        }, TaskScheduler.Default);
    }

    private void OnPlaying()
    {
        ShowCenter(null);
        _loadingSince = null;
        _playingSince ??= DateTime.Now;
        _lastProgress = DateTime.Now;
        if (_mp == null) return;
        _mp.Volume = _state.Volume;
        _mp.Mute = _state.Muted;
        PauseIcon.Text = "";
        ApplyPicture();
    }

    private void OnBuffering(float cache)
    {
        if (cache < 100f) _loadingSince ??= DateTime.Now;
        else
        {
            _loadingSince = null;
            _lastProgress = DateTime.Now;
        }
        if (cache < 100f && CenterMessage.Visibility != Visibility.Visible) ShowCenter("A carregar…");
        else if (cache >= 100f && CenterMessage.Text == "A carregar…") ShowCenter(null);
    }

    private void OnStreamProblem()
    {
        if (_inCatchup)
        {
            ShowCenter("Não foi possível abrir este programa.\nPode já não estar guardado no servidor.");
            return;
        }
        Recover("Sem sinal…");
    }

    private void OnEnded()
    {
        if (_inCatchup)
        {
            ShowCenter("Fim do programa.");
            ShowControls();
            return;
        }
        // Num canal em direto, "acabou" quer dizer que a ligação caiu.
        Recover("A ligação caiu…");
    }

    /// <summary>
    /// O único sítio onde o canal em direto volta a ligar sozinho. Pára o que está a dar, espera
    /// (2 s, 4 s, 6 s) e liga outra vez com mais vídeo de reserva. Se já há uma tentativa à espera,
    /// não junta outra. Ao fim de 3 seguidas desiste e diz porquê.
    /// </summary>
    private async void Recover(string reason)
    {
        var item = _current;
        var mp = _mp;
        if (item == null || mp == null || _inCatchup || _recovering) return;

        _failures++;
        _playingSince = null;
        if (_failures > MaxRecoveries)
        {
            _watching = false;
            _loadingSince = null;
            _ = Task.Run(() => { try { mp.Stop(); } catch { } });
            ShowCenter("Este canal não está a responder.\nCarrega no canal outra vez ou escolhe outro.");
            ShowControls();
            return;
        }

        _recovering = true;
        _watching = false;
        _loadingSince = null;
        var version = Interlocked.Increment(ref _playVersion); // anula um arranque ainda na fila
        _playChain = _playChain.ContinueWith(_ => { try { mp.Stop(); } catch { } }, TaskScheduler.Default);
        ShowCenter(reason + " a tentar outra vez");

        await Task.Delay(TimeSpan.FromSeconds(2 * _failures));
        if (!_recovering || version != _playVersion || _current != item || _inCatchup) return;
        _recovering = false;
        _watching = true;
        _caching = Math.Min(6000, _caching + 1500);
        StartMedia(Xtream.LiveUrl(_account, item.Channel.StreamId));
    }

    /// <summary>
    /// Chamado a cada segundo: se o canal em direto está «a carregar» há mais de 12 s, ou a imagem
    /// não anda há 15 s, pede para religar. Um minuto a dar bem apaga as falhas anteriores.
    /// </summary>
    private void WatchForStall()
    {
        if (!_watching || _inCatchup || _current == null || _mp == null) return;
        var now = DateTime.Now;

        var time = _mp.Time;
        if (time != _lastTime)
        {
            _lastTime = time;
            _lastProgress = now;
        }

        var state = _mp.State;
        var loadingTooLong = _loadingSince is { } since && now - since > StallLimit;
        var frozen = state == Vlc.VLCState.Playing && now - _lastProgress > FrozenLimit;
        if (loadingTooLong || frozen)
        {
            Recover("A emissão parou…");
            return;
        }
        if (_failures > 0 && _playingSince is { } ok && now - ok > StableAfter) _failures = 0;
    }

    private void Zap(int direction)
    {
        var list = _viewList.Count > 0 ? _viewList : _all;
        if (list.Count == 0) return;
        var index = _current == null ? -1 : list.IndexOf(_current);
        index = index < 0 ? 0 : (index + direction + list.Count) % list.Count;
        Play(list[index]);
    }

    // =====================================================================================
    // A dar agora / a seguir
    // =====================================================================================

    private async Task LoadEpgAsync(ChannelItem item)
    {
        _epgCts?.Cancel();
        var cts = _epgCts = new CancellationTokenSource();
        _epg = [];
        _epgFetched = DateTime.Now;
        ShowEpg();
        var list = await Xtream.ShortEpgAsync(_account, item.Channel.StreamId, 4);
        if (cts.IsCancellationRequested || _current != item) return;
        _epg = list;
        _epgFetched = DateTime.Now;
        ShowEpg();
    }

    private void ShowEpg()
    {
        if (_inCatchup && _catchupProgramme is { } p)
        {
            NowLabel.Text = "PARA TRÁS";
            NowTime.Text = $"{DayLabel(p.Start.LocalDateTime.Date)} {Hm(p.Start)}–{Hm(p.End)}";
            NowTitle.Text = p.Title;
            NowProgress.Visibility = Visibility.Collapsed;
            NextRow.Visibility = Visibility.Collapsed;
            return;
        }

        var now = DateTimeOffset.Now;
        var current = _epg.FirstOrDefault(x => x.Start <= now && x.End > now);
        var next = _epg.FirstOrDefault(x => x.Start >= (current?.End ?? now));
        NowLabel.Text = "AGORA";
        if (current != null)
        {
            NowTime.Text = $"{Hm(current.Start)}–{Hm(current.End)}";
            NowTitle.Text = current.Title;
            NowProgress.Value = Math.Clamp((now - current.Start) / (current.End - current.Start), 0, 1);
            NowProgress.Visibility = Visibility.Visible;
        }
        else
        {
            NowTime.Text = "";
            NowTitle.Text = _epg.Count == 0 && DateTime.Now - _epgFetched < TimeSpan.FromSeconds(3)
                ? "…"
                : "Sem informação do programa";
            NowProgress.Visibility = Visibility.Collapsed;
        }

        if (next != null)
        {
            NextTime.Text = Hm(next.Start);
            NextTitle.Text = next.Title;
            NextRow.Visibility = Visibility.Visible;
        }
        else
        {
            NextRow.Visibility = Visibility.Collapsed;
        }
    }

    private void Tick()
    {
        ClockText.Text = DateTime.Now.ToString("HH:mm");

        WatchForStall();

        if (!_inCatchup)
        {
            ShowEpg();
            // O programa acabou e a grelha não tem o seguinte: pede outra vez (no máximo 1x/minuto).
            var now = DateTimeOffset.Now;
            if (_current != null && _epg.Count > 0 && !_epg.Any(x => x.Start <= now && x.End > now) &&
                DateTime.Now - _epgFetched > TimeSpan.FromMinutes(1))
                _ = LoadEpgAsync(_current);
            return;
        }

        if (_mp == null || _seeking) return;
        var length = _mp.Length;
        if (length <= 0 && _catchupProgramme != null) length = (long)(_catchupProgramme.End - _catchupProgramme.Start).TotalMilliseconds;
        var time = Math.Max(0, _mp.Time);
        SeekSlider.Value = Math.Clamp(_mp.Position, 0f, 1f);
        SeekTime.Text = Duration(time);
        SeekLength.Text = Duration(length);
        PauseIcon.Text = _mp.IsPlaying ? "" : "";
    }

    // =====================================================================================
    // Ver para trás
    // =====================================================================================

    private void Catchup_Click(object sender, RoutedEventArgs e) => OpenCatchup();

    private void CatchupClose_Click(object sender, RoutedEventArgs e) => CatchupPanel.Visibility = Visibility.Collapsed;

    private async void OpenCatchup()
    {
        var channel = _current;
        var source = channel?.ArchiveSource;
        if (channel == null || source == null) return;

        CatchupPanel.Visibility = Visibility.Visible;
        CatchupChannelText.Text = source.StreamId == channel.Channel.StreamId
            ? channel.Name
            : $"{channel.Name} · gravado em {source.Name}";
        CatchupList.ItemsSource = null;
        CatchupEmpty.Text = "A carregar…";
        CatchupEmpty.Visibility = Visibility.Visible;

        var listing = await Xtream.ListingsAsync(_account, source.StreamId);
        if (_current != channel || CatchupPanel.Visibility != Visibility.Visible) return;

        var now = DateTimeOffset.Now;
        var oldest = now.AddDays(-(Math.Max(1, source.ArchiveDays) + 1));
        var past = listing.Where(p => p.End <= now && p.Start >= oldest).ToList();
        // Confia na marca de arquivo de cada programa quando o painel a dá; alguns nunca a dão.
        if (past.Any(p => p.HasArchive)) past = past.Where(p => p.HasArchive).ToList();

        var rows = new List<CatchupRow>();
        foreach (var day in past.OrderByDescending(p => p.Start).GroupBy(p => p.Start.LocalDateTime.Date))
        {
            rows.Add(new CatchupRow { IsHeader = true, Text = DayLabel(day.Key) });
            rows.AddRange(day.Select(p => new CatchupRow { Text = p.Title, Time = Hm(p.Start), Programme = p }));
        }

        if (rows.Count == 0)
        {
            CatchupEmpty.Text = "Ainda não há programas guardados neste canal para ver para trás.";
            return;
        }
        CatchupEmpty.Visibility = Visibility.Collapsed;
        CatchupList.ItemsSource = rows;
        CatchupList.SelectedIndex = 1;
        CatchupList.ScrollIntoView(rows[0]);
        _hideTimer.Stop();
    }

    private void CatchupList_Click(object sender, MouseButtonEventArgs e)
    {
        for (var d = e.OriginalSource as DependencyObject; d != null && d != CatchupList; d = UpOne(d))
        {
            if (d is ListBoxItem { DataContext: CatchupRow { Programme: { } p } })
            {
                PlayCatchup(p);
                return;
            }
        }
    }

    private void CatchupList_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Enter && CatchupList.SelectedItem is CatchupRow { Programme: { } p })
        {
            PlayCatchup(p);
            e.Handled = true;
        }
    }

    private void Live_Click(object sender, RoutedEventArgs e)
    {
        if (_current != null) Play(_current);
    }

    private void Pause_Click(object sender, RoutedEventArgs e) => TogglePause();

    private void TogglePause()
    {
        if (_mp == null || !_inCatchup) return;
        _mp.Pause();
        ShowControls();
    }

    private void Seek_MouseDown(object sender, MouseButtonEventArgs e) => _seeking = true;

    private void Seek_MouseUp(object sender, MouseButtonEventArgs e)
    {
        // Deixa o Slider acabar de mexer o valor antes de o ler.
        Dispatcher.InvokeAsync(() =>
        {
            if (_mp != null && _inCatchup) _mp.Position = (float)SeekSlider.Value;
            _seeking = false;
        }, DispatcherPriority.Input);
    }

    private void SeekBy(int seconds)
    {
        if (_mp == null || !_inCatchup) return;
        _mp.Time = Math.Max(0, _mp.Time + seconds * 1000L);
        ShowToast(seconds > 0 ? $"+{seconds} s" : $"{seconds} s");
        ShowControls();
    }

    // =====================================================================================
    // Imagem, som e ecrã inteiro
    // =====================================================================================

    private void Picture_Click(object sender, RoutedEventArgs e) => NextPicture();

    private void NextPicture()
    {
        _state.Picture = PictureModes.Next(_state.Picture);
        Store.SaveState(_state);
        PictureLabel.Text = " " + PictureModes.Label(_state.Picture);
        ApplyPicture();
        ShowToast("Imagem: " + PictureModes.Label(_state.Picture));
        ShowControls();
    }

    private void ApplyPicture()
    {
        if (_mp == null) return;
        try
        {
            uint w = 0, h = 0;
            _mp.Size(0, ref w, ref h);
            var mode = _state.Picture;
            if (mode == PictureMode.Auto)
                mode = PictureModes.AutoFills(Video.ActualWidth, Video.ActualHeight, w, h) ? PictureMode.Fill : PictureMode.Fit;

            switch (mode)
            {
                case PictureMode.Fill:
                    // Corta a imagem à forma da janela; depois de cortada, cabe e enche tudo.
                    var vw = (int)Math.Round(Video.ActualWidth);
                    var vh = (int)Math.Round(Video.ActualHeight);
                    _mp.AspectRatio = null;
                    _mp.CropGeometry = vw > 0 && vh > 0 ? $"{vw}:{vh}" : null;
                    break;
                case PictureMode.Ratio16x9:
                    _mp.CropGeometry = null;
                    _mp.AspectRatio = "16:9";
                    break;
                case PictureMode.Ratio4x3:
                    _mp.CropGeometry = null;
                    _mp.AspectRatio = "4:3";
                    break;
                default:
                    _mp.CropGeometry = null;
                    _mp.AspectRatio = null;
                    break;
            }
        }
        catch { /* sem vídeo ainda */ }
    }

    private void Video_SizeChanged(object sender, SizeChangedEventArgs e)
    {
        if (_state.Picture is PictureMode.Auto or PictureMode.Fill) ApplyPicture();
    }

    private void Volume_Changed(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        _state.Volume = (int)Math.Round(e.NewValue);
        if (_mp != null) _mp.Volume = _state.Volume;
        if (_state.Muted && e.NewValue > 0 && _ready) SetMute(false);
    }

    private void ChangeVolume(int delta)
    {
        VolumeSlider.Value = Math.Clamp(VolumeSlider.Value + delta, 0, 100);
        ShowToast($"Volume {(int)VolumeSlider.Value}");
    }

    private void Mute_Click(object sender, RoutedEventArgs e) => SetMute(!_state.Muted);

    private void SetMute(bool muted)
    {
        _state.Muted = muted;
        if (_mp != null) _mp.Mute = muted;
        MuteIcon.Text = muted ? "" : "";
        if (muted) ShowToast("Sem som");
    }

    private void Fullscreen_Click(object sender, RoutedEventArgs e) => ToggleFullscreen();

    private void ToggleFullscreen()
    {
        if (!_fullscreen)
        {
            _fullscreen = true;
            _prevState = WindowState;
            _prevStyle = WindowStyle;
            _prevResize = ResizeMode;
            SetListVisible(false);
            WindowStyle = WindowStyle.None;
            ResizeMode = ResizeMode.NoResize;
            // Para tapar também a barra de tarefas, a janela tem de voltar a maximizar já sem moldura.
            if (WindowState == WindowState.Maximized) WindowState = WindowState.Normal;
            WindowState = WindowState.Maximized;
            FullscreenIcon.Text = "";
        }
        else
        {
            _fullscreen = false;
            WindowStyle = _prevStyle;
            ResizeMode = _prevResize;
            WindowState = _prevState;
            SetListVisible(!_listHidden);
            FullscreenIcon.Text = "";
            Overlay.Cursor = null;
        }
        ShowControls();
    }

    private void ToggleList_Click(object sender, RoutedEventArgs e) => ToggleList();

    private void ToggleList()
    {
        var visible = SidePanel.Visibility != Visibility.Visible;
        if (!_fullscreen) _listHidden = !visible;
        SetListVisible(visible);
        if (visible) ChannelList.Focus();
    }

    private void SetListVisible(bool visible)
    {
        SidePanel.Visibility = visible ? Visibility.Visible : Visibility.Collapsed;
        SideColumn.Width = new GridLength(visible ? SideWidth : 0);
    }

    // =====================================================================================
    // Rato e teclado
    // =====================================================================================

    private void Overlay_MouseMove(object sender, MouseEventArgs e)
    {
        var p = e.GetPosition(Overlay);
        if (Math.Abs(p.X - _lastMouse.X) + Math.Abs(p.Y - _lastMouse.Y) < 3) return;
        _lastMouse = p;
        ShowControls();
    }

    private void Overlay_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ClickCount == 2) ToggleFullscreen();
        else ShowControls();
        // Depois de clicar no vídeo, as setas mudam de canal (e não andam na lista).
        if (!Overlay.Focus()) Keyboard.Focus(this);
    }

    private void Overlay_MouseWheel(object sender, MouseWheelEventArgs e)
    {
        ChangeVolume(e.Delta > 0 ? 5 : -5);
        ShowControls();
    }

    private void OnKey(object sender, KeyEventArgs e)
    {
        var focused = Keyboard.FocusedElement as DependencyObject;
        var inText = focused is TextBox;
        var inList = focused is Visual v && (ChannelList.IsAncestorOf(v) || CatchupList.IsAncestorOf(v) || v == ChannelList || v == CatchupList);

        switch (e.Key)
        {
            case Key.F11:
                ToggleFullscreen();
                e.Handled = true;
                return;
            case Key.Escape:
                if (CatchupPanel.Visibility == Visibility.Visible) CatchupPanel.Visibility = Visibility.Collapsed;
                else if (_fullscreen) ToggleFullscreen();
                else if (inText && SearchBox.Text.Length > 0) SearchBox.Text = "";
                e.Handled = true;
                return;
        }
        if (inText) return;

        var handled = true;
        switch (e.Key)
        {
            case Key.Up or Key.PageUp when !inList: Zap(-1); break;
            case Key.Down or Key.PageDown when !inList: Zap(1); break;
            case Key.Left when !inList && _inCatchup: SeekBy(-30); break;
            case Key.Right when !inList && _inCatchup: SeekBy(30); break;
            case Key.Space when _inCatchup: TogglePause(); break;
            case Key.F: ToggleFullscreen(); break;
            case Key.M: SetMute(!_state.Muted); break;
            case Key.Z: NextPicture(); break;
            case Key.L: ToggleList(); break;
            case Key.I: ShowControls(); break;
            case Key.Add or Key.OemPlus: ChangeVolume(5); break;
            case Key.Subtract or Key.OemMinus: ChangeVolume(-5); break;
            default: handled = false; break;
        }
        e.Handled = handled;
    }

    // =====================================================================================
    // Camada por cima do vídeo
    // =====================================================================================

    private void UpdateBanner()
    {
        if (_current == null) return;
        Title = "TV Livre — " + _current.Name;
        ChannelNumberText.Text = _current.NumberText;
        ChannelNameText.Text = _current.Name;
        CatchupButton.Visibility = _current.HasArchive ? Visibility.Visible : Visibility.Collapsed;
        LiveButton.Visibility = _inCatchup ? Visibility.Visible : Visibility.Collapsed;
        SeekRow.Visibility = _inCatchup ? Visibility.Visible : Visibility.Collapsed;
        UpdateFavButton();
        ShowEpg();
    }

    private void ZapUp_Click(object sender, RoutedEventArgs e) => Zap(-1);

    private void ZapDown_Click(object sender, RoutedEventArgs e) => Zap(1);

    private void ShowControls()
    {
        Banner.Visibility = Visibility.Visible;
        ZapButtons.Visibility = Visibility.Visible;
        Overlay.Cursor = null;
        _hideTimer.Stop();
        _hideTimer.Start();
    }

    private void HideControls()
    {
        if (CatchupPanel.Visibility == Visibility.Visible || Banner.IsMouseOver || ZapButtons.IsMouseOver || _seeking)
        {
            _hideTimer.Stop();
            _hideTimer.Start();
            return;
        }
        _hideTimer.Stop();
        Banner.Visibility = Visibility.Collapsed;
        ZapButtons.Visibility = Visibility.Collapsed;
        if (_fullscreen) Overlay.Cursor = Cursors.None;
    }

    private void ShowCenter(string? message)
    {
        CenterMessage.Text = message ?? "";
        CenterMessage.Visibility = message == null ? Visibility.Collapsed : Visibility.Visible;
    }

    private void ShowToast(string text)
    {
        ToastText.Text = text;
        Toast.Visibility = Visibility.Visible;
        _toastTimer.Stop();
        _toastTimer.Start();
    }

    // =====================================================================================
    // Conta e atualizações
    // =====================================================================================

    private async void Refresh_Click(object sender, RoutedEventArgs e) => await RefreshChannelsAsync();

    private void Menu_Click(object sender, RoutedEventArgs e)
    {
        var menu = new ContextMenu { PlacementTarget = MenuButton, Placement = PlacementMode.Bottom };
        var receive = new MenuItem { Header = "Receber a conta e os favoritos do telemóvel (código QR)…" };
        receive.Click += (_, _) => ReceiveFromPhone();
        menu.Items.Add(receive);
        var send = new MenuItem { Header = "Enviar a conta e os favoritos para o telemóvel (código QR)…" };
        send.Click += (_, _) => SendToPhone();
        menu.Items.Add(send);
        var change = new MenuItem { Header = "Mudar de conta (colar outro link M3U)…" };
        change.Click += (_, _) => ChangeAccount();
        menu.Items.Add(change);
        var refresh = new MenuItem { Header = "Atualizar a lista de canais" };
        refresh.Click += async (_, _) => await RefreshChannelsAsync();
        menu.Items.Add(refresh);
        menu.Items.Add(new Separator());
        menu.Items.Add(new MenuItem { Header = $"TV Livre para Windows {VersionText()}", IsEnabled = false });
        menu.Items.Add(new MenuItem { Header = "Teclas: ↑ ↓ canal · F ecrã inteiro · Z imagem · M som · L lista", IsEnabled = false });
        menu.IsOpen = true;
    }

    private async void ChangeAccount()
    {
        var setup = new SetupWindow { Owner = this };
        if (setup.ShowDialog() != true || setup.Result == null) return;
        await UseAccountAsync(setup.Result, Store.LoadState().Picture, newAccount: true);
    }

    private async void ReceiveFromPhone()
    {
        var pair = new PairWindow(PairMode.Receive) { Owner = this };
        if (pair.ShowDialog() != true || pair.Result == null) return;
        var same = SameAccount(pair.Result, _account);
        await UseAccountAsync(pair.Result, pair.ReceivedPicture ?? _state.Picture, newAccount: !same);
        ShowToast("Conta e favoritos do telemóvel recebidos");
    }

    private void SendToPhone()
    {
        var pair = new PairWindow(PairMode.Export,
            () => Transfer.ExportJson(_account, _favorites.Select(f => f.StreamId), _state.Picture)) { Owner = this };
        pair.ShowDialog();
    }

    /// <summary>Passa a usar a conta (e os favoritos e a imagem guardados com ela) e recarrega os canais.</summary>
    private async Task UseAccountAsync(Account account, PictureMode picture, bool newAccount)
    {
        _account = account;
        _favorites.Clear();
        _favorites.AddRange(Store.LoadFavorites());
        _state.Picture = picture;
        PictureLabel.Text = " " + PictureModes.Label(picture);
        ApplyPicture();
        if (newAccount)
        {
            if (_current != null) _current.IsPlaying = false;
            _current = null;
            _state.LastStreamId = null;
        }
        Store.SaveState(_state);
        if (_favorites.Count > 0) FavTab.IsChecked = true;
        await RefreshChannelsAsync();
    }

    private static bool SameAccount(Account a, Account b)
    {
        static string HostPort(string server) =>
            Uri.TryCreate(server, UriKind.Absolute, out var u) ? $"{u.Host.ToLowerInvariant()}:{u.Port}" : server.Trim().TrimEnd('/');
        return HostPort(a.Server) == HostPort(b.Server) && a.Username == b.Username;
    }

    private static string VersionText()
    {
        var v = typeof(MainWindow).Assembly.GetName().Version;
        return v == null ? "" : $"{v.Major}.{v.Minor}.{Math.Max(0, v.Build)}";
    }

    /// <summary>Vê no GitHub se há uma versão Windows mais nova (releases «windows-v…»).</summary>
    private async Task CheckForUpdateAsync()
    {
        try
        {
            using var http = new HttpClient { Timeout = TimeSpan.FromSeconds(15) };
            http.DefaultRequestHeaders.UserAgent.ParseAdd("TVLivre-Windows");
            var json = await http.GetStringAsync("https://api.github.com/repos/lffleal/tv-livre/releases?per_page=30");
            using var doc = JsonDocument.Parse(json);

            var own = typeof(MainWindow).Assembly.GetName().Version ?? new Version(0, 0);
            var current = new Version(own.Major, own.Minor, Math.Max(0, own.Build));
            Version? best = null;
            string? url = null;

            foreach (var release in doc.RootElement.EnumerateArray())
            {
                var tag = release.TryGetProperty("tag_name", out var t) ? t.GetString() ?? "" : "";
                if (!tag.StartsWith("windows-v", StringComparison.OrdinalIgnoreCase)) continue;
                if (release.TryGetProperty("draft", out var draft) && draft.ValueKind == JsonValueKind.True) continue;
                if (!Version.TryParse(tag["windows-v".Length..], out var parsed)) continue;
                var version = new Version(parsed.Major, parsed.Minor, Math.Max(0, parsed.Build));
                if (version <= current || (best != null && version <= best)) continue;

                best = version;
                url = release.TryGetProperty("html_url", out var html) ? html.GetString() : null;
                if (release.TryGetProperty("assets", out var assets))
                    foreach (var asset in assets.EnumerateArray())
                        if (asset.GetProperty("name").GetString()?.EndsWith("Setup.exe", StringComparison.OrdinalIgnoreCase) == true)
                            url = asset.GetProperty("browser_download_url").GetString();
            }

            if (best != null && url != null)
            {
                _updateUrl = url;
                UpdateButton.Content = $"Nova versão {best}";
                UpdateButton.Visibility = Visibility.Visible;
            }
        }
        catch { /* sem internet ou GitHub em baixo: fica para a próxima */ }
    }

    private void Update_Click(object sender, RoutedEventArgs e)
    {
        if (_updateUrl == null) return;
        try { Process.Start(new ProcessStartInfo(_updateUrl) { UseShellExecute = true }); } catch { }
    }

    // =====================================================================================
    // Pequenas ajudas
    // =====================================================================================

    private static DependencyObject? UpOne(DependencyObject d) =>
        d is Visual or System.Windows.Media.Media3D.Visual3D ? VisualTreeHelper.GetParent(d) : LogicalTreeHelper.GetParent(d);

    private static string Hm(DateTimeOffset t) => t.LocalDateTime.ToString("HH:mm");

    private static string DayLabel(DateTime day)
    {
        var today = DateTime.Today;
        if (day == today) return "Hoje";
        if (day == today.AddDays(-1)) return "Ontem";
        var text = day.ToString("dddd, d 'de' MMMM", Pt);
        return char.ToUpper(text[0], Pt) + text[1..];
    }

    private static string Duration(long ms)
    {
        if (ms <= 0) return "0:00";
        var t = TimeSpan.FromMilliseconds(ms);
        return t.TotalHours >= 1 ? t.ToString(@"h\:mm\:ss") : t.ToString(@"m\:ss");
    }
}
