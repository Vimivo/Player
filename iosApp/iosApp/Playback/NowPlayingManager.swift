import Foundation
import MediaPlayer
import UIKit

public final class NowPlayingManager {
    public static let shared = NowPlayingManager()

    private struct PlaybackMetadata: Equatable {
        let item: MediaItem
        let durationSeconds: Double
        let rate: Double
        let queueIndex: Int
        let queueCount: Int
    }

    private var lastMetadata: PlaybackMetadata?
    private var lastPosition: Double = 0
    private var lastPublishTime: TimeInterval = 0
    private var artworkUri: String?
    private var artwork: MPMediaItemArtwork?

    public func update(
        item: MediaItem?,
        isPlaying: Bool,
        positionSeconds: Double,
        durationSeconds: Double,
        playbackRate: Float = 1.0,
        queueIndex: Int = 0,
        queueCount: Int = 1,
        periodic: Bool = false
    ) {
        guard let item = item else {
            clear()
            return
        }

        let rate = isPlaying ? Double(playbackRate) : 0
        let metadata = PlaybackMetadata(item: item, durationSeconds: durationSeconds, rate: rate,
                                        queueIndex: queueIndex, queueCount: queueCount)
        let now = ProcessInfo.processInfo.systemUptime
        let elapsed = now - lastPublishTime
        // The system advances elapsed playback time using the last reported position and rate.
        let predicted = lastPosition + elapsed * rate
        if periodic, metadata == lastMetadata,
           (isPlaying ? elapsed < 5 && abs(positionSeconds - predicted) < 0.75 : positionSeconds == lastPosition) {
            return
        }
        lastMetadata = metadata
        lastPosition = positionSeconds
        lastPublishTime = now

        var info: [String: Any] = [
            MPMediaItemPropertyTitle: item.title,
            MPNowPlayingInfoPropertyElapsedPlaybackTime: positionSeconds,
            MPMediaItemPropertyPlaybackDuration: durationSeconds > 0 ? durationSeconds : 0,
            MPNowPlayingInfoPropertyPlaybackRate: rate,
            MPNowPlayingInfoPropertyDefaultPlaybackRate: 1.0,
            MPNowPlayingInfoPropertyPlaybackQueueIndex: max(queueIndex, 0),
            MPNowPlayingInfoPropertyPlaybackQueueCount: max(queueCount, 1),
            MPNowPlayingInfoPropertyExternalContentIdentifier: item.id,
            MPNowPlayingInfoPropertyIsLiveStream: item.kind == .stream,
            MPMediaItemPropertyMediaType: item.kind == .video
                ? MPMediaType.anyVideo.rawValue
                : MPMediaType.music.rawValue
        ]

        if let artist = item.artist {
            info[MPMediaItemPropertyArtist] = artist
        }
        if let album = item.album {
            info[MPMediaItemPropertyAlbumTitle] = album
        }

        if item.artworkUri != artworkUri {
            artworkUri = item.artworkUri
            artwork = item.artworkUri.flatMap(Self.loadArtwork)
        }
        if let artwork { info[MPMediaItemPropertyArtwork] = artwork }

        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
        WidgetPlaybackSnapshotStore.shared.publish(
            item: item,
            isPlaying: isPlaying,
            positionSeconds: positionSeconds,
            durationSeconds: durationSeconds
        )
    }

    public func clear() {
        lastMetadata = nil
        artworkUri = nil
        artwork = nil
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
        WidgetPlaybackSnapshotStore.shared.clear()
    }

    private static func loadArtwork(_ uri: String) -> MPMediaItemArtwork? {
        guard let image = ArtworkThumbnailStore.decode(uri: uri, pixels: 600) else { return nil }
        return MPMediaItemArtwork(boundsSize: image.size) { _ in image }
    }
}
