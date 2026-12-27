import LocalAuthentication
import SwiftUI
import UniformTypeIdentifiers
import VimivoCoreRust
import AVKit
import Network
import CoreImage.CIFilterBuiltins

func formatClock(millis: Int64) -> String {
    let total = Int(max(0, millis) / 1000)
    let hours = total / 3600, minutes = total % 3600 / 60, seconds = total % 60
    return hours > 0 ? String(format: "%d:%02d:%02d", hours, minutes, seconds) : String(format: "%d:%02d", minutes, seconds)
}

/// Keeps pointer geometry aligned with the drawn track and thumb in either layout direction.
enum PlaybackScrubGeometry {
    static let inset: CGFloat = 9

    static func fraction(at x: CGFloat, width: CGFloat, rightToLeft: Bool) -> Double {
        guard width > 2 * inset, x.isFinite else { return 0 }
        let fraction = min(1, max(0, (x - inset) / (width - 2 * inset)))
        return Double(rightToLeft ? 1 - fraction : fraction)
    }

    static func x(at fraction: Double, width: CGFloat, rightToLeft: Bool) -> CGFloat {
        let start = min(inset, width / 2)
        let normalized = CGFloat(fraction.isFinite ? min(1, max(0, fraction)) : 0)
        return start + max(0, width - 2 * start) * (rightToLeft ? 1 - normalized : normalized)
    }
}

struct WaveformSeekBar: View {
    let progress: Double
    var peaks: [Float]? = nil
    let positionMillis: Int64
    let durationMillis: Int64
    var bufferedProgress: Double = 0
    var tint: Color = .accentColor
    var trackColor: Color = .primary
    var accessibilityTitle = "Playback progress"
    var onScrub: (Double?) -> Void = { _ in }
    let onCommit: (Double) -> Void
    @Environment(\.layoutDirection) private var layoutDirection
    @GestureState private var dragProgress: Double?

    var body: some View {
        let shown = dragProgress ?? progress
        let rightToLeft = layoutDirection == .rightToLeft
        GeometryReader { proxy in
            Canvas { context, size in
                drawLine(shown: shown, rightToLeft: rightToLeft, in: &context, size: size)
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .updating($dragProgress) { event, value, _ in
                        guard durationMillis > 0 else { return }
                        value = PlaybackScrubGeometry.fraction(at: event.location.x, width: proxy.size.width, rightToLeft: rightToLeft)
                    }
                    .onEnded { event in
                        guard durationMillis > 0 else { return }
                        onCommit(PlaybackScrubGeometry.fraction(at: event.location.x, width: proxy.size.width, rightToLeft: rightToLeft))
                    }
            )
        }
        .frame(height: 44)
        .disabled(durationMillis <= 0)
        .onChange(of: dragProgress, perform: onScrub)
        .accessibilityElement()
        .accessibilityLabel(accessibilityTitle)
        .accessibilityValue("\(formatClock(millis: dragProgress.map { Int64($0 * Double(durationMillis)) } ?? positionMillis)) of \(formatClock(millis: durationMillis))")
        .accessibilityAdjustableAction { direction in
            guard durationMillis > 0 else { return }
            let step = min(1, 10_000 / Double(durationMillis))
            switch direction {
            case .increment: onCommit(min(1, progress + step))
            case .decrement: onCommit(max(0, progress - step))
            @unknown default: break
            }
        }
    }

    private func drawLine(shown: Double, rightToLeft: Bool, in context: inout GraphicsContext, size: CGSize) {
        let y = size.height / 2
        let start = PlaybackScrubGeometry.x(at: 0, width: size.width, rightToLeft: rightToLeft)
        func span(to fraction: Double, color: Color) {
            let end = PlaybackScrubGeometry.x(at: fraction, width: size.width, rightToLeft: rightToLeft)
            let rect = CGRect(x: min(start, end), y: y - 2, width: abs(end - start), height: 4)
            context.fill(Path(roundedRect: rect, cornerRadius: 2), with: .color(color))
        }
        span(to: 1, color: trackColor.opacity(0.22))
        span(to: bufferedProgress, color: trackColor.opacity(0.40))
        span(to: shown, color: tint)
        let x = PlaybackScrubGeometry.x(at: shown, width: size.width, rightToLeft: rightToLeft)
        let radius: CGFloat = dragProgress == nil ? 6 : 8
        context.fill(Path(ellipseIn: CGRect(x: x - radius, y: y - radius, width: radius * 2, height: radius * 2)), with: .color(tint))
    }
}

