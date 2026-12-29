#if VIMIVO_LIBVLC
import SwiftUI

// libVLC 3 may synchronously dispatch to AppKit while shutting down a video output.
// Serialize player access away from the main thread and retain the view through release.
private final class VLCSession: @unchecked Sendable {
    let instance: OpaquePointer
    let player: OpaquePointer
    init?() {
        setenv("VLC_PLUGIN_PATH", "/Applications/VLC.app/Contents/MacOS/plugins", 1)
        guard let instance = vimivo_vlc_create() else { return nil }
        guard let player = libvlc_media_player_new(instance) else { libvlc_release(instance); return nil }
        self.instance = instance
        self.player = player
    }
    deinit {
        libvlc_media_player_release(player)
        libvlc_release(instance)
    }
}

@MainActor final class VLCPlayback: ObservableObject {
    private let worker = DispatchQueue(label: "dev.vimivo.libvlc")
    private var session = VLCSession()
    private var clock: Task<Void, Never>?
    private var generation = 0
    private var pending: (URL, Int64, Bool)?
    private var view: NSView?
    private var fitted = false
    private var dimensions = NSSize.zero
    private var ended = false
    private let trace = ProcessInfo.processInfo.environment["VIMIVO_NATIVE_TRACE"] == "1"
    var onEnd: (() -> Void)?
    var onFailure: (() -> Void)?
    var onCheckpoint: (() -> Void)?
    struct Track: Identifiable, Equatable {
        let id: Int32
        let name: String
    }
    @Published private(set) var audio = [Track]()
    @Published private(set) var subtitles = [Track]()
    @Published var position = 0.0
    @Published var duration = 0.0
    @Published var isMuted = false
    @Published var playing = false

    func attach(_ surface: NSView) {
        view = surface
        if let (url, offset, autoplay) = pending { open(url, offset: offset, autoplay: autoplay) }
    }

    func open(_ url: URL, offset: Int64, autoplay: Bool) {
        guard let session else { onFailure?(); return }
        guard let view else { pending = (url, offset, autoplay); return }
        pending = nil
        fitted = false
        ended = false
        dimensions = .zero
        view.window?.title = url.lastPathComponent
        let token = generation
        let muted = isMuted
        let drawable = UInt(bitPattern: Unmanaged.passUnretained(view).toOpaque())
        worker.async { [weak self] in
            guard let media = libvlc_media_new_path(session.instance, url.path) else {
                DispatchQueue.main.async { self?.fail(token) }
                return
            }
            defer { libvlc_media_release(media) }
            if !autoplay { libvlc_media_add_option(media, ":start-paused") }
            if offset > 0 { libvlc_media_add_option(media, ":start-time=\(Double(offset) / 1000)") }
            libvlc_media_player_set_nsobject(session.player, UnsafeMutableRawPointer(bitPattern: drawable))
            libvlc_media_player_set_media(session.player, media)
            if muted { libvlc_audio_set_mute(session.player, 1) }
            if libvlc_media_player_play(session.player) != 0 {
                DispatchQueue.main.async { self?.fail(token) }
            }
        }
        clock = Task { [weak self] in
            var ticks = 0
            while !Task.isCancelled {
                do { try await Task.sleep(nanoseconds: 500_000_000) } catch { return }
                guard let self, self.generation == token else { return }
                self.sample(token)
                ticks += 1
                if ticks % 20 == 0 && self.playing { self.onCheckpoint?() }
            }
        }
    }

    private func fail(_ token: Int) {
        guard generation == token else { return }
        clock?.cancel()
        playing = false
        onFailure?()
    }

    private func sample(_ token: Int) {
        guard let session else { return }
        worker.async { [weak self] in
            let player = session.player
            let state = libvlc_media_player_get_state(player)
            let time = libvlc_media_player_get_time(player)
            let length = libvlc_media_player_get_length(player)
            var width: UInt32 = 0, height: UInt32 = 0
            let video = libvlc_video_get_size(player, 0, &width, &height) == 0 && width > 0 && height > 0
            let size = NSSize(width: Int(width), height: Int(height))
            DispatchQueue.main.async {
                guard let self, token == self.generation else { return }
                if state == libvlc_Error { self.fail(token); return }
                if state == libvlc_Ended && !self.ended {
                    self.ended = true
                    self.playing = false
                    self.onEnd?()
                    return
                }
                let active = state == libvlc_Playing
                if self.playing != active {
                    self.playing = active
                    if active { self.refreshTracks(token) }
                }
                let seconds = Double(max(time, 0)) / 1000
                if self.position != seconds { self.position = seconds }
                if length > 0 && self.duration != Double(length) / 1000 { self.duration = Double(length) / 1000 }
                if video {
                    self.dimensions = size
                    if !self.fitted { self.fit() }
                }
                if self.trace && active && time > 0 {
                    print("NATIVE_CLOCK", video ? "video" : "audio", time)
                    fflush(stdout)
                }
            }
        }
    }

    func fit() {
        guard let view, let window = view.window, let screen = window.screen,
              !window.styleMask.contains(.fullScreen), dimensions.width > 0, view.bounds.height > 0 else { return }
        let area = screen.visibleFrame
        let extra = window.frame.height - view.bounds.height
        let scale = min(1 / screen.backingScaleFactor, area.width / dimensions.width,
                        (area.height - extra) / dimensions.height)
        let width = min(area.width, max(620, dimensions.width * scale))
        let height = min(area.height, max(360 + window.frame.height - (window.contentView?.bounds.height ?? 360),
                                          dimensions.height * scale + extra))
        window.setFrame(NSRect(x: area.midX - width/2, y: area.midY - height/2, width: width, height: height),
                        display: true)
        fitted = true
    }

