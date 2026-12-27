import SwiftUI
import AVKit
import VimivoCoreRust

/// Full-screen custom video player with MX-style gestures, matching the Android player.
public struct VideoPlayerView: View {
    @ObservedObject private var engine: AVPlayerPlaybackEngine
    @StateObject private var model: VideoPlayerModel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let onDismiss: () -> Void
    private let onListenAsAudio: () -> Void

    public init(engine: AVPlayerPlaybackEngine, onDismiss: @escaping () -> Void, onListenAsAudio: @escaping () -> Void = {}) {
        self.engine = engine
        self.onDismiss = onDismiss
        self.onListenAsAudio = onListenAsAudio
        _model = StateObject(wrappedValue: VideoPlayerModel(engine: engine))
    }

    private struct HideKey: Equatable {
        let visible: Bool
        let playing: Bool
        let locked: Bool
        let sheetOpen: Bool
        let gesture: Bool
        let tick: Int
    }

    public var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            videoLayer
            PlayerGestureSurface(model: model)
                .ignoresSafeArea()
                .accessibilityHidden(true)
            errorCard
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .padding(.top, 120)
            if let secondary = model.secondarySubtitleText {
                VStack {
                    Text(secondary)
                        .font(.system(size: model.subtitleFontSize * 0.9, weight: .semibold))
                        .foregroundColor(model.subtitleTextColor)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color.black.opacity(model.subtitleBgOpacity), in: RoundedRectangle(cornerRadius: 6, style: .continuous))
                        .shadow(color: model.subtitleOutline ? .black : .clear, radius: 2)
                        .padding(.horizontal, 24)
                        .padding(.top, model.controlsVisible && !model.locked ? 80 : 36)
                    Spacer()
                }
                .allowsHitTesting(false)
                .accessibilityLabel("Secondary subtitle: \(secondary)")
            }
            if let cue = model.subtitleText {
                VStack {
                    Spacer()
                    Text(cue)
                        .font(.system(size: model.subtitleFontSize, weight: .semibold))
                        .foregroundColor(model.subtitleTextColor)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color.black.opacity(model.subtitleBgOpacity), in: RoundedRectangle(cornerRadius: 6, style: .continuous))
                        .shadow(color: model.subtitleOutline ? .black : .clear, radius: 2)
                        .padding(.horizontal, 24)
                        .padding(.bottom, model.controlsVisible && !model.locked ? 120 : model.subtitleBottomMargin)
                }
                .allowsHitTesting(false)
                .accessibilityLabel("Subtitle: \(cue)")
            }
            if model.doubleTapSide != 0 {
                DoubleTapSeekIndicator(side: model.doubleTapSide, seconds: model.doubleTapSeconds)
                    .allowsHitTesting(false)
            }
            if model.nightModeDim > 0 {
                Color.black.opacity(model.nightModeDim)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }
            if model.kidsLocked {
                kidsLockOverlay
            } else if model.locked {
                lockOverlay
            } else if model.controlsVisible {
                VideoControls(engine: engine, model: model, onClose: close, onListenAsAudio: listenAsAudio)
                    .transition(.opacity)
            }
            if let feedback = model.feedback {
                VStack {
                    GestureFeedbackHud(feedback: feedback)
                        .padding(.top, 72)
                    Spacer()
                }
                .allowsHitTesting(false)
                .transition(.opacity)
            }
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.2), value: model.controlsVisible)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.15), value: model.feedback)
        .preferredColorScheme(.dark)
        .statusBarHidden(true)
        .persistentSystemOverlays(.hidden)
        .task(id: HideKey(
            visible: model.controlsVisible,
            playing: model.isPlaying,
            locked: model.locked,
            sheetOpen: model.sheet != nil || model.showQuickActions,
            gesture: model.gestureActive || model.timelineScrubbing,
            tick: model.interactionTick
        )) {
            guard model.controlsVisible, model.isPlaying, !model.locked, model.sheet == nil, !model.showQuickActions, !model.gestureActive, !model.timelineScrubbing else { return }
            try? await Task.sleep(nanoseconds: VideoPlayerModel.controlsTimeoutNanos)
            if !Task.isCancelled { model.controlsVisible = false }
        }
        .task(id: model.lockHintVisible) {
            guard model.lockHintVisible else { return }
            try? await Task.sleep(nanoseconds: VideoPlayerModel.controlsTimeoutNanos)
            if !Task.isCancelled { model.lockHintVisible = false }
        }
        .task(id: engine.state.currentItem?.id) {
            await model.loadMediaOptions()
        }
        .onAppear {
            UIApplication.shared.isIdleTimerDisabled = model.isPlaying
            model.startSubtitleRendering()
        }
        .onChange(of: engine.state.currentItem?.id) { id in
            // The queue finished (the engine stopped), so leave the player like MX does.
            if id == nil { close() }
        }
        .onChange(of: model.isPlaying) { playing in
            UIApplication.shared.isIdleTimerDisabled = playing
        }
        .onAppear {
            // Coming back from "listen as audio" brings the picture back.
            engine.setListeningAsAudio(false)
        }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            model.tearDown()
        }
        .sheet(item: $model.sheet) { sheet in
            PlayerSheetView(sheet: sheet, engine: engine, model: model)
                .presentationDetents(sheet == .options || sheet == .queue ? [.medium, .large] : [.medium])
                .presentationDragIndicator(.visible)
                .preferredColorScheme(.dark)
        }
    }

    @ViewBuilder
    private var videoLayer: some View {
        if engine.usingMpv {
            mpvLayer
        } else {
            systemLayer
        }
    }

    /// Matroska, AVI and the rest: libmpv draws the picture and its own subtitles.
    private var mpvLayer: some View {
        MpvVideoSurface(backend: engine.mpv)
            .scaleEffect(model.zoom)
            .modifier(VideoTurn(rotation: model.videoRotation, videoSize: engine.mpv.videoSize))
            .ignoresSafeArea()
            .accessibilityLabel(engine.state.currentItem?.title ?? "Video")
            .onAppear { applyMpvPicture() }
            .onChange(of: model.aspect) { _ in applyMpvPicture() }
            .onChange(of: engine.pictureSettings) { _ in applyMpvPicture() }
    }

    private func applyMpvPicture() {
        let mode: MpvAspectMode
        switch model.aspect {
        case .fit: mode = .fit
        case .crop: mode = .crop
        case .stretch: mode = .stretch
        case .ratio16x9: mode = .sixteenNine
        case .ratio4x3: mode = .fourThree
        }
        engine.mpv.setAspect(mode)
        let p = engine.pictureSettings
        engine.mpv.setPicture(brightness: p.brightness, contrast: p.contrast, saturation: p.saturation, gamma: p.gamma, hue: p.hue)
    }

    @ViewBuilder
    private var systemLayer: some View {
        let layer = PlayerLayerView(player: engine.player, gravity: model.aspect.gravity, model: model)
        Group {
            if let ratio = model.aspect.frameRatio {
                layer.aspectRatio(ratio, contentMode: .fit)
            } else {
                layer
            }
        }
        .scaleEffect(model.zoom)
        .modifier(VideoTurn(rotation: model.videoRotation, videoSize: engine.player.currentItem?.presentationSize ?? .zero))
        .ignoresSafeArea()
        .accessibilityLabel(engine.state.currentItem?.title ?? "Video")
    }

    @ViewBuilder
    private var errorCard: some View {
        if engine.state.status == .error {
            VStack(spacing: 6) {
                Image(systemName: "exclamationmark.triangle.fill")
                    .font(.title2)
                Text("Can't play this video")
                    .font(.headline)
                Text(engine.state.errorMessage ?? "The file could not be opened.")
                    .font(.subheadline)
                    .foregroundColor(.white.opacity(0.72))
                    .multilineTextAlignment(.center)
            }
            .foregroundColor(.white)
            .padding(20)
            .frame(maxWidth: 420)
            .background(Color(white: 0.13).opacity(0.9), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .padding(32)
        }
    }

    private var kidsLockOverlay: some View {
        ZStack {
            ForEach(model.kidParticles) { particle in
                Image(systemName: particle.symbol)
                    .font(.system(size: 36))
                    .foregroundColor(particle.color)
                    .position(particle.point)
            }
            VStack {
                HStack {
                    Button {
                        model.kidsLocked = false
                        model.controlsVisible = true
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "lock.shield.fill")
                            Text("Kids Lock (Tap to unlock)")
                                .font(.caption.weight(.semibold))
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(Color.white.opacity(0.25), in: Capsule())
                        .foregroundColor(.white)
                    }
                    Spacer()
                }
                .padding(.top, 48)
                .padding(.leading, 24)
                Spacer()
            }
        }
    }

    private var lockOverlay: some View {
        HStack {
            if model.lockHintVisible {
                Button(action: model.unlockControls) {
                    Label("Tap to unlock", systemImage: "lock.open.fill")
                        .font(.subheadline.weight(.semibold))
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .background(Color.white.opacity(0.18), in: Capsule())
                        .foregroundColor(.white)
                }
                .padding(24)
                .transition(.opacity)
            }
            Spacer()
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.2), value: model.lockHintVisible)
    }

    private func close() {
        model.tearDown()
        onDismiss()
    }

    private func listenAsAudio() {
        engine.setListeningAsAudio(true)
        model.tearDown()
        onListenAsAudio()
    }
}