struct PlaybackGlass: ViewModifier {
    var onVideo = false
    @Environment(\.accessibilityReduceTransparency) private var opaque
    @Environment(\.colorSchemeContrast) private var contrast

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: 24, style: .continuous)
        content
            .background {
                if onVideo {
                    shape.fill(Color(red: 0.106, green: 0.133, blue: 0.188)
                        .opacity(opaque || contrast == .increased ? 1 : 0.89))
                } else if opaque || contrast == .increased {
                    shape.fill(Color(.secondarySystemBackground))
                } else {
                    shape.fill(.regularMaterial)
                }
            }
            .overlay { shape.strokeBorder((onVideo ? Color.white : Color.primary).opacity(contrast == .increased ? 0.4 : 0.16)).allowsHitTesting(false) }
    }
}

struct PlaybackPressStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reducedMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed ? 0.72 : 1)
            .scaleEffect(configuration.isPressed && !reducedMotion ? 0.96 : 1)
            .animation(reducedMotion ? nil : .easeOut(duration: 0.13), value: configuration.isPressed)
    }
}

func playbackAccent(_ scheme: ColorScheme) -> Color {
    scheme == .dark ? .accentColor : Color(red: 0, green: 0.37, blue: 0.42)
}

/// A small pill with the file format, such as FLAC or MP3.
struct FormatBadge: View {
    let text: String
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Text(text)
            .font(.caption.weight(.semibold))
            .foregroundColor(playbackAccent(scheme))
            .padding(.horizontal, 8)
            .padding(.vertical, 2)
            .background(playbackAccent(scheme).opacity(0.16), in: RoundedRectangle(cornerRadius: 6))
    }
}

/// The primary playback action. A neutral backplate keeps video controls readable over the picture.
struct MobilePlayButton: View {
    let isPlaying: Bool
    var onVideo = false
    let action: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let fill = onVideo ? Color(red: 0.078, green: 0.102, blue: 0.137).opacity(0.87)
            : playbackAccent(scheme)
        let foreground = onVideo || scheme == .light ? Color.white : Color(red: 0.03, green: 0.12, blue: 0.16)
        Button(action: action) {
            Image(systemName: isPlaying ? "pause.fill" : "play.fill")
                .font(.system(size: 29, weight: .semibold))
                .foregroundColor(foreground)
                .frame(width: 64, height: 64)
                .background(fill, in: Circle())
                .overlay { if onVideo { Circle().strokeBorder(Color.white.opacity(0.24)).allowsHitTesting(false) } }
                .contentShape(Circle())
        }
        .buttonStyle(PlaybackPressStyle())
        .accessibilityLabel(isPlaying ? "Pause" : "Play")
    }
}

/// An icon over a label, used for the shortcuts under the player.
struct PlayerShortcut: View {
    let systemImage: String
    let title: String
    var active = false
    var badge: String?
    let action: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Button(action: action) {
            VStack(spacing: 4) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: systemImage).font(.system(size: 20))
                    if let badge {
                        Text(badge).font(.caption2.weight(.bold)).foregroundColor(scheme == .dark ? .black : .white)
                            .padding(.horizontal, 5).background(playbackAccent(scheme), in: Capsule()).offset(x: 12, y: -8)
                    }
                }
                Text(title).font(.caption2)
            }
            .foregroundColor(active ? playbackAccent(scheme) : .secondary)
            .frame(minWidth: 64, minHeight: 44)
        }
        .buttonStyle(PlaybackPressStyle())
        .accessibilityLabel(title)
    }
}

