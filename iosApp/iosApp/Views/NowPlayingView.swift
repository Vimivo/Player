import SwiftUI

public struct NowPlayingView: View {
    @ObservedObject public var engine: AVPlayerPlaybackEngine
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var scheme
    @State private var showRemaining = false
    @State private var scrubFraction: Double?
    @State private var showQueue = false
    @State private var showEqualizer = false
    @State private var showSleep = false
    @State private var isFavorite = false
    @State private var showLyrics = false
    @State private var importingLyrics = false
    @StateObject private var lyrics = LyricsModel()

    public init(engine: AVPlayerPlaybackEngine) {
        self.engine = engine
    }

    public var body: some View {
        GeometryReader { proxy in
            ZStack {
                LinearGradient(
                    colors: [Color.accentColor.opacity(0.28), Color(.systemBackground).opacity(0.94), Color(.systemBackground)],
                    startPoint: .top, endPoint: .bottom
                )
                .ignoresSafeArea()
                if proxy.size.width > proxy.size.height {
                    landscape(width: proxy.size.width, height: proxy.size.height)
                } else {
                    portrait(width: proxy.size.width, height: proxy.size.height)
                }
            }
        }
        .sheet(isPresented: $showQueue) { QueueView(engine: engine) }
        .sheet(isPresented: $showEqualizer) { EqualizerSheet(engine: engine) }
        .sheet(isPresented: $showSleep) { SleepTimerSheet(timer: engine.sleepTimer) }
        .fileImporter(isPresented: $importingLyrics, allowedContentTypes: [.plainText, .data]) { result in
            if case let .success(url) = result, let item = engine.state.currentItem { lyrics.load(from: url, for: item) }
        }
        .onAppear { refreshFavorite(); lyrics.refresh(for: engine.state.currentItem) }
        .onChange(of: engine.state.currentItem?.id) { _ in refreshFavorite(); lyrics.refresh(for: engine.state.currentItem) }
    }

    // MARK: Layouts

    private func portrait(width: CGFloat, height: CGFloat) -> some View {
        let artworkSize = max(1, min(320, width - 48, height * (height < 680 ? 0.36 : 0.42)))
        return VStack(spacing: 0) {
            header
            Spacer(minLength: 8)
            artwork(size: artworkSize)
            Spacer(minLength: 8)
            info.padding(.horizontal, 8)
            controlsDock.padding(.top, 8)
        }
        .padding(.horizontal, 12)
        .padding(.bottom, 12)
        .frame(maxWidth: 544)
    }

    private func landscape(width: CGFloat, height: CGFloat) -> some View {
        let artworkSize = max(1, min(320, width * 0.38, height - 58))
        return VStack(spacing: 0) {
            header
            HStack(spacing: 16) {
                artwork(size: artworkSize)
                ViewThatFits(in: .vertical) {
                    landscapeControls
                    ScrollView { landscapeControls }
                }
            }
            .frame(maxHeight: .infinity)
        }
        .padding(.horizontal, 16)
    }

    private var landscapeControls: some View {
        VStack(spacing: 8) {
            info
            controlsDock
        }
    }