// MARK: - Controls

private struct VideoControls: View {
    @ObservedObject var engine: AVPlayerPlaybackEngine
    @ObservedObject var model: VideoPlayerModel
    let onClose: () -> Void
    let onListenAsAudio: () -> Void

    private var hasPrevious: Bool { engine.queue.count > 1 && engine.currentIndex > 0 }
    private var hasNext: Bool { engine.queue.count > 1 && engine.currentIndex < engine.queue.count - 1 }

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                LinearGradient(colors: [.black.opacity(0.72), .clear], startPoint: .top, endPoint: .bottom)
                    .frame(height: 160)
                Spacer()
                LinearGradient(colors: [.clear, .black.opacity(0.78)], startPoint: .top, endPoint: .bottom)
                    .frame(height: 200)
            }
            .ignoresSafeArea()
            .allowsHitTesting(false)

            VStack(spacing: 0) {
                topBar
                Spacer()
                bottomBar
            }

            centerTransport
        }
    }

    private var subtitle: String? {
        var parts: [String] = []
        if engine.queue.count > 1 {
            parts.append("\(engine.currentIndex + 1) of \(engine.queue.count)")
        }
        if let width = engine.state.videoWidth, let height = engine.state.videoHeight, width > 0, height > 0 {
            parts.append(MediaFormatting.resolutionLabel(width: width, height: height))
        }
        return parts.isEmpty ? nil : parts.joined(separator: "  ·  ")
    }

    private var topBar: some View {
        HStack(spacing: 4) {
            PlayerIconButton(systemName: "chevron.left", label: "Close video", action: onClose)
            VStack(alignment: .leading, spacing: 2) {
                Text(engine.state.currentItem?.title ?? "")
                    .font(.headline)
                    .foregroundColor(.white)
                    .lineLimit(1)
                if let subtitle {
                    Text(subtitle).font(.caption.monospacedDigit()).foregroundColor(.white.opacity(0.75)).lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            PlayerIconButton(systemName: "captions.bubble", label: "Subtitles") { open(.subtitles) }
            Button {
                model.touch()
                model.showQuickActions = true
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PlaybackPressStyle())
            .accessibilityLabel("Video options")
            .confirmationDialog("Video actions", isPresented: $model.showQuickActions) {
                Button { open(.options) } label: { Label("Playback settings", systemImage: "slider.horizontal.3") }
                if engine.queue.count > 1 {
                    Button { open(.queue) } label: { Label("Next up", systemImage: "list.bullet") }
                }
                Button { open(.audio) } label: { Label("Audio track", systemImage: "waveform") }
                Button { open(.decoder) } label: { Label("Decoder · \(model.decoderMode.chipLabel)", systemImage: "cpu") }
                Button { open(.tools) } label: { Label("Video tools", systemImage: "square.grid.2x2") }
                if model.pipController != nil {
                    Button {
                        model.touch()
                        model.togglePictureInPicture()
                    } label: { Label("Picture in picture", systemImage: "pip.enter") }
                }
                Button {
                    model.touch()
                    model.toggleRotation(scene: activeScene)
                } label: { Label("Rotate orientation", systemImage: "rotate.right") }
                Button {
                    model.touch()
                    model.rotateVideo()
                } label: { Label("Rotate video · \(model.videoRotation.label)", systemImage: "crop.rotate") }
                Button { open(.sleep) } label: { Label("Sleep timer", systemImage: "moon.zzz.fill") }
                Button(action: onListenAsAudio) { Label("Listen as audio", systemImage: "headphones") }
            }
        }
        .padding(.horizontal, 8)
        .padding(.top, 4)
    }

    private var centerTransport: some View {
        HStack(spacing: 10) {
            PlayerIconButton(systemName: "backward.end.fill", label: "Previous", size: 26, enabled: hasPrevious) {
                model.touch()
                engine.playPrevious()
            }
            PlayerIconButton(systemName: "gobackward.10", label: "Back 10 seconds", size: 28) {
                model.touch()
                model.skip(seconds: -VideoPlayerModel.skipSeconds)
            }
            MobilePlayButton(isPlaying: model.isPlaying, onVideo: true) {
                model.touch()
                engine.togglePlayPause()
            }
            PlayerIconButton(systemName: "goforward.10", label: "Forward 10 seconds", size: 28) {
                model.touch()
                model.skip(seconds: VideoPlayerModel.skipSeconds)
            }
            PlayerIconButton(systemName: "forward.end.fill", label: "Next", size: 26, enabled: hasNext) {
                model.touch()
                engine.playNext()
            }
        }
    }

    private var bottomBar: some View {
        VStack(spacing: 0) {
            VideoSeekBar(engine: engine, model: model)
            HStack(spacing: 6) {
                PlayerIconButton(systemName: "lock.fill", label: "Lock screen controls", size: 18, action: model.lockControls)
                Spacer(minLength: 4)
                PlayerPill(
                    systemName: "speedometer",
                    text: MediaFormatting.speed(engine.state.playbackRate),
                    label: "Playback speed \(MediaFormatting.speed(engine.state.playbackRate))"
                ) { open(.speed) }
                PlayerPill(systemName: "aspectratio", text: model.aspect.shortLabel, label: "Aspect ratio \(model.aspect.label)") {
                    model.touch()
                    model.cycleAspect()
                }
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 4)
        .modifier(PlaybackGlass(onVideo: true))
        .padding(.horizontal, 12)
        .padding(.bottom, 6)
    }

    private var activeScene: UIWindowScene? {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
    }

    private func open(_ sheet: PlayerSheet) {
        model.touch()
        model.sheet = sheet
    }
}

private struct VideoSeekBar: View {
    @ObservedObject var engine: AVPlayerPlaybackEngine
    @ObservedObject var model: VideoPlayerModel
    @State private var scrubFraction: Double?

    var body: some View {
        let state = engine.state
        let duration = max(state.durationMillis, 0)
        let position = scrubFraction.map { Int64($0 * Double(duration)) } ?? min(state.positionMillis, duration)
        HStack(spacing: 6) {
            Text(MediaFormatting.clock(millis: position))
            WaveformSeekBar(
                progress: state.progress,
                positionMillis: state.positionMillis,
                durationMillis: duration,
                bufferedProgress: duration > 0 ? Double(state.bufferedMillis) / Double(duration) : 0,
                tint: .white,
                trackColor: .white,
                accessibilityTitle: "Video playback seekbar",
                onScrub: { fraction in
                    scrubFraction = fraction
                    model.setTimelineScrubbing(fraction != nil)
                    if let fraction { model.loadSeekThumbnail(at: Int64(fraction * Double(duration))) }
                },
                onCommit: { fraction in
                    model.touch()
                    engine.seek(toMillis: Int64(fraction * Double(duration)))
                }
            )
            .overlay(alignment: .top) {
                if let thumb = model.seekThumbnail, scrubFraction != nil {
                    Image(uiImage: thumb)
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                        .frame(width: 136, height: 76)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                        .offset(y: -80)
                        .allowsHitTesting(false)
                        .accessibilityHidden(true)
                }
            }
            Button {
                model.touch()
                model.showRemaining.toggle()
            } label: {
                Text(model.showRemaining
                     ? "−" + MediaFormatting.clock(millis: duration - position)
                     : MediaFormatting.clock(millis: duration))
                    .frame(minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PlaybackPressStyle())
            .accessibilityLabel("Toggle remaining time")
        }
        .font(.caption.monospacedDigit())
        .foregroundColor(.white)
        .onDisappear { model.setTimelineScrubbing(false) }
    }
}

private struct PlayerIconButton: View {
    let systemName: String
    let label: String
    var size: CGFloat = 20
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemName)
                .font(.system(size: size, weight: .semibold))
                .foregroundColor(.white.opacity(enabled ? 1 : 0.35))
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(PlaybackPressStyle())
        .disabled(!enabled)
        .accessibilityLabel(label)
    }
}

private struct PlayerPill: View {
    let systemName: String
    let text: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: systemName).font(.system(size: 14, weight: .semibold))
                Text(text).font(.subheadline.weight(.semibold)).monospacedDigit().lineLimit(1)
            }
            .fixedSize()
            .foregroundColor(.white)
            .padding(.horizontal, 12)
            .frame(minHeight: 44)
            .background(Color.white.opacity(0.14), in: Capsule())
        }
        .buttonStyle(PlaybackPressStyle())
        .accessibilityLabel(label)
    }
}