/// A vertical gain slider for one equalizer band.
struct VerticalGainSlider: View {
    let gain: Double
    let range: ClosedRange<Double>
    let label: String
    let enabled: Bool
    let onChange: (Double) -> Void

    var body: some View {
        GeometryReader { proxy in
            let span = range.upperBound - range.lowerBound
            let thumbY = proxy.size.height * (range.upperBound - gain) / span
            let zeroY = proxy.size.height * range.upperBound / span
            ZStack(alignment: .top) {
                Capsule().fill(Color.primary.opacity(0.18)).frame(width: 4).frame(maxHeight: .infinity)
                Capsule().fill(Color.accentColor.opacity(enabled ? 1 : 0.4)).frame(width: 4, height: abs(thumbY - zeroY)).offset(y: min(thumbY, zeroY))
                Rectangle().fill(Color.primary.opacity(0.4)).frame(width: 18, height: 1).offset(y: zeroY)
                Circle().fill(Color.accentColor.opacity(enabled ? 1 : 0.4)).frame(width: 18, height: 18)
                    .overlay(Circle().fill(Color.white.opacity(0.9)).frame(width: 7, height: 7))
                    .offset(y: thumbY - 9)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0).onChanged { value in
                    guard enabled else { return }
                    let fraction = min(1, max(0, value.location.y / proxy.size.height))
                    onChange(range.upperBound - fraction * span)
                }
            )
        }
        .accessibilityElement()
        .accessibilityLabel("\(label) gain")
        .accessibilityValue(String(format: "%.1f decibels", gain))
        .accessibilityAdjustableAction { direction in
            guard enabled else { return }
            onChange(min(range.upperBound, max(range.lowerBound, gain + (direction == .increment ? 1 : -1))))
        }
    }
}

// MARK: - Subtitle Cue & Parser

public struct SubtitleCue: Identifiable, Hashable {
    public let id: Int
    public let startMillis: Int64
    public let endMillis: Int64
    public let text: String

    public init(id: Int, startMillis: Int64, endMillis: Int64, text: String) {
        self.id = id
        self.startMillis = startMillis
        self.endMillis = endMillis
        self.text = text
    }
}

public struct ExternalSubtitleTrack: Identifiable, Hashable {
    public let id: String
    public let name: String
    public let url: URL
    public let cues: [SubtitleCue]
    public let isCompanion: Bool

    public init(id: String = UUID().uuidString, name: String, url: URL, cues: [SubtitleCue], isCompanion: Bool = false) {
        self.id = id
        self.name = name
        self.url = url
        self.cues = cues
        self.isCompanion = isCompanion
    }
}

public enum SubtitleEncoding: String, CaseIterable, Identifiable {
    case utf8 = "UTF-8"
    case windows1252 = "Windows-1252 (Western)"
    case windows1256 = "Windows-1256 (Arabic)"
    case isoLatin1 = "ISO-8859-1 (Latin-1)"
    case utf16 = "UTF-16"

    public var id: String { rawValue }

    public var stringEncoding: String.Encoding {
        switch self {
        case .utf8: return .utf8
        case .windows1252: return .windowsCP1252
        case .windows1256: return String.Encoding(rawValue: CFStringConvertEncodingToNSStringEncoding(CFStringEncoding(CFStringEncodings.windowsArabic.rawValue)))
        case .isoLatin1: return .isoLatin1
        case .utf16: return .utf16
        }
    }
}

public enum SubtitleParser {
    public static func parse(data: Data, encoding: SubtitleEncoding = .utf8) -> [SubtitleCue] {
        guard let content = String(data: data, encoding: encoding.stringEncoding) ?? String(data: data, encoding: .utf8) ?? String(decoding: data, as: UTF8.self) as String? else {
            return []
        }
        return parse(text: content)
    }