    private var controlsDock: some View {
        VStack(spacing: 4) {
            scrubber
            transport
            Divider().padding(.horizontal, 8)
            shortcuts
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .modifier(PlaybackGlass())
    }

    // MARK: Pieces

    private var dismissButton: some View {
        Button(action: { dismiss() }) {
            Image(systemName: "chevron.down").font(.system(size: 18, weight: .bold)).foregroundColor(.primary)
                .frame(width: 44, height: 44)
        }
        .buttonStyle(PlaybackPressStyle())
        .accessibilityLabel("Close player")
    }

    private var header: some View {
        ZStack {
            Text("Now Playing")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(.secondary)
                .accessibilityAddTraits(.isHeader)
            HStack {
                dismissButton
                Spacer()
                speedMenu
            }
        }
        .frame(minHeight: 48)
    }

    @ViewBuilder private func artwork(size: CGFloat) -> some View {
        if showLyrics {
            LyricsPanel(
                lyrics: lyrics,
                positionMillis: engine.state.positionMillis,
                onSeek: { engine.seek(toMillis: $0) },
                onLoad: { importingLyrics = true }
            )
            .frame(width: size, height: size)
        } else if let current = engine.state.currentItem {
            ArtworkThumbnailView(uri: current.artworkUri, kind: current.kind, size: size)
                .clipShape(RoundedRectangle(cornerRadius: 24))
                .shadow(color: .black.opacity(0.16), radius: 12, y: 6)
        }
    }

    @ViewBuilder private var info: some View {
        if let current = engine.state.currentItem {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(current.title).font(.title2.weight(.bold)).lineLimit(1)
                        Text(current.artist ?? "Unknown artist").font(.subheadline).foregroundColor(.secondary).lineLimit(1)
                    }
                    Spacer()
                    Button(action: toggleFavorite) {
                        Image(systemName: isFavorite ? "heart.fill" : "heart")
                            .font(.system(size: 22))
                            .foregroundColor(isFavorite ? playbackAccent(scheme) : .primary)
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(isFavorite ? "Remove favorite" : "Add favorite")
                }
                if let format = formatText(for: current) { FormatBadge(text: format) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var scrubber: some View {
        let itemID = engine.state.currentItem?.id
        let duration = engine.state.durationMillis
        let position = scrubFraction.map { Int64($0 * Double(duration)) } ?? engine.state.positionMillis
        let durationLabel = duration <= 0 ? "—" : showRemaining
            ? "−" + formatClock(millis: max(0, duration - position))
            : formatClock(millis: duration)
        return VStack(spacing: 4) {
            WaveformSeekBar(
                progress: engine.state.progress,
                positionMillis: engine.state.positionMillis,
                durationMillis: engine.state.durationMillis,
                tint: playbackAccent(scheme),
                onScrub: { scrubFraction = $0 }
            ) { fraction in
                guard engine.state.currentItem?.id == itemID else { return }
                engine.seek(toMillis: Int64(fraction * Double(engine.state.durationMillis)))
            }
            .id(itemID)
            .onChange(of: itemID) { _ in scrubFraction = nil }
            HStack {
                Text(formatClock(millis: position))
                Spacer()
                Button {
                    showRemaining.toggle()
                } label: {
                    Text(durationLabel)
                        .frame(minWidth: 44, minHeight: 44, alignment: .trailing)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PlaybackPressStyle())
                .disabled(duration <= 0)
                .accessibilityLabel("Toggle remaining time")
                .accessibilityValue(durationLabel)
            }
            .font(.caption.monospacedDigit())
            .foregroundColor(.secondary)
        }
    }

    private var transport: some View {
        HStack(spacing: 4) {
            Button(action: engine.toggleShuffle) {
                Image(systemName: "shuffle").font(.system(size: 20))
                    .foregroundColor(engine.state.isShuffled ? playbackAccent(scheme) : .secondary).frame(width: 44, height: 44)
            }
            .accessibilityLabel(engine.state.isShuffled ? "Shuffle on" : "Shuffle off")
            Spacer(minLength: 0)
            Button(action: engine.playPrevious) {
                Image(systemName: "backward.fill").font(.system(size: 24)).foregroundColor(.primary).frame(width: 46, height: 46)
            }
            .accessibilityLabel("Previous track")
            Spacer(minLength: 0)
            MobilePlayButton(isPlaying: engine.state.status == .playing, action: engine.togglePlayPause)
            Spacer(minLength: 0)
            Button(action: engine.playNext) {
                Image(systemName: "forward.fill").font(.system(size: 24)).foregroundColor(.primary).frame(width: 46, height: 46)
            }
            .accessibilityLabel("Next track")
            Spacer(minLength: 0)
            Button(action: engine.cycleRepeatMode) {
                Image(systemName: engine.state.repeatMode.iconName).font(.system(size: 20))
                    .foregroundColor(engine.state.repeatMode != .off ? playbackAccent(scheme) : .secondary).frame(width: 44, height: 44)
            }
            .accessibilityLabel("Repeat mode: \(engine.state.repeatMode.rawValue)")
        }
    }

    private var shortcuts: some View {
        HStack(spacing: 0) {
            PlayerShortcut(
                systemImage: "list.bullet", title: "Queue",
                badge: engine.queue.count > 1 ? "\(engine.queue.count)" : nil
            ) { showQueue = true }
            .frame(maxWidth: .infinity)
            PlayerShortcut(systemImage: "text.quote", title: "Lyrics", active: showLyrics) { showLyrics.toggle() }
                .frame(maxWidth: .infinity)
            PlayerShortcut(systemImage: "slider.vertical.3", title: "Equalizer", active: engine.audioSettings.equalizerOn) { showEqualizer = true }
                .frame(maxWidth: .infinity)
            SleepShortcut(timer: engine.sleepTimer) { showSleep = true }
                .frame(maxWidth: .infinity)
        }
    }

    private var speedMenu: some View {
        Menu {
            ForEach(PlaybackPreferences.speedPresets.map(Double.init), id: \.self) { speed in
                Button(action: { engine.setPlaybackRate(Float(speed)) }) {
                    HStack {
                        Text(String(format: "%.2fx", speed))
                        if abs(Double(engine.state.playbackRate) - speed) < 0.01 { Image(systemName: "checkmark") }
                    }
                }
            }
        } label: {
            HStack(spacing: 4) {
                Image(systemName: "speedometer").font(.system(size: 15, weight: .semibold))
                Text(MediaFormatting.speed(engine.state.playbackRate)).font(.caption.weight(.semibold)).monospacedDigit()
            }
            .foregroundColor(.primary)
            .padding(.horizontal, 10)
            .frame(minHeight: 44)
            .background(Color(.secondarySystemBackground), in: Capsule())
            .contentShape(Capsule())
        }
        .accessibilityLabel("Playback speed \(String(format: "%.2fx", engine.state.playbackRate))")
    }

    // MARK: Helpers

    private func formatText(for item: MediaItem) -> String? {
        let ext = URL(string: item.uri)?.pathExtension.uppercased() ?? ""
        return ext.isEmpty ? nil : ext
    }

    private func refreshFavorite() {
        guard let id = engine.state.currentItem?.id else { isFavorite = false; return }
        isFavorite = IOSDatabase.shared.getFavorites().contains(id)
    }

    private func toggleFavorite() {
        guard let id = engine.state.currentItem?.id else { return }
        isFavorite.toggle()
        IOSDatabase.shared.setFavorite(mediaId: id, isFavorite: isFavorite)
    }
}


/// The Sleep shortcut, which shows the time left while a timer runs.
private struct SleepShortcut: View {
    @ObservedObject var timer: SleepTimerModel
    let action: () -> Void

    var body: some View {
        PlayerShortcut(
            systemImage: "moon.zzz",
            title: timer.remainingMillis.map { formatClock(millis: $0) } ?? (timer.stopsAfterTrack ? "After track" : "Sleep"),
            active: timer.isActive,
            action: action
        )
    }
}
