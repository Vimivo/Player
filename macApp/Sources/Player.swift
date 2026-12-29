import SwiftUI
import AVKit
import UniformTypeIdentifiers

// The generated handle delegates every database operation to the Rust mutex.
extension FfiDatabase: @unchecked Sendable {}

@MainActor final class Playback: ObservableObject {
#if VIMIVO_LIBVLC
    let player = VLCPlayback()
#else
    let player = AVPlayer()
#endif
    private let queue = FfiPlayQueue()
    private let writer = DispatchQueue(label: "dev.vimivo.native.storage")
    private var db: FfiDatabase?
    private var end: NSObjectProtocol?
    private var failure: NSKeyValueObservation?
    private var periodic: Any?
    @Published var items = [String]()
    @Published var index = 0
    @Published var problem: String?
    @Published var shuffled = false
    @Published var repeatLabel = "Off"
    private var launched = false

    func start() {
        guard !launched else { return }
        launched = true
        let args = CommandLine.arguments.dropFirst()
        if args.contains("--volume=0") { player.isMuted = true }
        let files = args.filter { $0.hasPrefix("/") }.map { URL(fileURLWithPath: $0) }
#if VIMIVO_LIBVLC
        player.onEnd = { [weak self] in self?.move(true, completed: true) }
        player.onFailure = { [weak self] in self?.problem = "Playback failed. Check this local file or try another format." }
        player.onCheckpoint = { [weak self] in self?.checkpoint() }
#else
        periodic = player.addPeriodicTimeObserver(forInterval: CMTime(seconds: 10, preferredTimescale: 600), queue: .main) { [weak self] _ in
            Task { @MainActor in self?.checkpoint() }
        }
#endif
        let testing = ProcessInfo.processInfo.environment["VIMIVO_BENCHMARK"] == "1"
        do {
            if testing { db = try FfiDatabase.openInMemory() }
            else {
                let support = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true)
                let dir = support.appendingPathComponent("Vimivo Native Preview")
                try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
                db = try FfiDatabase.open(path: dir.appendingPathComponent("vimivo.db").path)
            }
            if files.isEmpty && items.isEmpty, let saved = try db?.loadQueue(), !saved.mediaIds.isEmpty {
                queue.replace(ids: saved.mediaIds, startIndex: UInt32(clamping: saved.currentIndex))
                load(autoplay: false)
            }
        } catch { problem = "Could not open the local playback history." }
        if !files.isEmpty { open(files) }
    }

    func open(_ urls: [URL]) {
        let ids = urls.filter(\.isFileURL).map(\.absoluteString)
        guard !ids.isEmpty else { return }
        checkpoint()
        queue.replace(ids: ids, startIndex: 0)
        load()
    }

    func choose() {
        let panel = NSOpenPanel()
        panel.allowedContentTypes = [.audio, .movie]
#if VIMIVO_LIBVLC
        panel.allowedContentTypes += ["mkv", "webm", "flac", "ogg", "ts"].compactMap { UTType(filenameExtension: $0) }
#endif
        panel.allowsMultipleSelection = true
        panel.begin { [weak self] result in
            if result == .OK { self?.open(panel.urls) }
        }
    }

    func checkpoint(completed: Bool = false) {
#if VIMIVO_LIBVLC
        guard let db, items.indices.contains(index) else { return }
        let seconds = player.position
#else
        guard let db, items.indices.contains(index), player.currentItem?.status == .readyToPlay else { return }
        let seconds = player.currentTime().seconds
#endif
        guard seconds.isFinite, seconds > 0 else { return }
        let id = items[index]
        writer.async {
            do {
                try db.savePosition(mediaId: id, positionMillis: Int64(seconds * 1000), completed: completed,
                                    updatedAtMillis: Int64(Date().timeIntervalSince1970 * 1000))
            } catch { NSLog("Vimivo could not save progress") }
        }
    }

    func finish() {
        checkpoint()
        writer.sync {}
#if VIMIVO_LIBVLC
        player.close()
#else
        if let periodic { player.removeTimeObserver(periodic) }
        periodic = nil
        if let end { NotificationCenter.default.removeObserver(end) }
        end = nil
        failure = nil
        player.pause()
#endif
    }

    func toggle() {
#if VIMIVO_LIBVLC
        player.toggle()
#else
        if player.timeControlStatus == .paused {
            if let item = player.currentItem, item.duration.isNumeric, player.currentTime() >= item.duration {
                player.seek(to: .zero)
            }
            player.play()
        } else { player.pause() }
#endif
    }

    func move(_ forward: Bool, completed: Bool = false) {
        checkpoint(completed: completed)
        guard (forward ? queue.next() : queue.previous()) != nil else { return }
        load(resume: !completed)
    }

    func select(_ row: Int) {
        checkpoint()
        if queue.jumpTo(index: UInt32(row)) { load() }
    }

    func shuffle() {
        shuffled = queue.toggleShuffle()
        syncOrder()
    }

    func cycle() {
        switch queue.cycleRepeat() {
        case .off: repeatLabel = "Off"
        case .all: repeatLabel = "All"
        case .one: repeatLabel = "One"
        }
    }

    private func syncOrder() {
        items = queue.getIds()
        index = Int(queue.getCurrentIndex())
        if let db {
            writer.async { [items, index] in
                do { try db.saveQueue(mediaIds: items, currentIndex: Int32(index)) }
                catch { NSLog("Vimivo could not save the queue") }
            }
        }
    }

    private func load(autoplay: Bool = true, resume: Bool = true) {
#if VIMIVO_LIBVLC
        player.clear()
#else
        if let end { NotificationCenter.default.removeObserver(end) }
        failure = nil
        player.replaceCurrentItem(with: nil)
#endif
        syncOrder()
        guard let id = queue.getCurrentId(), let url = URL(string: id), url.isFileURL,
              FileManager.default.isReadableFile(atPath: url.path) else {
            problem = "File unavailable. Select another track or open the file again."
            return
        }
        problem = nil
#if VIMIVO_LIBVLC
        let saved = resume ? try? db?.getResumeState(mediaId: id) : nil
        let offset = saved?.completed == false ? saved?.positionMillis ?? 0 : 0
        player.open(url, offset: offset, autoplay: autoplay)
#else
        let item = AVPlayerItem(url: url)
        failure = item.observe(\.status, options: [.new]) { [weak self] observed, _ in
            guard observed.status == .failed else { return }
            Task { @MainActor in
                if self?.player.currentItem === observed {
                    self?.problem = "This file could not play in AVKit. Try the standard Vimivo app for additional formats."
                }
            }
        }
        end = NotificationCenter.default.addObserver(forName: AVPlayerItem.didPlayToEndTimeNotification,
                                                      object: item, queue: .main) { [weak self] _ in
            Task { @MainActor in
                if self?.player.currentItem === item { self?.move(true, completed: true) }
            }
        }
        player.replaceCurrentItem(with: item)
        if resume, let saved = try? db?.getResumeState(mediaId: id), !saved.completed, saved.positionMillis > 0 {
            player.seek(to: CMTime(value: saved.positionMillis, timescale: 1000))
        }
        if autoplay { player.play() }
#endif
    }
}