    private func perform(_ action: @escaping (OpaquePointer) -> Void) {
        guard let session else { return }
        worker.async { action(session.player) }
    }
    private func refreshTracks(_ token: Int) {
        perform { [weak self] player in
            func tracks(_ head: UnsafeMutablePointer<libvlc_track_description_t>?) -> [Track] {
                guard let head else { return [] }
                defer { libvlc_track_description_list_release(head) }
                var result = [Track]()
                var next: UnsafeMutablePointer<libvlc_track_description_t>? = head
                while let current = next?.pointee {
                    let title = current.psz_name.map { String(cString: $0) } ?? "Track \(current.i_id)"
                    result.append(Track(id: current.i_id, name: title))
                    next = current.p_next
                }
                return result
            }
            let audio = tracks(libvlc_audio_get_track_description(player))
            let subtitles = tracks(libvlc_video_get_spu_description(player))
            DispatchQueue.main.async {
                guard let self, self.generation == token else { return }
                self.audio = audio
                self.subtitles = subtitles
            }
        }
    }
    func select(_ track: Track, subtitle: Bool) {
        perform { player in
            if subtitle { _ = libvlc_video_set_spu(player, track.id) }
            else { _ = libvlc_audio_set_track(player, track.id) }
        }
    }
    func rate(_ value: Float) { perform { _ = libvlc_media_player_set_rate($0, value) } }
    func toggle() {
        if ended { ended = false; perform { _ = libvlc_media_player_play($0) } }
        else { perform { libvlc_media_player_pause($0) } }
    }
    func pause() { perform { libvlc_media_player_set_pause($0, 1) } }
    func seek(_ seconds: Double) {
        let ms = Int64(min(duration, max(0, seconds)) * 1000)
        perform { libvlc_media_player_set_time($0, ms) }
    }
    func mute() {
        isMuted.toggle()
        let muted = isMuted
        perform { libvlc_audio_set_mute($0, muted ? 1 : 0) }
    }
    func clear() {
        generation += 1
        clock?.cancel()
        pending = nil
        audio = []
        subtitles = []
        position = 0
        duration = 0
        playing = false
        perform { libvlc_media_player_stop($0) }
    }
    func close() {
        clear()
        guard let session else { return }
        self.session = nil
        let surface = view
        view = nil
        worker.async {
            libvlc_media_player_set_nsobject(session.player, nil)
            DispatchQueue.main.async { _ = surface }
        }
    }
}

struct Surface: NSViewRepresentable {
    let player: VLCPlayback
    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        view.wantsLayer = true
        view.layer?.backgroundColor = NSColor.black.cgColor
        player.attach(view)
        return view
    }
    func updateNSView(_ view: NSView, context: Context) {}
}

struct VLCTransport: View {
    @ObservedObject var player: VLCPlayback
    @State private var scrub: Double?
    private func time(_ value: Double) -> String { String(format: "%d:%02d", Int(value) / 60, Int(value) % 60) }
    var body: some View {
        HStack {
            Text(time(scrub ?? player.position))
            Slider(value: Binding(get: { scrub ?? player.position }, set: { scrub = $0 }),
                   in: 0...max(1, player.duration), onEditingChanged: { editing in
                if !editing, let scrub { player.seek(scrub); self.scrub = nil }
            }).disabled(player.duration <= 0).accessibilityLabel("Playback position")
            Text(time(player.duration))
            Button(action: player.mute) {
                Label(player.isMuted ? "Unmute" : "Mute", systemImage: player.isMuted ? "speaker.slash" : "speaker.wave.2")
            }.labelStyle(.iconOnly)
        }.monospacedDigit().padding(.horizontal).padding(.top, 8)
    }
}

struct VLCMenus: Commands {
    let model: Playback
    @ObservedObject var player: VLCPlayback
    var body: some Commands {
        CommandGroup(replacing: .newItem) { Button("Open File…", action: model.choose).keyboardShortcut("o") }
        CommandMenu("Playback") {
            Button("Play or Pause", action: model.toggle).keyboardShortcut(.space, modifiers: [])
            Button("Back 10 Seconds") { model.player.seek(model.player.position - 10) }.keyboardShortcut(.leftArrow, modifiers: [])
            Button("Forward 10 Seconds") { model.player.seek(model.player.position + 10) }.keyboardShortcut(.rightArrow, modifiers: [])
            Divider()
            Menu("Speed") {
                ForEach([0.5, 0.75, 1, 1.25, 1.5, 2], id: \.self) { speed in
                    Button(String(format: "%g×", speed)) { player.rate(Float(speed)) }
                }
            }
            Button("Previous") { model.move(false) }
            Button("Next") { model.move(true) }
        }
        CommandMenu("Audio") {
            Button(player.isMuted ? "Unmute" : "Mute", action: player.mute).keyboardShortcut("m", modifiers: [.command, .shift])
            Divider()
            ForEach(player.audio) { track in
                Button(track.name) { player.select(track, subtitle: false) }
            }
        }
        CommandMenu("Subtitles") {
            if player.subtitles.isEmpty { Text("No subtitle tracks") }
            ForEach(player.subtitles) { track in
                Button(track.name) { player.select(track, subtitle: true) }
            }
        }
        CommandMenu("Video") {
            Button("Fit Window to Video", action: model.player.fit)
            Button("Toggle Full Screen") { NSApp.keyWindow?.toggleFullScreen(nil) }.keyboardShortcut("f", modifiers: [.command,.control])
        }
    }
}
#endif