// MARK: - Gesture feedback

private struct GestureFeedbackHud: View {
    let feedback: GestureFeedback

    var body: some View {
        content
            .foregroundColor(.white)
            .background(Color.black.opacity(0.85), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .stroke(Color.white.opacity(0.15), lineWidth: 1)
            )
            .shadow(color: .black.opacity(0.4), radius: 12)
            .accessibilityElement(children: .combine)
    }

    @ViewBuilder
    private var content: some View {
        switch feedback {
        case let .seek(target, delta, duration):
            VStack(spacing: 6) {
                Text(MediaFormatting.clock(millis: target))
                    .font(.system(size: 30, weight: .bold))
                    .monospacedDigit()
                HStack(spacing: 6) {
                    Text((delta >= 0 ? "+" : "−") + MediaFormatting.clock(millis: abs(delta)))
                        .font(.caption.weight(.bold))
                        .monospacedDigit()
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(
                            delta >= 0 ? Color(red: 0.02, green: 0.31, blue: 0.23) : Color(red: 0.27, green: 0.10, blue: 0.01),
                            in: RoundedRectangle(cornerRadius: 4, style: .continuous)
                        )
                        .foregroundColor(delta >= 0 ? Color(red: 0.20, green: 0.83, blue: 0.60) : Color(red: 0.96, green: 0.62, blue: 0.04))
                    Text("·  " + MediaFormatting.clock(millis: duration))
                        .font(.subheadline.weight(.medium))
                        .monospacedDigit()
                        .foregroundColor(.white.opacity(0.65))
                }
            }
            .padding(.horizontal, 28)
            .padding(.vertical, 16)
        case let .level(icon, label, fraction):
            let isVolume = label.starts(with: "Volume")
            let isBoost = isVolume && fraction > 0.5
            let activeColor = isBoost ? Color(red: 0.96, green: 0.62, blue: 0.04) : Color(red: 0.22, green: 0.74, blue: 0.97)
            VStack(spacing: 10) {
                Image(systemName: icon)
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundColor(activeColor)
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.20))
                        Capsule().fill(activeColor).frame(width: geo.size.width * CGFloat(min(max(fraction, 0), 1)))
                    }
                }
                .frame(height: 5)
                HStack(spacing: 4) {
                    Text(label)
                        .font(.subheadline.weight(.semibold))
                        .monospacedDigit()
                    if isBoost {
                        Text("BOOST")
                            .font(.system(size: 9, weight: .bold))
                            .padding(.horizontal, 4)
                            .padding(.vertical, 1)
                            .background(Color(red: 0.27, green: 0.10, blue: 0.01), in: RoundedRectangle(cornerRadius: 3))
                            .foregroundColor(Color(red: 0.96, green: 0.62, blue: 0.04))
                    }
                }
            }
            .frame(width: 170)
            .padding(.horizontal, 24)
            .padding(.vertical, 18)
        case let .message(icon, text):
            HStack(spacing: 8) {
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(Color(red: 0.22, green: 0.74, blue: 0.97))
                }
                Text(text).font(.subheadline.weight(.semibold))
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 14)
        }
    }
}