#if !VIMIVO_LIBVLC
struct Surface: NSViewRepresentable {
    let player: AVPlayer
    func makeNSView(context: Context) -> AVPlayerView {
        let view = AVPlayerView()
        view.controlsStyle = .floating
        view.showsFullScreenToggleButton = true
        view.player = player
        if ProcessInfo.processInfo.environment["VIMIVO_NATIVE_TRACE"] == "1" {
            Task { @MainActor [weak view] in
                guard let item = player.currentItem,
                      let tracks = try? await item.asset.loadTracks(withMediaType: .video) else { return }
                let video = !tracks.isEmpty
                var prior = -1
                while let current = view, player.currentItem === item {
                    let seconds = player.currentTime().seconds
                    if seconds.isFinite, seconds > 0, player.timeControlStatus == .playing,
                       !video || current.isReadyForDisplay {
                        let ms = Int(seconds * 1000)
                        if ms > prior {
                            print("NATIVE_CLOCK", video ? "video" : "audio", ms)
                            fflush(stdout)
                            prior = ms
                        }
                    }
                    try? await Task.sleep(nanoseconds: 500_000_000)
                }
            }
        }
        if ProcessInfo.processInfo.environment["VIMIVO_NATIVE_SMOKE"] == "1" {
            Task { @MainActor [weak view] in
                for _ in 0..<200 {
                    try? await Task.sleep(nanoseconds: 100_000_000)
                    guard let view, let item = player.currentItem else { continue }
                    if item.status == .failed { exit(2) }
                    if player.currentTime().seconds > 0.5, item.status == .readyToPlay {
                        let video = try? await item.asset.loadTracks(withMediaType: .video)
                        guard let video, video.isEmpty || view.isReadyForDisplay else { continue }
                        player.pause()
                        let ok = await player.seek(to: CMTime(seconds: 1, preferredTimescale: 600),
                                                   toleranceBefore: .zero, toleranceAfter: .zero)
                        guard ok, abs(player.currentTime().seconds - 1) < 0.2 else { exit(3) }
                        player.play()
                        try? await Task.sleep(nanoseconds: 800_000_000)
                        guard player.currentTime().seconds > 1.2 else { exit(4) }
                        print("PASS", video.isEmpty ? "audio" : "video", "pause seek resume")
                        exit(0)
                    }
                }
                exit(5)
            }
        }
        return view
    }
    func updateNSView(_ view: AVPlayerView, context: Context) {}
}