    public static func parse(text: String) -> [SubtitleCue] {
        var cues: [SubtitleCue] = []
        let normalized = text.replacingOccurrences(of: "\r\n", with: "\n").replacingOccurrences(of: "\r", with: "\n")
        let blocks = normalized.components(separatedBy: "\n\n")

        var cueIndex = 1
        for block in blocks {
            let lines = block.trimmingCharacters(in: .whitespacesAndNewlines).components(separatedBy: "\n")
            guard !lines.isEmpty else { continue }

            var timeLineIndex = 0
            if lines.count >= 2 && lines[0].range(of: "-->") == nil && lines[1].range(of: "-->") != nil {
                timeLineIndex = 1
            } else if lines[0].range(of: "-->") == nil {
                continue
            }

            let timeLine = lines[timeLineIndex]
            let timeParts = timeLine.components(separatedBy: "-->")
            guard timeParts.count == 2 else { continue }

            let startMillis = parseTimestamp(timeParts[0].trimmingCharacters(in: .whitespaces))
            let endRaw = timeParts[1].trimmingCharacters(in: .whitespaces).components(separatedBy: " ").first ?? ""
            let endMillis = parseTimestamp(endRaw)

            guard startMillis >= 0 && endMillis > startMillis else { continue }

            let textLines = lines.dropFirst(timeLineIndex + 1)
            let cueText = textLines.joined(separator: "\n").replacingOccurrences(of: "<[^>]+>", with: "", options: .regularExpression)

            if !cueText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                cues.append(SubtitleCue(id: cueIndex, startMillis: startMillis, endMillis: endMillis, text: cueText))
                cueIndex += 1
            }
        }
        return cues.sorted { $0.startMillis < $1.startMillis }
    }

    private static func parseTimestamp(_ raw: String) -> Int64 {
        let clean = raw.replacingOccurrences(of: ",", with: ".")
        let parts = clean.components(separatedBy: ":")
        guard parts.count >= 2 else { return -1 }

        var hours: Double = 0
        var minutes: Double = 0
        var seconds: Double = 0

        if parts.count == 3 {
            hours = Double(parts[0]) ?? 0
            minutes = Double(parts[1]) ?? 0
            seconds = Double(parts[2]) ?? 0
        } else if parts.count == 2 {
            minutes = Double(parts[0]) ?? 0
            seconds = Double(parts[1]) ?? 0
        }

        let totalSeconds = hours * 3600 + minutes * 60 + seconds
        return Int64(totalSeconds * 1000)
    }
}

// MARK: - Companion Subtitle Finder

public enum SubtitleLocator {
    public static let supportedExtensions = ["srt", "vtt", "webvtt", "ass", "ssa", "sub"]

    public static func findCompanionSubtitles(for videoUrl: URL) -> [ExternalSubtitleTrack] {
        guard videoUrl.isFileURL else { return [] }
        let parentDir = videoUrl.deletingLastPathComponent()
        let baseName = videoUrl.deletingPathExtension().lastPathComponent

        var results: [ExternalSubtitleTrack] = []
        let fm = FileManager.default

        for ext in supportedExtensions {
            let candidate = parentDir.appendingPathComponent("\(baseName).\(ext)")
            if fm.fileExists(atPath: candidate.path) {
                if let data = try? Data(contentsOf: candidate) {
                    let cues = SubtitleParser.parse(data: data)
                    results.append(ExternalSubtitleTrack(name: "\(baseName).\(ext)", url: candidate, cues: cues, isCompanion: true))
                }
            }
        }

        for subfolder in ["Subs", "Subtitles", "subs", "subtitles"] {
            let subDir = parentDir.appendingPathComponent(subfolder, isDirectory: true)
            if let files = try? fm.contentsOfDirectory(at: subDir, includingPropertiesForKeys: nil) {
                for file in files where supportedExtensions.contains(file.pathExtension.lowercased()) {
                    if let data = try? Data(contentsOf: file) {
                        let cues = SubtitleParser.parse(data: data)
                        results.append(ExternalSubtitleTrack(name: "\(file.lastPathComponent)", url: file, cues: cues, isCompanion: true))
                    }
                }
            }
        }

        return results
    }
}