private struct DoubleTapSeekIndicator: View {
    let side: Int
    let seconds: Int

    var body: some View {
        let forward = side > 0
        let accentColor = forward ? Color(red: 0.22, green: 0.74, blue: 0.97) : Color(red: 0.96, green: 0.62, blue: 0.04)
        GeometryReader { geo in
            HStack(spacing: 0) {
                if forward { Spacer(minLength: 0) }
                VStack(spacing: 4) {
                    Image(systemName: forward ? "forward.fill" : "backward.fill")
                        .font(.system(size: 34, weight: .bold))
                        .foregroundColor(accentColor)
                    Text("\(forward ? "+" : "−")\(seconds) s")
                        .font(.headline.weight(.bold))
                        .monospacedDigit()
                        .foregroundColor(.white)
                }
                .frame(width: geo.size.width * 0.36, height: geo.size.height)
                .background(
                    UnevenCapsule(leading: !forward)
                        .fill(accentColor.opacity(0.12))
                )
                if !forward { Spacer(minLength: 0) }
            }
        }
        .ignoresSafeArea()
        .accessibilityLabel("\(forward ? "Forward" : "Back") \(seconds) seconds")
    }
}

/// Half-capsule whose round side faces the screen centre.
private struct UnevenCapsule: Shape {
    /// True when the shape sits on the leading edge (round side on the right).
    let leading: Bool

