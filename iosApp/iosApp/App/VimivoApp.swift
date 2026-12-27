import SwiftUI
import UIKit

@main
public struct VimivoApp: App {
    @UIApplicationDelegateAdaptor(VimivoAppDelegate.self) private var appDelegate
    @StateObject private var engine = AVPlayerPlaybackEngine.shared
    @StateObject private var router = AppRouter.shared
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage("vimivo_theme") private var theme: String = "system"
    @AppStorage("vimivo_app_language") private var appLanguage: String = "system"

    public init() {}

    public var body: some Scene {
        WindowGroup {
            MainTabView(engine: engine, router: router)
                .preferredColorScheme(colorScheme)
                .background(theme == "amoled" ? Color.black.ignoresSafeArea() : Color.clear.ignoresSafeArea())
                .environment(\.vimivoIsAmoled, theme == "amoled")
                // "System" follows the phone; English or Bengali is chosen in Settings and applies at once.
                .environment(\.locale, appLanguage == "system" ? Locale.autoupdatingCurrent : Locale(identifier: appLanguage))
                .tint(Color.accentColor)
                .onOpenURL { url in
                    Task { await router.handle(url, engine: engine) }
                }
                .task {
                    #if DEBUG
                    // Lets simulator and CI smoke tests drive playback without the system "Open in" prompt.
                    if let link = UserDefaults.standard.string(forKey: "VimivoOpenURL"), let url = URL(string: link) {
                        await DocumentsLibraryImporter.shared.importDocuments()
                        await router.handle(url, engine: engine)
                    }
                    #endif
                }
                .onChange(of: scenePhase) { phase in
                    // Files may be added through Finder or the Files app while Vimivo is in the background.
                    if phase == .active {
                        Task { await DocumentsLibraryImporter.shared.importDocuments() }
                    }
                }
        }
    }

    private var colorScheme: ColorScheme? {
        switch theme {
        case "dark", "amoled": return .dark
        case "light": return .light
        default: return nil
        }
    }
}

private struct VimivoAmoledKey: EnvironmentKey {
    static let defaultValue: Bool = false
}

extension EnvironmentValues {
    var vimivoIsAmoled: Bool {
        get { self[VimivoAmoledKey.self] }
        set { self[VimivoAmoledKey.self] = newValue }
    }
}

final class VimivoAppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        OrientationController.shared.supportedOrientations
    }
}

/// Owns the app-wide orientation mask so the video player can lock rotation.
final class OrientationController {
    static let shared = OrientationController()

    private(set) var supportedOrientations: UIInterfaceOrientationMask = .allButUpsideDown

    /// Forces the screen orientation immediately (Landscape / Portrait) regardless of system lock.
    func force(orientation: UIInterfaceOrientationMask, scene: UIWindowScene?) {
        supportedOrientations = orientation
        let targetScene = scene ?? UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        var controller = targetScene?.keyWindow?.rootViewController
        while let current = controller {
            current.setNeedsUpdateOfSupportedInterfaceOrientations()
            controller = current.presentedViewController
        }
        targetScene?.requestGeometryUpdate(.iOS(interfaceOrientations: orientation)) { error in
            NSLog("Vimivo: orientation update rejected: %@", error.localizedDescription)
        }
    }

    /// Locks to the orientation the given scene currently shows, or unlocks when `scene` is nil.
    func lock(to scene: UIWindowScene?) {
        if let scene = scene {
            supportedOrientations = scene.interfaceOrientation.isLandscape ? .landscape : .portrait
        } else {
            supportedOrientations = .allButUpsideDown
        }
        let targetScene = scene ?? UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        var controller = targetScene?.keyWindow?.rootViewController
        while let current = controller {
            current.setNeedsUpdateOfSupportedInterfaceOrientations()
            controller = current.presentedViewController
        }
        targetScene?.requestGeometryUpdate(.iOS(interfaceOrientations: supportedOrientations)) { error in
            NSLog("Vimivo: orientation update rejected: %@", error.localizedDescription)
        }
    }
}