// MARK: - M3U Parser & Exporter

public enum M3UPlaylistManager {
    static func readText(from url: URL) throws -> String {
        let data = try Data(contentsOf: url)
        return String(data: data, encoding: .utf8)
            ?? String(decoding: data.map(UInt16.init), as: UTF16.self)
    }

    public static func exportM3U(name: String, items: [MediaItem]) -> String {
        var lines: [String] = ["#EXTM3U", "#PLAYLIST:\(name)"]
        for item in items {
            let durationSeconds = (item.durationMillis ?? 0) / 1000
            lines.append("#EXTINF:\(durationSeconds),\(item.title)")
            lines.append(item.uri)
        }
        return lines.joined(separator: "\n")
    }

    public static func parseM3U(content: String, defaultName: String = "Imported Playlist") -> (name: String, items: [MediaItem]) {
        let lines = content.replacingOccurrences(of: "\r\n", with: "\n").replacingOccurrences(of: "\r", with: "\n").components(separatedBy: "\n")
        var playlistName = defaultName
        var items: [MediaItem] = []
        var nextTitle: String? = nil
        var nextDuration: Int64? = nil

        for line in lines {
            let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.isEmpty { continue }

            if trimmed.hasPrefix("#PLAYLIST:") {
                playlistName = String(trimmed.dropFirst("#PLAYLIST:".count)).trimmingCharacters(in: .whitespaces)
            } else if trimmed.hasPrefix("#EXTINF:") {
                let info = String(trimmed.dropFirst("#EXTINF:".count))
                if let commaIdx = info.firstIndex(of: ",") {
                    let durStr = String(info[..<commaIdx]).trimmingCharacters(in: .whitespaces)
                    let titleStr = String(info[info.index(after: commaIdx)...]).trimmingCharacters(in: .whitespaces)
                    if let seconds = Double(durStr), seconds > 0 {
                        nextDuration = Int64(exactly: (seconds * 1000).rounded(.towardZero))
                    }
                    nextTitle = titleStr
                }
            } else if !trimmed.hasPrefix("#") {
                let uri = trimmed
                let title = nextTitle ?? (URL(string: uri)?.lastPathComponent ?? "Track \(items.count + 1)")
                items.append(MediaItem(uri: uri, title: title, kind: .video, durationMillis: nextDuration))
                nextTitle = nil
                nextDuration = nil
            }
        }
        return (playlistName, items)
    }
}

// MARK: - Media Properties Sheet

public struct MediaPropertiesSheet: View {
    public let item: MediaItem
    @Environment(\.dismiss) private var dismiss

    public init(item: MediaItem) {
        self.item = item
    }