    func path(in rect: CGRect) -> Path {
        // The quad control sits one curve-width outside, so the bulge peaks exactly at the edge.
        let curve = rect.width * 0.5
        var path = Path()
        if leading {
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.maxX - curve, y: rect.minY))
            path.addQuadCurve(to: CGPoint(x: rect.maxX - curve, y: rect.maxY), control: CGPoint(x: rect.maxX + curve, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
        } else {
            path.move(to: CGPoint(x: rect.maxX, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.minX + curve, y: rect.minY))
            path.addQuadCurve(to: CGPoint(x: rect.minX + curve, y: rect.maxY), control: CGPoint(x: rect.minX - curve, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
        }
        path.closeSubpath()
        return path
    }
}

/// Turns the picture by the chosen quarter turns and scales it so the whole turned picture stays on screen.
private struct VideoTurn: ViewModifier {
    let rotation: VideoRotation
    let videoSize: CGSize

    func body(content: Content) -> some View {
        GeometryReader { proxy in
            let aspect: Float = videoSize.width > 0 && videoSize.height > 0 ? Float(videoSize.width / videoSize.height) : 16.0 / 9.0
            let scale = CGFloat(rotation.fitScale(containerWidth: Float(proxy.size.width), containerHeight: Float(proxy.size.height), videoAspect: aspect))
            content
                .frame(width: proxy.size.width, height: proxy.size.height)
                .scaleEffect(scale)
                .rotationEffect(.degrees(Double(rotation.degrees)))
                .animation(.easeInOut(duration: 0.25), value: rotation.degrees)
        }
    }
}