#endif

@main struct VimivoNative: App {
    @StateObject private var model = Playback()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var showQueue = false

    var body: some Scene {
        Window("Vimivo Native", id: "player") {
            VStack(spacing: 0) {
#if !VIMIVO_LIBVLC
                if model.items.indices.contains(model.index) {
                    Text(URL(string: model.items[model.index])?.lastPathComponent ?? "Local media")
                        .font(.headline).lineLimit(1).truncationMode(.middle).padding(8)
                        .accessibilityAddTraits(.isHeader)
                }
#endif
                if let error = model.problem {
                    Text(error).foregroundStyle(.red).padding().accessibilityLabel("Playback error. " + error)
                }
                HStack(spacing: 0) {
                    if model.items.isEmpty {
                        VStack(spacing: 16) {
                            Image(systemName: "play.rectangle").font(.system(size: 54)).accessibilityHidden(true)
                            Text("Vimivo").font(.largeTitle.bold())
                            Button("Open audio or video…", action: model.choose).controlSize(.large)
                        }.frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else { Surface(player: model.player) }
                    if showQueue {
                        List(model.items.indices, id: \.self) { row in
                            let name = URL(string: model.items[row])?.lastPathComponent ?? "Missing file"
                            Button { model.select(row) } label: {
                                Label(name, systemImage: row == model.index ? "speaker.wave.2.fill" : "music.note")
                                    .lineLimit(2)
                            }.buttonStyle(.plain).accessibilityValue(row == model.index ? "Current item" : "")
                        }.frame(width: 240)
                    }
                }
                Divider()
#if VIMIVO_LIBVLC
                VLCTransport(player: model.player)
#endif
                HStack {
                    Button("Open…", action: model.choose).keyboardShortcut("o")
                    Spacer()
                    Group {
                        Button { model.move(false) } label: { Label("Previous", systemImage: "backward.fill") }
                            .keyboardShortcut(.leftArrow, modifiers: .command)
                        Button { model.toggle() } label: { Label("Play or pause", systemImage: "playpause.fill") }
                            .keyboardShortcut(.space, modifiers: [])
                        Button { model.move(true) } label: { Label("Next", systemImage: "forward.fill") }
                            .keyboardShortcut(.rightArrow, modifiers: .command)
                    }.labelStyle(.iconOnly).disabled(model.items.isEmpty)
                    Spacer()
                    Button(model.shuffled ? "Shuffle on" : "Shuffle", action: model.shuffle)
                    Button("Repeat " + model.repeatLabel, action: model.cycle)
                    Button(showQueue ? "Hide queue" : "Queue") {
                        withAnimation(reduceMotion ? nil : .easeOut(duration: 0.16)) { showQueue.toggle() }
                    }.keyboardShortcut("l")
                }.padding(12)
            }
            .frame(minWidth: 620, minHeight: 360)
            .onAppear { model.start() }
            .onDisappear { model.checkpoint(); model.player.pause() }
            .onOpenURL { model.open([$0]) }
            .onReceive(NotificationCenter.default.publisher(for: NSApplication.willTerminateNotification)) { _ in model.finish() }
        }.defaultSize(width: 960, height: 600)
#if VIMIVO_LIBVLC
        .commands { VLCMenus(model: model, player: model.player) }
#endif
    }
}