    public var body: some View {
        NavigationStack {
            List {
                Section("Details") {
                    LabeledContent("Title", value: item.title)
                    if let resolution = item.resolutionLabel {
                        LabeledContent("Resolution", value: resolution)
                    }
                    if let width = item.width, let height = item.height {
                        LabeledContent("Dimensions", value: "\(width) × \(height)")
                    }
                    if let dur = item.durationMillis, dur > 0 {
                        LabeledContent("Duration", value: item.formattedDuration)
                    }
                    if let size = item.sizeBytes {
                        LabeledContent("File Size", value: MediaFormatting.byteCount(size))
                    }
                    LabeledContent("Type", value: item.kind == .video ? "Video File" : "Audio File")
                }

                Section("Location") {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("URI / Path")
                            .font(.caption)
                            .foregroundColor(.secondary)
                        Text(item.uri)
                            .font(.system(.footnote, design: .monospaced))
                            .foregroundColor(.primary)
                            .textSelection(.enabled)
                    }
                    .padding(.vertical, 2)
                }

                if let date = item.dateAddedMillis, date > 0 {
                    Section("Date") {
                        LabeledContent("Added", value: Date(timeIntervalSince1970: TimeInterval(date / 1000)).formatted(date: .long, time: .shortened))
                    }
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle("Media Info")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

// MARK: - Private Vault PIN Sheet

public struct PrivateVaultPinSheet: View {
    /// What the sheet is for. `unlock` opens the vault; `change` verifies the current PIN, then sets a new one.
    public enum Mode { case unlock, change }

    private enum Stage { case current, newPin, confirmNew }

    public let onUnlock: () -> Void
    private let mode: Mode
    @Environment(\.dismiss) private var dismiss
    @State private var hasPin = VaultPinStore.shared.hasPin
    @State private var stage: Stage = .current
    @State private var firstNewPin = ""
    @State private var enteredPin = ""
    @State private var errorText: String?

    public init(mode: Mode = .unlock, onUnlock: @escaping () -> Void) {
        self.mode = mode
        self.onUnlock = onUnlock
    }

    private var title: String {
        if !hasPin { return "Set Up Private Vault PIN" }
        switch (mode, stage) {
        case (.unlock, _), (.change, .current): return "Enter Private Vault PIN"
        case (.change, .newPin): return "Choose a New PIN"
        case (.change, .confirmNew): return "Confirm the New PIN"
        }
    }

    private var subtitle: String {
        if !hasPin { return "Choose a 4-digit PIN to secure your private videos." }
        switch (mode, stage) {
        case (.unlock, _): return "Enter your 4-digit PIN to access private media."
        case (.change, .current): return "Enter your current PIN to change it."
        case (.change, .newPin): return "Choose a new 4-digit PIN."
        case (.change, .confirmNew): return "Enter the new PIN again to confirm."
        }
    }

    private var buttonTitle: String {
        if !hasPin { return "Set PIN" }
        return mode == .unlock || stage == .current ? "Unlock" : "Continue"
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                Spacer()

                Image(systemName: "lock.shield.fill")
                    .font(.system(size: 64))
                    .foregroundColor(.accentColor)

                Text(title)
                    .font(.title2.weight(.bold))

                Text(subtitle)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 32)

                SecureField("4-digit PIN", text: $enteredPin)
                    .keyboardType(.numberPad)
                    .textContentType(.password)
                    .multilineTextAlignment(.center)
                    .font(.system(size: 32, weight: .bold, design: .monospaced))
                    .frame(maxWidth: 200)
                    .padding(12)
                    .background(Color.secondary.opacity(0.15), in: RoundedRectangle(cornerRadius: 12))
                    .onChange(of: enteredPin) { newValue in
                        if newValue.count == VaultPinStore.pinLength {
                            submitPin()
                        }
                    }

                if let error = errorText {
                    Text(error)
                        .font(.caption.weight(.medium))
                        .foregroundColor(.red)
                }

                if hasPin && mode == .unlock && VaultBiometrics.isAvailable {
                    Button {
                        VaultBiometrics.authenticate { success in
                            if success { finish() }
                        }
                    } label: {
                        Label(VaultBiometrics.buttonTitle, systemImage: VaultBiometrics.symbolName)
                    }
                }

                Button(action: submitPin) {
                    Text(buttonTitle)
                        .fontWeight(.semibold)
                        .frame(maxWidth: 200)
                        .padding(.vertical, 12)
                        .background(enteredPin.count == VaultPinStore.pinLength ? Color.accentColor : Color.secondary.opacity(0.3))
                        .foregroundColor(.white)
                        .clipShape(Capsule())
                }
                .disabled(enteredPin.count != VaultPinStore.pinLength)

                Spacer()
            }
            .padding()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }

    private func finish() {
        onUnlock()
        dismiss()
    }

    private func fail(_ message: String) {
        errorText = message
        enteredPin = ""
    }

    private func submitPin() {
        let store = VaultPinStore.shared
        guard hasPin else {
            if store.setPin(enteredPin) { hasPin = true; finish() } else { fail("Could not save the PIN. Try again.") }
            return
        }
        switch (mode, stage) {
        case (.unlock, _), (.change, .current):
            switch store.verify(enteredPin) {
            case .unlocked:
                if mode == .unlock { finish() } else { stage = .newPin; errorText = nil; enteredPin = "" }
            case .wrongPin: fail("Incorrect PIN. Try again.")
            case .locked(let seconds): fail("Too many attempts. Try again in \(seconds) s.")
            }
        case (.change, .newPin):
            firstNewPin = enteredPin
            stage = .confirmNew
            errorText = nil
            enteredPin = ""
        case (.change, .confirmNew):
            if enteredPin != firstNewPin {
                stage = .newPin
                firstNewPin = ""
                fail("The PINs did not match. Choose a new PIN again.")
            } else if store.setPin(enteredPin) {
                finish()
            } else {
                fail("Could not save the PIN. Try again.")
            }
        }
    }
}

// MARK: - Add To Playlist Sheet

public struct AddToPlaylistSheet: View {
    public let items: [MediaItem]
    @Environment(\.dismiss) private var dismiss
    @State private var playlists: [Playlist] = []
    @State private var newPlaylistName = ""
    @State private var showCreateDialog = false

    public init(items: [MediaItem]) {
        self.items = items
    }

    public var body: some View {
        NavigationStack {
            List {
                Button {
                    showCreateDialog = true
                } label: {
                    Label("Create New Playlist", systemImage: "plus.circle.fill")
                        .foregroundColor(.accentColor)
                        .fontWeight(.medium)
                }

                Section("Existing Playlists") {
                    if playlists.isEmpty {
                        Text("No playlists yet")
                            .foregroundColor(.secondary)
                    } else {
                        ForEach(playlists) { playlist in
                            Button {
                                addToPlaylist(playlist)
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(playlist.name)
                                            .font(.body)
                                            .foregroundColor(.primary)
                                        Text("\(playlist.mediaIds.count) items")
                                            .font(.caption)
                                            .foregroundColor(.secondary)
                                    }
                                    Spacer()
                                    Image(systemName: "plus")
                                        .foregroundColor(.accentColor)
                                }
                            }
                        }
                    }
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle("Add to Playlist")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
            .alert("New Playlist", isPresented: $showCreateDialog) {
                TextField("Playlist Name", text: $newPlaylistName)
                Button("Cancel", role: .cancel) { newPlaylistName = "" }
                Button("Create and Add") {
                    let trimmed = newPlaylistName.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !trimmed.isEmpty {
                        let newPl = Playlist(name: trimmed, mediaIds: items.map { $0.id })
                        IOSDatabase.shared.savePlaylist(newPl)
                        dismiss()
                    }
                }
            }
            .onAppear {
                playlists = IOSDatabase.shared.getAllPlaylists()
            }
        }
    }

    private func addToPlaylist(_ playlist: Playlist) {
        var existing = Set(playlist.mediaIds)
        var updated = playlist.mediaIds
        for item in items where !existing.contains(item.id) {
            existing.insert(item.id)
            updated.append(item.id)
        }
        let saved = Playlist(id: playlist.id, name: playlist.name, mediaIds: updated, createdAtMillis: playlist.createdAtMillis)
        IOSDatabase.shared.savePlaylist(saved)
        dismiss()
    }
}

// MARK: - Share Sheet Wrapper

public struct ShareSheet: UIViewControllerRepresentable {
    public let activityItems: [Any]

    public init(activityItems: [Any]) {
        self.activityItems = activityItems
    }

    public func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: activityItems, applicationActivities: nil)
    }

    public func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}

// MARK: - Folder Row

public struct MxFolderRow: View {
    public let name: String
    public let count: Int
    public let newCount: Int
    public let isPrivate: Bool
    public let onOpen: () -> Void

    public init(name: String, count: Int, newCount: Int, isPrivate: Bool = false, onOpen: @escaping () -> Void) {
        self.name = name
        self.count = count
        self.newCount = newCount
        self.isPrivate = isPrivate
        self.onOpen = onOpen
    }

    public var body: some View {
        Button(action: onOpen) {
            HStack(spacing: 14) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(isPrivate ? Color.orange.opacity(0.15) : Color.accentColor.opacity(0.15))
                        .frame(width: 48, height: 48)
                    Image(systemName: isPrivate ? "lock.shield.fill" : "folder.fill")
                        .foregroundColor(isPrivate ? .orange : .accentColor)
                        .font(.system(size: 22))
                }

                VStack(alignment: .leading, spacing: 3) {
                    Text(name)
                        .font(.body)
                        .fontWeight(.medium)
                        .foregroundColor(.primary)

                    Text("\(count) \(count == 1 ? "video" : "videos")")
                        .font(.caption)
                        .foregroundColor(.secondary)
                }

                Spacer()

                if newCount > 0 {
                    HStack(spacing: 2) {
                        Text("NEW")
                            .font(.system(size: 9, weight: .black))
                        if newCount > 1 {
                            Text("+\(newCount)")
                                .font(.system(size: 9, weight: .bold))
                        }
                    }
                    .padding(.horizontal, 6)
                    .padding(.vertical, 3)
                    .background(Color.blue)
                    .foregroundColor(.white)
                    .clipShape(Capsule())
                }

                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.secondary.opacity(0.6))
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

// MARK: - AirPlay Route Picker

public struct AirPlayButton: UIViewRepresentable {
    public init() {}

    public func makeUIView(context: Context) -> AVRoutePickerView {
        let picker = AVRoutePickerView()
        picker.tintColor = .white
        picker.activeTintColor = UIColor(Color.accentColor)
        picker.prioritizesVideoDevices = true
        return picker
    }

    public func updateUIView(_ uiView: AVRoutePickerView, context: Context) {}
}

// MARK: - Video to Audio Converter

public enum MediaConverter {
    public static func extractAudio(from videoUrl: URL, outputTitle: String) async throws -> URL {
        let asset = AVURLAsset(url: videoUrl)
        guard let exportSession = AVAssetExportSession(asset: asset, presetName: AVAssetExportPresetAppleM4A) else {
            throw NSError(domain: "VimivoConverter", code: 1, userInfo: [NSLocalizedDescriptionKey: "Audio exporter not available"])
        }
        let tempDir = FileManager.default.temporaryDirectory
        let outputUrl = tempDir.appendingPathComponent("\(UUID().uuidString).m4a")
        exportSession.outputURL = outputUrl
        exportSession.outputFileType = .m4a
        await exportSession.export()
        guard exportSession.status == .completed else {
            throw exportSession.error ?? NSError(domain: "VimivoConverter", code: 2, userInfo: [NSLocalizedDescriptionKey: "Audio export failed"])
        }

        guard let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            return outputUrl
        }
        let musicDir = appSupport.appendingPathComponent("vimivo/audio_extracted", isDirectory: true)
        try FileManager.default.createDirectory(at: musicDir, withIntermediateDirectories: true)
        let finalUrl = musicDir.appendingPathComponent("\(outputTitle).m4a")
        try? FileManager.default.removeItem(at: finalUrl)
        try FileManager.default.moveItem(at: outputUrl, to: finalUrl)
        return finalUrl
    }
}

/// Face ID or Touch ID for the private vault. The PIN always remains available.
enum VaultBiometrics {
    static var isAvailable: Bool {
        var error: NSError?
        return LAContext().canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error)
    }

    private static var kind: LABiometryType {
        let context = LAContext()
        _ = context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: nil)
        return context.biometryType
    }

    static var buttonTitle: String { kind == .faceID ? "Use Face ID" : "Use Touch ID" }
    static var symbolName: String { kind == .faceID ? "faceid" : "touchid" }

    static func authenticate(completion: @escaping (Bool) -> Void) {
        let context = LAContext()
        context.localizedCancelTitle = "Use PIN"
        context.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, localizedReason: "Unlock your private vault") { success, _ in
            DispatchQueue.main.async { completion(success) }
        }
    }
}
